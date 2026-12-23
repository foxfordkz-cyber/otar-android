// Компилирует НАСТОЯЩИЕ файлы приложения (без копий) и настоящий HerdDatesTest.kt
// обычным Kotlin/JVM, без Android SDK, Compose и Supabase.
// Не заменяет testDebugUnitTest/assembleDebug и ничего не говорит о сборке APK.

plugins {
    kotlin("jvm") version "2.2.10" // та же версия Kotlin, что у приложения
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation("junit:junit:4.13.2") // та же версия JUnit, что у приложения
}

val appMain: File = rootDir.resolve("../app/src/main/java").canonicalFile
val appTest: File = rootDir.resolve("../app/src/test/java").canonicalFile
val productionFiles = listOf("kz/otar/HerdDates.kt", "kz/otar/Breeds.kt")
val testFiles = listOf("kz/otar/HerdDatesTest.kt")

kotlin {
    sourceSets {
        named("main") {
            kotlin.setSrcDirs(listOf(appMain))
            kotlin.setIncludes(productionFiles)
        }
        named("test") {
            kotlin.setSrcDirs(listOf(appTest))
            kotlin.setIncludes(testFiles)
        }
    }
}

// Защита от тихой ошибки: шаблоны include должны найти ровно эти файлы приложения.
val verifySources by tasks.registering {
    val mainFiles = kotlin.sourceSets["main"].kotlin
    val testSet = kotlin.sourceSets["test"].kotlin
    doLast {
        fun check(label: String, root: File, expected: List<String>, actual: Set<File>) {
            val want = expected.map { root.resolve(it).canonicalFile }.toSet()
            val got = actual.map { it.canonicalFile }.toSet()
            require(got == want) { "$label: ожидались $want, найдено $got" }
            got.sorted().forEach { println("$label: $it") }
        }
        check("production", appMain, productionFiles, mainFiles.files)
        check("test", appTest, testFiles, testSet.files)
    }
}

tasks.named("compileKotlin") { dependsOn(verifySources) }

tasks.test {
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
