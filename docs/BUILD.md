# Сборка Otar с чистого клона

**Проект собирается.** GitHub Actions выполняет `testDebugUnitTest`, `assembleDebug` и `lintDebug` на чистом клоне без ключей: [прогон 2026-12-23](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51340331659), коммит `e618ddd`. На телефоне, эмуляторе и с настоящим Supabase приложение не запускалось.

## Что нужно

| Компонент | Значение из репозитория |
|---|---|
| JDK | 21 для Gradle daemon (`gradle/gradle-daemon-jvm.properties`; если JDK 21 не найден, Gradle пытается скачать его через foojay). Байткод приложения — Java 11 (`compileOptions`) |
| Gradle | 9.3.1 через wrapper (`gradle/wrapper/gradle-wrapper.properties`, с `distributionSha256Sum`) |
| Android Gradle Plugin | 9.1.1 (`gradle/libs.versions.toml`) |
| Kotlin | 2.2.10, Compose compiler plugin, kotlinx-serialization |
| Android SDK | `compileSdk` 36 с `minorApiLevel = 1` (платформа 36.1), `targetSdk` 36, `minSdk` 26 |
| Репозитории | `google()` (`dl.google.com`), Maven Central, Gradle Plugin Portal |

## Ключи и `local.properties`

`app/build.gradle.kts` читает `local.properties`, только если файл существует, поэтому ключи для сборки не нужны. Сборка на GitHub это проверяет: файла там нет, а поля ниже равны `"null"`.
Без файла или без ключей поля `BuildConfig.SUPABASE_URL` и `BuildConfig.SUPABASE_KEY` получают строку `"null"`, и вход и любые запросы к Supabase работать не будут.

Чтобы запустить приложение со своим бэкендом, создайте `local.properties` в корне проекта (файл в `.gitignore`):

```properties
sdk.dir=/путь/к/Android/sdk
SUPABASE_URL=https://<ваш-проект>.supabase.co
SUPABASE_KEY=<anon key вашего проекта>
```

