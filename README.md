# Otar

Android-приложение для учёта небольшого животноводческого хозяйства: стадо, карточка животного с весом, ветпаспортом и случками, финансы, напоминания и маркет объявлений с чатом. Kotlin, Jetpack Compose (Material 3), бэкенд Supabase. Интерфейс только на русском.

Это портфолио-проект, а не готовый продукт: ниже описано только то, что подтверждено в коде. Полное исходное ТЗ лежит в [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md), сверка ТЗ с кодом по пунктам — в [docs/STATUS.md](docs/STATUS.md).

> **English summary.** Otar is a Kotlin / Jetpack Compose (Material 3) Android app for small livestock farms in Kazakhstan: herd list, animal card (weight log with a Canvas chart, vet records, breeding with expected-birth calculation, cattle vaccination guide), farm finances, local reminders, PDF farm report and a listings marketplace with buyer-seller chat. All data lives in Supabase (Auth, PostgREST, Storage); the SQL schema and RLS policies are **not** in this repo. The UI is Russian only; Kazakh localization, CSV import, groups, animal disposal and Supabase Realtime are in the spec but not implemented. The Gradle debug build was not run for this revision because the review environment had no Android SDK (see [docs/BUILD.md](docs/BUILD.md)). The original Russian product spec is in [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md).

## Стек

Kotlin 2.2.10 · Jetpack Compose (BOM 2024.09.00) · Navigation Compose · Coil 3 · supabase-kt 3.5 (Auth, Postgrest, Storage) · kotlinx-serialization · Android `PdfDocument` · `AlarmManager`.
`minSdk` 26, `targetSdk` 36, AGP 9.1.1, Gradle 9.3.1. Пакет `kz.otar`.

## Экраны, подтверждённые в коде

| Экран | Файл |
|---|---|
| Вход и регистрация (email + пароль) | [`MainActivity.kt`](app/src/main/java/kz/otar/MainActivity.kt) |
| Нижняя навигация: Главная, Стадо, Маркет, Финансы, Профиль | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt) `MainScaffold` |
| Главная (метрики, больные, напоминания, финансы) | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt) `DashboardScreen` |
| Стадо: поиск, фильтры по виду и здоровью, кеш без сети | [`Screens.kt`](app/src/main/java/kz/otar/Screens.kt) `ListScreen`, [`Cache.kt`](app/src/main/java/kz/otar/Cache.kt) |
| Карточка животного: фото, статус, вес, случки, прививки КРС, ветпаспорт, продажа | [`Screens.kt`](app/src/main/java/kz/otar/Screens.kt) `AnimalScreen`, [`Weight.kt`](app/src/main/java/kz/otar/Weight.kt), [`Breeding.kt`](app/src/main/java/kz/otar/Breeding.kt), [`VaccineGuide.kt`](app/src/main/java/kz/otar/VaccineGuide.kt) |
| Напоминания с локальными уведомлениями | [`Reminders.kt`](app/src/main/java/kz/otar/Reminders.kt), [`ReminderReceiver.kt`](app/src/main/java/kz/otar/ReminderReceiver.kt) |
| Финансы | [`Finance.kt`](app/src/main/java/kz/otar/Finance.kt) |
| Маркет, объявление, мои объявления, избранное, продавец | [`Market.kt`](app/src/main/java/kz/otar/Market.kt), [`NewListing.kt`](app/src/main/java/kz/otar/NewListing.kt), [`MyListings.kt`](app/src/main/java/kz/otar/MyListings.kt), [`Favorites.kt`](app/src/main/java/kz/otar/Favorites.kt), [`SellerProfile.kt`](app/src/main/java/kz/otar/SellerProfile.kt) |
| Чаты (обновление опросом раз в 3 с) | [`Chat.kt`](app/src/main/java/kz/otar/Chat.kt) |
| Профиль, статистика и PDF-отчёт, семья и код приглашения, настройки (тема) | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt), [`PdfExport.kt`](app/src/main/java/kz/otar/PdfExport.kt), [`Family.kt`](app/src/main/java/kz/otar/Family.kt) |

Скриншотов нет: приложение в рамках этой ревизии не запускалось.

