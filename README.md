# Otar

Android-приложение для учёта небольшого животноводческого хозяйства: стадо, карточка животного с весом, ветпаспортом и случками, финансы, напоминания и маркет объявлений с чатом. Kotlin, Jetpack Compose (Material 3), бэкенд Supabase.

**Интерфейс только на русском языке**, казахского нет. **Сборка в этой проверке не запускалась:** описание сверено с исходным кодом чтением, а Gradle, тесты и само приложение не запускались.

Это портфолио-проект, а не готовый продукт: ниже описано то, что найдено в коде; на устройстве это не проверялось. Полное исходное ТЗ лежит в [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md), сверка ТЗ с кодом по пунктам — в [docs/STATUS.md](docs/STATUS.md).

> **English summary.** Otar is a Kotlin / Jetpack Compose (Material 3) Android app for small livestock farms in Kazakhstan: herd list, animal card (weight log with a Canvas chart, vet records, breeding with expected-birth calculation, cattle vaccination guide), farm finances, local reminders, PDF farm report and a listings marketplace with buyer-seller chat. The data lives in Supabase (Auth, PostgREST, Storage), with a cache of the animal list and market listings on the phone; the SQL schema and RLS policies are **not** in this repo. **The interface is in Russian only.** Kazakh localization, CSV import, groups, animal disposal and Supabase Realtime are in the spec but not implemented. **The build was not run in this check:** the text was compared with the source by reading; Gradle, the tests and the app were not started (see [docs/BUILD.md](docs/BUILD.md)). The original Russian product spec is in [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md).

## Стек

Kotlin 2.2.10 · Jetpack Compose (BOM 2024.09.00) · Navigation Compose · Coil 3 · supabase-kt 3.5 (Auth, Postgrest, Storage) · kotlinx-serialization · Android `PdfDocument` · `AlarmManager`.
`minSdk` 26, `targetSdk` 36, AGP 9.1.1, Gradle 9.3.1. Пакет `kz.otar`.

## Экраны, найденные в коде

| Экран | Файл |
|---|---|
| Вход и регистрация (email + пароль) | [`MainActivity.kt`](app/src/main/java/kz/otar/MainActivity.kt) |
| Нижняя навигация: Главная, Стадо, Маркет, Финансы, Профиль | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt) `MainScaffold` |
| Главная (метрики, больные, напоминания, финансы) | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt) `DashboardScreen` |
| Стадо: поиск, фильтры по виду и здоровью, кеш без сети | [`Screens.kt`](app/src/main/java/kz/otar/Screens.kt) `ListScreen`, [`Cache.kt`](app/src/main/java/kz/otar/Cache.kt) |
| Карточка животного: фото, статус, вес, случки, прививки КРС, ветпаспорт, продажа | [`Screens.kt`](app/src/main/java/kz/otar/Screens.kt) `AnimalScreen`, [`Weight.kt`](app/src/main/java/kz/otar/Weight.kt), [`Breeding.kt`](app/src/main/java/kz/otar/Breeding.kt), [`VaccineGuide.kt`](app/src/main/java/kz/otar/VaccineGuide.kt) |
| Напоминания с локальными уведомлениями: создать, отметить выполненным | [`Reminders.kt`](app/src/main/java/kz/otar/Reminders.kt), [`ReminderReceiver.kt`](app/src/main/java/kz/otar/ReminderReceiver.kt) |
| Финансы | [`Finance.kt`](app/src/main/java/kz/otar/Finance.kt) |
| Маркет (последний список виден и без сети), объявление, мои объявления, избранное, продавец | [`Market.kt`](app/src/main/java/kz/otar/Market.kt), [`NewListing.kt`](app/src/main/java/kz/otar/NewListing.kt), [`MyListings.kt`](app/src/main/java/kz/otar/MyListings.kt), [`Favorites.kt`](app/src/main/java/kz/otar/Favorites.kt), [`SellerProfile.kt`](app/src/main/java/kz/otar/SellerProfile.kt), [`Cache.kt`](app/src/main/java/kz/otar/Cache.kt) |
| Чаты (открытый диалог обновляется опросом раз в 3 с, список диалогов — при открытии) | [`Chat.kt`](app/src/main/java/kz/otar/Chat.kt) |
| Профиль, статистика и PDF-отчёт, семья и код приглашения, настройки (тема) | [`Stats.kt`](app/src/main/java/kz/otar/Stats.kt), [`PdfExport.kt`](app/src/main/java/kz/otar/PdfExport.kt), [`Family.kt`](app/src/main/java/kz/otar/Family.kt) |

Скриншотов нет: приложение при подготовке этого текста не запускалось.

## Сквозной сценарий: от входа до ожидаемой даты отёла

