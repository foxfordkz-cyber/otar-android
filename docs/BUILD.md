# Сборка Otar с чистого клона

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

`app/build.gradle.kts` читает `local.properties`, только если файл существует, поэтому сборка не требует ключей.
Без файла или без ключей поля `BuildConfig.SUPABASE_URL` и `BuildConfig.SUPABASE_KEY` получают строку `"null"`. APK соберётся, но вход и любые запросы к Supabase работать не будут.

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

## Результаты проверки (2026-12-19, облачный Linux-контейнер)

Проверка шла на чистом клоне `master` (`15e4307`) без `local.properties`, с OpenJDK 21.

1. **`./gradlew` → `Permission denied`.** В git у `gradlew` был режим `100644`. Исправлено в этой ветке (`100755`). На старом коммите можно запускать `sh ./gradlew …`.
2. **`sh ./gradlew testDebugUnitTest` → BUILD FAILED на конфигурации.** Wrapper скачал и проверил Gradle 9.3.1. Ошибка: `Plugin [id: 'com.android.application', version: '9.1.1'] was not found`, потому что сетевая политика контейнера отклоняет `dl.google.com` (HTTP 403 от прокси). `maven.google.com` переадресует туда же (301).
3. **Android SDK в контейнере нет** (`ANDROID_HOME` не задан, `sdkmanager` отсутствует). Платформа 36.1 и build-tools тоже скачиваются с `dl.google.com` и требуют принять лицензии SDK. По условиям задачи новые лицензии не принимались.
4. Поэтому **`testDebugUnitTest`, `assembleDebug` и `lintDebug` не выполнялись**, и их результат неизвестен. Компиляция Kotlin-кода приложения тоже не проверена.

### Что проверено вместо этого

- **Unit-тест [`HerdDatesTest`](../app/src/test/java/kz/otar/HerdDatesTest.kt): 5 из 5 прошли** в отдельном JVM-проекте (Kotlin 2.2.10, JUnit 4.13.2, артефакты с Maven Central). Тестируемые функции (`gestationDays`, `calcExpectedBirth`, `VaccineStep`, `CATTLE_VACCINE_PLAN`, `dateFromBirth`, `BREEDS`, `breedsFor`) скопированы скриптом дословно из `Breeding.kt`, `VaccineGuide.kt` и `Breeds.kt`.
- **Мутационная проверка:** если поменять срок стельности коровы с 285 на 280 дней, 2 теста из 5 падают.
- **Ресурсы:** все XML в `app/src/main` корректно разбираются. Все ссылки манифеста (`@mipmap/ic_launcher`, `@mipmap/ic_launcher_round`, `@xml/*`, `@string/app_name`, `@style/Theme.Otar`) и классы `.MainActivity` и `.ReminderReceiver` существуют. Authority `FileProvider` в манифесте (`${applicationId}.fileprovider`) совпадает с `PdfExport.kt`.
- **ТЗ:** `docs/TECHNICAL_SPEC.md` побайтно совпадает с прежним `README.md` из `master`.

### Не проверено

- Контрольная сумма `gradle-wrapper.jar`: `downloads.gradle.org` закрыт сетевой политикой. Jar отличается от того, что генерирует Gradle 9.3.1, и, видимо, создан более старой версией. Распознать и запустить дистрибутив 9.3.1 ему это не мешает.
- Запуск на эмуляторе или устройстве, работа с реальным Supabase.

## Как воспроизвести полную проверку

На машине с Android Studio или SDK (платформа 36.1 установлена, лицензии приняты владельцем машины) и доступом к `dl.google.com`:

```bash
git clone https://github.com/foxfordkz-cyber/otar-android.git && cd otar-android
```

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Итоговый APK: `app/build/outputs/apk/debug/app-debug.apk`, отчёт lint: `app/build/reports/`.