## Сквозной сценарий: от входа до ожидаемой даты отёла

1. **Вход.** `OtarApp` показывает `SignInScreen`, пока нет сессии. Кнопка вызывает `signInWith(Email)` или `signUpWith(Email)`: [`MainActivity.kt#L60`](app/src/main/java/kz/otar/MainActivity.kt#L60), [`#L154`](app/src/main/java/kz/otar/MainActivity.kt#L154).
2. **Хозяйство.** Вкладка «Стадо» (`composable("animals")`, [`Stats.kt#L135`](app/src/main/java/kz/otar/Stats.kt#L135)) открывает `ListScreen`. Если у пользователя нет хозяйства, создаётся «Моё хозяйство»: [`Screens.kt#L130`](app/src/main/java/kz/otar/Screens.kt#L130).
3. **Новое животное.** Кнопка «+» открывает `AddAnimalSheet` ([`Screens.kt#L250`](app/src/main/java/kz/otar/Screens.kt#L250)). Сохранение вставляет строку в `animals`: [`MainActivity.kt#L304`](app/src/main/java/kz/otar/MainActivity.kt#L304).
4. **Карточка.** Нажатие на животное ведёт на маршрут `animal/{id}` → `AnimalScreen`: [`Stats.kt#L143`](app/src/main/java/kz/otar/Stats.kt#L143), [`Screens.kt#L359`](app/src/main/java/kz/otar/Screens.kt#L359).
5. **Случка.** У самки показывается `BreedingSection` ([`Screens.kt#L495`](app/src/main/java/kz/otar/Screens.kt#L495)). При сохранении ожидаемая дата родов считается по сроку вынашивания вида (`gestationDays`, `calcExpectedBirth`: [`HerdDates.kt#L10`](app/src/main/java/kz/otar/HerdDates.kt#L10)) и пишется в `breeding_records` ([`Breeding.kt#L167`](app/src/main/java/kz/otar/Breeding.kt#L167)).

Расчёт дат из шага 5 покрыт unit-тестом [`HerdDatesTest.kt`](app/src/test/java/kz/otar/HerdDatesTest.kt) на фиктивных датах. Тест можно запустить без Android SDK и Supabase командой `./gradlew -p jvm-check test`: она компилирует настоящий `HerdDates.kt` и `Breeds.kt` (см. [docs/BUILD.md](docs/BUILD.md#jvm-проверка-без-android-sdk)). Это проверка логики дат, а не APK. Шаги 1–4 требуют настроенного Supabase и на устройстве не проверялись.

## Где данные реальные, демонстрационные и запланированные

- **Демо-данных нет.** Все животные, объявления и сообщения приходят из Supabase. Встроены только справочники: породы, регионы, категории финансов, ориентировочный план прививок КРС.
- **Нужен бэкенд.** Свой проект Supabase с таблицами `profiles`, `farms`, `farm_members`, `animals`, `vet_records`, `weight_records`, `breeding_records`, `reminders`, `finance_records`, `market_listings`, `favorites`, `chats`, `messages` и bucket `animal-photos`. SQL-схемы и RLS-политик в репозитории нет.
- **Только в ТЗ, в коде нет:** казахский язык и переключатель языка, CSV-импорт, массовое добавление и групповые действия, группы и загоны, выбытие и архив, среднесуточный прирост, фильтр финансов по периоду и PDF по финансам, Supabase Realtime, сжатие фото, графики Vico. Подробности — в [docs/STATUS.md](docs/STATUS.md).

## Языки

Весь интерфейс на русском, строки зашиты в Kotlin. В `res/values/strings.xml` есть только `app_name`, каталогов `values-kk` нет. Казахский язык **не поддерживается**.

## Сборка

Ключи не нужны: без `local.properties` проект настроен собираться, но приложение не сможет обратиться к Supabase.

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Нужны Android SDK с платформой 36.1 и доступ к Google Maven. **В среде, где готовилась эта ревизия, SDK и `dl.google.com` недоступны, поэтому Gradle-сборка не выполнялась.** Точный блокер, независимые проверки и настройка `local.properties` описаны в [docs/BUILD.md](docs/BUILD.md).
