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

class Herd(val farm: Farm?, val animals: List<Animal>)

// стадо текущего хозяйства для «Главной» и статистики
suspend fun loadHerd(client: SupabaseClient, myId: String?): Herd {
    val farm = currentFarm(client.from("farms").select().decodeList<Farm>(), myId)
    return Herd(farm, if (farm == null) emptyList() else loadFarmAnimals(client, farm.id))
}