1. **Вход.** `OtarApp` показывает `SignInScreen`, пока нет сессии. Кнопка вызывает `signInWith(Email)` или `signUpWith(Email)`: [`MainActivity.kt#L60`](app/src/main/java/kz/otar/MainActivity.kt#L60), [`#L154`](app/src/main/java/kz/otar/MainActivity.kt#L154).
2. **Хозяйство.** Вкладка «Стадо» (`composable("animals")`, [`Stats.kt#L135`](app/src/main/java/kz/otar/Stats.kt#L135)) открывает `ListScreen`. Если у пользователя нет хозяйства, создаётся «Моё хозяйство»: [`Screens.kt#L130`](app/src/main/java/kz/otar/Screens.kt#L130).
3. **Новое животное.** Кнопка «+» открывает `AddAnimalSheet` ([`Screens.kt#L250`](app/src/main/java/kz/otar/Screens.kt#L250)). Сохранение вставляет строку в `animals`: [`MainActivity.kt#L304`](app/src/main/java/kz/otar/MainActivity.kt#L304).
4. **Карточка.** Нажатие на животное ведёт на маршрут `animal/{id}` → `AnimalScreen`: [`Stats.kt#L143`](app/src/main/java/kz/otar/Stats.kt#L143), [`Screens.kt#L359`](app/src/main/java/kz/otar/Screens.kt#L359).
5. **Случка.** У самки показывается `BreedingSection` ([`Screens.kt#L495`](app/src/main/java/kz/otar/Screens.kt#L495)). При сохранении ожидаемая дата родов считается по сроку вынашивания вида (`gestationDays`, `calcExpectedBirth`: [`HerdDates.kt#L10`](app/src/main/java/kz/otar/HerdDates.kt#L10)) и пишется в `breeding_records` ([`Breeding.kt#L167`](app/src/main/java/kz/otar/Breeding.kt#L167)).

Расчёт дат из шага 5 покрыт unit-тестом [`HerdDatesTest.kt`](app/src/test/java/kz/otar/HerdDatesTest.kt) на фиктивных датах. Для него есть отдельная сборка без Android SDK и Supabase, `./gradlew -p jvm-check test`: она берёт настоящие `HerdDates.kt` и `Breeds.kt` (см. [docs/BUILD.md](docs/BUILD.md#jvm-проверка-без-android-sdk)). В этой проверке тест не запускался, там же записан результат прогона от 2026-12-19. Он говорит о логике дат, а не об APK. Шаги 1–4 требуют настроенного Supabase и на устройстве не проверялись.

## Где данные реальные, демонстрационные и запланированные

- **Демо-данных нет.** Животные, объявления и сообщения приходят из Supabase; без сети показывается последний сохранённый на телефоне список животных и объявлений. В код встроены справочники: виды и породы, сроки вынашивания, статусы здоровья, типы ветзаписей, регионы, категории финансов, ориентировочный план прививок КРС.
- **Нужен бэкенд.** Свой проект Supabase с таблицами `profiles`, `farms`, `farm_members`, `animals`, `vet_records`, `weight_records`, `breeding_records`, `reminders`, `finance_records`, `market_listings`, `favorites`, `chats`, `messages` и bucket `animal-photos`. SQL-схемы и RLS-политик в репозитории нет.
- **Только в ТЗ, в коде нет:** казахский язык и переключатель языка, CSV-импорт, массовое добавление и групповые действия, группы и загоны, выбытие и архив, среднесуточный прирост, фильтр финансов по периоду и PDF по финансам, Supabase Realtime, сжатие фото, графики Vico (зависимость объявлена, но не используется). Подробности — в [docs/STATUS.md](docs/STATUS.md).

## Известные ограничения

- После перезагрузки телефона запланированные уведомления не восстанавливаются. Удалить напоминание нельзя, можно только отметить выполненным.
- Кеш животных и объявлений не очищается при выходе из аккаунта.
- «Главная» и статистика запрашивают животных без фильтра по хозяйству, а вкладка «Стадо» — с фильтром. Если пользователю доступны несколько хозяйств, числа могут разойтись.
- Подпись пункта «Настройки» обещает «Тема, язык приложения», но выбора языка там нет.

## Языки

Интерфейс на русском, строки зашиты в Kotlin. В `res/values/strings.xml` есть только `app_name`, каталогов `values-kk` нет. Казахский язык **не поддерживается**.

## Сборка

**В этой проверке сборка не запускалась**: ни Gradle, ни unit-тесты, ни lint. Собирается ли текущая версия, неизвестно. Проверка от 2026-12-19 полную сборку тоже не выполнила: в той среде не было Android SDK и доступа к `dl.google.com`.

Команды для машины с Android SDK (платформа 36.1) и доступом к Google Maven:

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Файл `local.properties` с ключами в `app/build.gradle.kts` необязателен, но без него приложение не сможет обратиться к Supabase. Настройка ключей и результаты прежней проверки описаны в [docs/BUILD.md](docs/BUILD.md).
