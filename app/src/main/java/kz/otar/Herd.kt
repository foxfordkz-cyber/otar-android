package kz.otar

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from

// Хозяйство, с которым работает пользователь: чужое, куда он вступил, иначе первое своё.
// Правило одно на все экраны, иначе числа на них расходятся.
fun currentFarm(farms: List<Farm>, myId: String?): Farm? =
    farms.firstOrNull { it.ownerId != null && it.ownerId != myId }
        ?: farms.firstOrNull()

suspend fun loadFarmAnimals(client: SupabaseClient, farmId: String): List<Animal> =
    client.from("animals")
        .select { filter { eq("farm_id", farmId) } }
        .decodeList<Animal>()

// Записывает только то, что изменили в форме: остальное на другом телефоне могли поменять,
// пока форма была открыта. Возвращает строку из базы или null, если такой строки нет
// или менять её нельзя.
suspend fun saveAnimalEdits(client: SupabaseClient, before: Animal, after: Animal): Animal? {
    return client.from("animals")
        .update({
            if (after.name != before.name) set("name", after.name)
            if (after.breed != before.breed) set("breed", after.breed)
            if (after.sex != before.sex) set("sex", after.sex)
            if (after.birthDate != before.birthDate) set("birth_date", after.birthDate)
            if (after.tagNumber != before.tagNumber) set("tag_number", after.tagNumber)
        }) {
            select()
            filter { eq("id", before.id!!) }
        }
        .decodeList<Animal>().firstOrNull()
}

class Herd(val farm: Farm?, val animals: List<Animal>)

// стадо текущего хозяйства для «Главной» и статистики
suspend fun loadHerd(client: SupabaseClient, myId: String?): Herd {
    val farm = currentFarm(client.from("farms").select().decodeList<Farm>(), myId)
    return Herd(farm, if (farm == null) emptyList() else loadFarmAnimals(client, farm.id))
}
