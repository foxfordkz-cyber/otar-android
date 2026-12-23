# Сборка Otar с чистого клона

**Проверка 2026-12-23: сборка не запускалась.** В этот раз документация только сверена с кодом чтением: Gradle, unit-тесты, `jvm-check`, lint и приложение не запускались. Все результаты прогонов ниже получены раньше, 2026-12-19, и сейчас не повторялись. Собирается ли APK, неизвестно.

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

`app/build.gradle.kts` читает `local.properties`, только если файл существует, поэтому по конфигурации ключи для сборки не нужны.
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

## Результаты прежней проверки (2026-12-19, облачный Linux-контейнер)

Проверка шла на чистом клоне `master` (`15e4307`) без `local.properties`, с OpenJDK 21. Пункты 2–4 повторно подтверждены на коммите `6230b57` с первой версией этих документов: та же ошибка, `dl.google.com` → 403.

1. **`./gradlew` → `Permission denied`.** В git у `gradlew` был режим `100644`. Исправлено вместе с этим документом (`100755`). На старом коммите можно запускать `sh ./gradlew …`.
2. **`sh ./gradlew testDebugUnitTest` → BUILD FAILED на конфигурации.** Wrapper скачал и проверил Gradle 9.3.1. Ошибка: `Plugin [id: 'com.android.application', version: '9.1.1'] was not found`, потому что сетевая политика контейнера отклоняет `dl.google.com` (HTTP 403 от прокси). `maven.google.com` переадресует туда же (301).
3. **Android SDK в контейнере нет** (`ANDROID_HOME` не задан, `sdkmanager` отсутствует). Платформа 36.1 и build-tools тоже скачиваются с `dl.google.com` и требуют принять лицензии SDK. По условиям задачи новые лицензии не принимались.
4. Поэтому **`testDebugUnitTest`, `assembleDebug` и `lintDebug` не выполнялись**, и их результат неизвестен. Компиляция Kotlin-кода приложения тоже не проверена.

### Что проверено вместо этого

- **Unit-тест `HerdDatesTest` на production-коде: 11 из 11 прошли** через изолированную JVM-проверку, см. [ниже](#jvm-проверка-без-android-sdk).
- **Мутационная проверка:** три мутации во временной копии `HerdDates.kt` пойманы (6, 6 и 7 упавших тестов из 11).
- **Ресурсы:** все XML в `app/src/main` корректно разбираются. Все ссылки манифеста (`@mipmap/ic_launcher`, `@mipmap/ic_launcher_round`, `@xml/*`, `@string/app_name`, `@style/Theme.Otar`) и классы `.MainActivity` и `.ReminderReceiver` существуют. Authority `FileProvider` в манифесте (`${applicationId}.fileprovider`) совпадает с `PdfExport.kt`.
- **ТЗ:** `docs/TECHNICAL_SPEC.md` побайтно совпадает с прежним `README.md` из `master`.

### Не проверено

- Запуск на эмуляторе или устройстве, работа с реальным Supabase.

### Контрольная сумма `gradle-wrapper.jar`

Сверено 2026-12-23: SHA-256 файла (`76805e32…5493f3`) совпадает с суммой, которую Gradle публикует для wrapper версий 9.0.0 и 9.1.0. Это официальный jar, но старше дистрибутива 9.3.1, который он скачивает; 2026-12-19 он этот дистрибутив скачал и запустил.

## JVM-проверка без Android SDK

Чистые расчёты дат вынесены из `Breeding.kt` и `VaccineGuide.kt` в [`HerdDates.kt`](../app/src/main/java/kz/otar/HerdDates.kt) того же пакета `kz.otar`: `gestationDays`, `calcExpectedBirth`, `VaccineStep`, `CATTLE_VACCINE_PLAN`, `dateFromBirth`. Текст объявлений перенесён побайтно, без правок. Имена, подписи, пакет, сроки и поведение не изменились; новых зависимостей нет (только `java.util.Calendar`). `calcAge` и `daysUntil` остались в `Breeding.kt`: они зависят от текущей даты и тестами не покрыты. [`Breeds.kt`](../app/src/main/java/kz/otar/Breeds.kt) уже был без импортов и не менялся.

Почему это безопасно для приложения: объявления остались top-level в том же пакете, поэтому вызовы в `Breeding.kt` и `VaccineGuide.kt` разрешаются без правок. Меняется только имя JVM-фасада (`BreedingKt`/`VaccineGuideKt` → `HerdDatesKt`), а на него никто не ссылается: нет Java-кода, рефлексии и правил ProGuard (`isMinifyEnabled = false`). Каждый символ объявлен ровно один раз (проверено поиском по `app/src/main`). **Компиляция Android-модуля после переноса не проверялась**: в среде нет SDK.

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

- `./gradlew -p jvm-check test` → **BUILD SUCCESSFUL, 11 из 11 PASSED**. Первые попытки падали с HTTP 429 (Too Many Requests) от Maven Central, на третьей прошли. Ограничения сети не обходились.
- `sh jvm-check/mutation-check.sh` → базовый прогон в копии прошёл, все три мутации пойманы:
  - срок коровы 285 → 280: 6 из 11 упали;
  - `dateFromBirth` с лишним днём: 6 из 11;
  - месяц без `- 1` в `calcExpectedBirth`: 7 из 11.

  SHA-256 исходного `HerdDates.kt` не изменился: `fcf15058…94ffa`.

### Что JVM-проверка не доказывает

- Ничего о сборке APK, lint и компиляции остальных файлов приложения: Compose, Supabase и Android-код в неё не входят.
- Время суток берётся из реальных часов (`Calendar.getInstance()`). Для перечисленных поясов дата от него не зависит, но перебор всех моментов суток не выполнялся.

### Замечания о существующем поведении (не исправлялось, тестами не закреплено)

Разведочный прогон на исходном коде показал:

- Разбор нестрогий (`Calendar` lenient): `dateFromBirth("2026-02-30", 0)` → `2026-03-02`, `calcExpectedBirth("2026-13-01", "cow")` → `2027-10-13`. Лишние части игнорируются: `2026-03-01-99` → `2026-03-01`.
- Формат `"%04d-%02d-%02d".format(...)` зависит от локали устройства: в `ar-EG`, `fa-IR` и `th-TH-u-nu-thai` получаются не-ASCII цифры (например, `٢٠٢٦-٠٣-٠١`), а такая дата уходит в `breeding_records.expected_birth`. Для `ru` и `kk` цифры ASCII.
- В поясе с пропущенным днём (`Pacific/Apia`, 2011-12-30) `dateFromBirth("2011-12-29", 1)` → `2011-12-31`.

## Как воспроизвести полную проверку

На машине с Android Studio или SDK (платформа 36.1 установлена, лицензии приняты владельцем машины) и доступом к `dl.google.com`:

```bash
git clone https://github.com/foxfordkz-cyber/otar-android.git && cd otar-android
```

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Итоговый APK: `app/build/outputs/apk/debug/app-debug.apk`, отчёт lint: `app/build/reports/`.