Схемы базы в репозитории нет, см. [STATUS.md](STATUS.md#что-требует-бэкенда).

## Команды

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew assembleDebug
```

```bash
./gradlew lintDebug
```

Debug-сборка подписывается стандартным debug-ключом Android SDK. Отдельной конфигурации подписи в проекте нет.

## Сборка на GitHub Actions

[`.github/workflows/android.yml`](../.github/workflows/android.yml) запускается при каждом pull request и при push в `master`: `ubuntu-latest`, JDK 21, права только на чтение, без секретов. APK и отчёты тестов и lint хранятся в артефактах прогона 7 дней.

[Первый прогон 2026-12-23](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51340331659) прошёл без изменений в коде, плагинах и версиях зависимостей: 12 тестов, 0 ошибок lint. [Прогон 2026-12-25](https://github.com/foxfordkz-cyber/otar-android/actions/runs/51725780580) с последними исправлениями:

| Проверка | Результат |
|---|---|
| `testDebugUnitTest` | 93 из 93 прошли. Экраны, 51 тест: `DatesOnScreensTest` 10, `FormStateTest` 9, `WordsOnScreensTest` 8, `LostConnectionTest` 5, `AnimalCardTest` 4, `ListingTest` 4, `NumbersOnScreensTest` 4, `OfflineMoneyTest` 3, `UnknownSexTest` 3, `FinanceScreenTest` 1. Остальное: `HerdDatesTest` 11, `LocalUserDataTest` 8, `DatesTest` 5, `ScheduledRemindersTest` 5, `SupabaseCallsTest` 5, `NumbersTest` 4, `PhoneTest` 2, `WordsTest` 1 и один пример из шаблона (`2 + 2`) |
| `assembleDebug` | `app-debug.apk`, 24 МБ |
| `lintDebug` | 0 ошибок, 48 предупреждений, 7 подсказок. Правила lint не отключены, baseline нет |
| Компилятор Kotlin | В приложении 2 предупреждения об устаревших API: `LocalClipboardManager` в `Family.kt`, `Icons.Outlined.Logout` в `Stats.kt` |

Предупреждения lint: 34 о версиях и записи зависимостей (`UseTomlInstead` 15, `NewerVersionAvailable` 10, `GradleDependency` 8, `AndroidGradlePluginVersion` 1), `UnusedResources` 7, `UseKtx` 5, `OldTargetApi` 1, `RedundantLabel` 1. Подсказки: `AutoboxingStateCreation` 7.

Тесты экранов открывают настоящие экраны Compose под Robolectric, вместо сети у них сервер в памяти (`FakeSupabase.kt`). Для них нужен образ Android 14, Robolectric скачивает его сам, поэтому папка с образами кешируется между прогонами. Ширина экрана в этих тестах 320dp: на более широком окно диалога под Robolectric не заканчивает разметку, и тест падает по времени.

### Не проверено

- Запуск на телефоне или эмуляторе, работа с настоящим Supabase.
- Инструментальные тесты (`connectedAndroidTest`) и release-сборка.

### Контрольная сумма `gradle-wrapper.jar`

Сверено 2026-12-23: SHA-256 файла (`76805e32…5493f3`) совпадает с суммой, которую Gradle публикует для wrapper версий 9.0.0 и 9.1.0. Это официальный jar, но старше дистрибутива 9.3.1, который он скачивает; 2026-12-19 он этот дистрибутив скачал и запустил.

## JVM-проверка без Android SDK

Чистые расчёты дат вынесены из `Breeding.kt` и `VaccineGuide.kt` в [`HerdDates.kt`](../app/src/main/java/kz/otar/HerdDates.kt) того же пакета `kz.otar`: `gestationDays`, `calcExpectedBirth`, `VaccineStep`, `CATTLE_VACCINE_PLAN`, `dateFromBirth`. Текст объявлений перенесён побайтно, без правок. Имена, подписи, пакет, сроки и поведение не изменились; новых зависимостей нет (только `java.util.Calendar`). `calcAge` и `daysUntil` остались в `Breeding.kt`: они зависят от текущей даты, `DatesTest` передаёт её явно. [`Breeds.kt`](../app/src/main/java/kz/otar/Breeds.kt) уже был без импортов и не менялся.

Объявления остались top-level в том же пакете, поэтому вызовы в `Breeding.kt` и `VaccineGuide.kt` не менялись. Android-модуль после переноса компилируется.

[`jvm-check/`](../jvm-check) — отдельная Gradle-сборка с плагином Kotlin/JVM 2.2.10 и JUnit 4.13.2 (те же версии, что у приложения). Она не входит в Android-проект и не меняет его Gradle-конфигурацию. Копий кода в ней нет: исходники берутся прямо из `app/`:

- production: `app/src/main/java/kz/otar/HerdDates.kt`, `app/src/main/java/kz/otar/Breeds.kt`;
- тест: `app/src/test/java/kz/otar/HerdDatesTest.kt` — тот же файл, что выполняет `testDebugUnitTest`.

Задача `verifySources` перед компиляцией печатает абсолютные пути этих файлов. Если шаблоны отберут что-то другое или ничего, она падает.

Нужны JDK 17+ и доступ к Maven Central и Gradle Plugin Portal. Android SDK, ключи и `local.properties` не нужны.

```bash
./gradlew -p jvm-check test
```

```bash
sh jvm-check/mutation-check.sh
```

Скрипт мутаций (нужны `git`, `tar`, `python3`) копирует рабочее дерево во временный каталог. Там он сначала проверяет, что тесты проходят, затем по очереди портит копию `HerdDates.kt` и требует падения именно тестов, а не компиляции или сети. В конце сверяет SHA-256 исходного файла.

Что покрывает `HerdDatesTest` (11 тестов):

- сроки по видам и запасной срок для неизвестного вида;
- конец месяца и года, отрицательный сдвиг;
- високосные годы, включая 2000 и 2100, и роды, выпадающие на 29 февраля;
- обратимость: для каждого дня 2023–2025 и каждого вида `dateFromBirth(calcExpectedBirth(d), -срок) == d`. Результат сверяется с `java.time.LocalDate.plusDays` как с независимым календарём; срок берётся из `gestationDays`, вторых правил нет;
- 10 часовых поясов (UTC, Asia/Almaty, Asia/Qyzylorda, Asia/Aqtau, Europe/Moscow, America/New_York, America/Sao_Paulo, Australia/Lord_Howe, Pacific/Kiritimati, Pacific/Pago_Pago): результат одинаков;
- локали `ru-RU` и `kk-KZ`: в датах ASCII-цифры;
- некорректный ввод (`""`, `2026/03/01`, `01.03.2026`, `2026-03`, `abcd-ef-gh`, ` 2026-03-01`, `2026-03-xx`) → `""` у `calcExpectedBirth` и `null` у `dateFromBirth`.

Перед переносом тот же набор из 11 тестов прошёл и на исходном коде `6230b57` (во временном проекте, только для сравнения). Результаты до и после переноса совпали.

### Результаты (2026-12-19)

С тех пор `jvm-check` и скрипт мутаций не перезапускались. Сам `HerdDatesTest` проходит в сборке на GitHub.

- `./gradlew -p jvm-check test` → **BUILD SUCCESSFUL, 11 из 11 PASSED**. Первые попытки падали с HTTP 429 (Too Many Requests) от Maven Central, на третьей прошли. Ограничения сети не обходились.
- `sh jvm-check/mutation-check.sh` → базовый прогон в копии прошёл, все три мутации пойманы:
  - срок коровы 285 → 280: 6 из 11 упали;
  - `dateFromBirth` с лишним днём: 6 из 11;
  - месяц без `- 1` в `calcExpectedBirth`: 7 из 11.

  SHA-256 исходного `HerdDates.kt` не изменился: `fcf15058…94ffa`.

### Что JVM-проверка не доказывает

- Ничего об APK, lint и остальных файлах приложения: их проверяет сборка на GitHub Actions.
- Время суток берётся из реальных часов (`Calendar.getInstance()`). Для перечисленных поясов дата от него не зависит, но перебор всех моментов суток не выполнялся.

### Замечания о существующем поведении (не исправлялось, тестами не закреплено)

Разведочный прогон на исходном коде показал:

- Разбор нестрогий (`Calendar` lenient): `dateFromBirth("2026-02-30", 0)` → `2026-03-02`, `calcExpectedBirth("2026-13-01", "cow")` → `2027-10-13`. Лишние части игнорируются: `2026-03-01-99` → `2026-03-01`.
- Формат `"%04d-%02d-%02d".format(...)` зависит от локали устройства: в `ar-EG`, `fa-IR` и `th-TH-u-nu-thai` получаются не-ASCII цифры (например, `٢٠٢٦-٠٣-٠١`), а такая дата уходит в `breeding_records.expected_birth`. Для `ru` и `kk` цифры ASCII.
- В поясе с пропущенным днём (`Pacific/Apia`, 2011-12-30) `dateFromBirth("2011-12-29", 1)` → `2011-12-31`.

## Как собрать у себя

Нужны JDK 21, Android SDK с принятыми лицензиями (платформа 36.1) и доступ к `dl.google.com`:

```bash
git clone https://github.com/foxfordkz-cyber/otar-android.git && cd otar-android
```

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Итоговый APK: `app/build/outputs/apk/debug/app-debug.apk`, отчёт lint: `app/build/reports/`.
