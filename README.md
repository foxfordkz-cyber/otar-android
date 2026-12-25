# Otar

Android-приложение для учёта небольшого животноводческого хозяйства: стадо, карточка животного с весом, ветпаспортом и случками, финансы, напоминания и маркет объявлений с чатом. Kotlin, Jetpack Compose (Material 3), бэкенд Supabase.

**Интерфейс только на русском языке**, казахского нет. **Проект собирается на GitHub Actions** без ключей Supabase: unit-тесты, debug-APK и lint проходят ([прогон 2026-12-23](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51340331659)). На телефоне и с настоящим Supabase приложение не проверялось.

Это портфолио-проект, а не готовый продукт: экраны и функции ниже описаны по коду. Полное исходное ТЗ лежит в [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md), сверка ТЗ с кодом по пунктам — в [docs/STATUS.md](docs/STATUS.md).

> **English summary.** Otar is a Kotlin / Jetpack Compose (Material 3) Android app for small livestock farms in Kazakhstan: herd list, animal card (weight log with a Canvas chart, vet records, breeding with expected-birth calculation, cattle vaccination guide), farm finances, local reminders, PDF farm report and a listings marketplace with buyer-seller chat. The data lives in Supabase (Auth, PostgREST, Storage), with a cache of the animal list and market listings on the phone; the SQL schema and RLS policies are **not** in this repo. **The interface is in Russian only.** Kazakh localization, CSV import, groups, animal disposal and Supabase Realtime are in the spec but not implemented. **GitHub Actions builds it** without Supabase keys: unit tests, debug APK and lint pass ([run](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51340331659), details in [docs/BUILD.md](docs/BUILD.md)). It has not been tried on a phone or against a real Supabase project. The original Russian product spec is in [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md).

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

Скриншотов нет: на телефоне и эмуляторе приложение не запускалось.

## Сквозной сценарий: от входа до ожидаемой даты отёла

1. **Вход.** `OtarApp` показывает `SignInScreen`, пока нет сессии. Кнопка вызывает `signInWith(Email)` или `signUpWith(Email)`: [`MainActivity.kt#L62`](app/src/main/java/kz/otar/MainActivity.kt#L62), [`#L174`](app/src/main/java/kz/otar/MainActivity.kt#L174).
2. **Хозяйство.** Вкладка «Стадо» (`composable("animals")`, [`Stats.kt#L135`](app/src/main/java/kz/otar/Stats.kt#L135)) открывает `ListScreen`. Если у пользователя нет хозяйства, создаётся «Моё хозяйство»: [`Screens.kt#L131`](app/src/main/java/kz/otar/Screens.kt#L131).
3. **Новое животное.** Кнопка «+» открывает `AddAnimalSheet` ([`Screens.kt#L252`](app/src/main/java/kz/otar/Screens.kt#L252)). Сохранение вставляет строку в `animals`: [`MainActivity.kt#L324`](app/src/main/java/kz/otar/MainActivity.kt#L324).
4. **Карточка.** Нажатие на животное ведёт на маршрут `animal/{id}` → `AnimalScreen`: [`Stats.kt#L143`](app/src/main/java/kz/otar/Stats.kt#L143), [`Screens.kt#L361`](app/src/main/java/kz/otar/Screens.kt#L361).
5. **Случка.** У самки показывается `BreedingSection` ([`Screens.kt#L497`](app/src/main/java/kz/otar/Screens.kt#L497)). При сохранении ожидаемая дата родов считается по сроку вынашивания вида (`gestationDays`, `calcExpectedBirth`: [`HerdDates.kt#L10`](app/src/main/java/kz/otar/HerdDates.kt#L10)) и пишется в `breeding_records` ([`Breeding.kt#L159`](app/src/main/java/kz/otar/Breeding.kt#L159)).

Расчёт дат из шага 5 покрыт unit-тестом [`HerdDatesTest.kt`](app/src/test/java/kz/otar/HerdDatesTest.kt) на фиктивных датах. Для него есть отдельная сборка без Android SDK и Supabase, `./gradlew -p jvm-check test`: она берёт настоящие `HerdDates.kt` и `Breeds.kt` (см. [docs/BUILD.md](docs/BUILD.md#jvm-проверка-без-android-sdk)). Тот же тест выполняется при каждой сборке на GitHub Actions. Шаги 1–4 требуют настроенного Supabase и на устройстве не проверялись.

## Где данные реальные, демонстрационные и запланированные

- **Демо-данных нет.** Животные, объявления и сообщения приходят из Supabase; без сети показывается последний сохранённый на телефоне список животных и объявлений. В код встроены справочники: виды и породы, сроки вынашивания, статусы здоровья, типы ветзаписей, регионы, категории финансов, ориентировочный план прививок КРС.
- **Нужен бэкенд.** Свой проект Supabase с таблицами `profiles`, `farms`, `farm_members`, `animals`, `vet_records`, `weight_records`, `breeding_records`, `reminders`, `finance_records`, `market_listings`, `favorites`, `chats`, `messages` и bucket `animal-photos`. SQL-схемы и RLS-политик в репозитории нет.
- **Только в ТЗ, в коде нет:** казахский язык и переключатель языка, CSV-импорт, массовое добавление и групповые действия, группы и загоны, выбытие и архив, среднесуточный прирост, фильтр финансов по периоду и PDF по финансам, Supabase Realtime, сжатие фото, графики Vico (зависимость объявлена, но не используется). Подробности — в [docs/STATUS.md](docs/STATUS.md).

## Известные ограничения

- Удалить напоминание нельзя, можно только отметить выполненным. Уведомление о выполненном всё равно придёт в срок.
- Уведомление приходит только на телефон, где создано напоминание. Уведомления, созданные до версии с восстановлением, после перезагрузки телефона не вернутся.
- **Главный открытый риск: доступ к данным.** Приложение само запрашивает животных только текущего хозяйства, но защитить данные от чужого пользователя могут лишь политики RLS в базе Supabase. Их нет в репозитории, и проверить их отсюда нельзя.

## Языки

Интерфейс на русском, строки зашиты в Kotlin. В `res/values/strings.xml` есть только `app_name`, каталогов `values-kk` нет. Казахский язык **не поддерживается**.

## Сборка

[GitHub Actions](.github/workflows/android.yml) собирает приложение при каждом pull request и при push в `master`:

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

[Прогон 2026-12-25](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51725780580): 93 unit-теста прошли (даты, суммы, выход из аккаунта, напоминания, запросы к Supabase и экраны с сервером в памяти), APK собран, lint без ошибок (48 предупреждений и 7 подсказок). APK и отчёты лежат в артефактах прогона 7 дней. Для сборки у себя нужны JDK 21 и Android SDK с платформой 36.1.

Файл `local.properties` с ключами в `app/build.gradle.kts` необязателен, но без него приложение не сможет обратиться к Supabase. Настройка ключей и результаты сборки описаны в [docs/BUILD.md](docs/BUILD.md).
