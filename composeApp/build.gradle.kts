import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)     // KMP-aware Android library (AGP 9+)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

/**
 * Generates the platform `actual object SupabaseConfig` from the credentials read from
 * local.properties (gitignored). One file per platform, both wiring the same values.
 *
 * Declared as a typed task (inputs/outputs) instead of an ad-hoc task with a `doLast` block
 * capturing the build script, so it is compatible with the configuration cache.
 *
 * Declared after the `plugins {}` block because Gradle requires that block to be the first
 * statement of the script.
 */
abstract class GenerateSupabaseConfigTask : DefaultTask() {

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val fileName: Property<String>

    @get:Input
    abstract val supabaseUrl: Property<String>

    @get:Input
    abstract val supabaseKey: Property<String>

    @get:Input
    abstract val googleWebClientId: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val packageNameValue = packageName.get()
        val targetDir = outputDirectory.get().asFile.resolve(packageNameValue.replace('.', '/'))
        targetDir.mkdirs()
        targetDir.resolve(fileName.get()).writeText(
            """
            package $packageNameValue

            actual object SupabaseConfig {
                actual val url: String = "${supabaseUrl.get().escapeForKotlinString()}"
                actual val key: String = "${supabaseKey.get().escapeForKotlinString()}"
                actual val googleWebClientId: String = "${googleWebClientId.get().escapeForKotlinString()}"
            }
            """.trimIndent() + "\n"
        )
    }

    private fun String.escapeForKotlinString(): String = buildString {
        for (char in this@escapeForKotlinString) {
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
    }
}

// Load credentials from local.properties (gitignored)
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { localProperties.load(it) }
}
val supabaseUrlValue = (localProperties["supabase.url"] as? String).orEmpty()
val supabaseKeyValue = (localProperties["supabase.key"] as? String).orEmpty()
val googleWebClientIdValue = (localProperties["google.web.client.id"] as? String).orEmpty()

// Generated SupabaseConfig actuals (one per platform source set)
val generateIosSupabaseConfig = tasks.register<GenerateSupabaseConfigTask>("generateIosSupabaseConfig") {
    description = "Generates SupabaseConfig.ios.kt for the iosMain source set"
    group = "build"
    packageName.set("com.oppositrack.core.data")
    fileName.set("SupabaseConfig.ios.kt")
    this.supabaseUrl.set(supabaseUrlValue)
    this.supabaseKey.set(supabaseKeyValue)
    this.googleWebClientId.set(googleWebClientIdValue)
    outputDirectory.set(layout.buildDirectory.dir("generated/supabase/iosMain/kotlin"))
}

val generateAndroidSupabaseConfig = tasks.register<GenerateSupabaseConfigTask>("generateAndroidSupabaseConfig") {
    description = "Generates SupabaseConfig.android.kt for the androidMain source set"
    group = "build"
    packageName.set("com.oppositrack.core.data")
    fileName.set("SupabaseConfig.android.kt")
    this.supabaseUrl.set(supabaseUrlValue)
    this.supabaseKey.set(supabaseKeyValue)
    this.googleWebClientId.set(googleWebClientIdValue)
    outputDirectory.set(layout.buildDirectory.dir("generated/supabase/androidMain/kotlin"))
}

compose {
    // Coil 3.6.3 declara Skiko 0.150.1; Compose 1.13 resuelve 0.156.1.
    // El uso de Skiko por parte de Coil (AsyncImage) es compatible con la versión resuelta.
    dependencyCompatibility {
        exclude("org.jetbrains.skiko")
    }
}

kotlin {
    compilerOptions {
        // SupabaseConfig es un expect object; el aviso es solo de beta de expect/actual classes.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.oppositrack.composeapp"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 24

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }

        // Compose Multiplatform resources and Android resources
        androidResources {
            enable = true
        }

        // Enable JVM unit tests (commonTest runs as Android host tests)
        withHostTestBuilder {}.configure {}
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        androidMain {
            // Generated SupabaseConfig.android.kt from local.properties
            kotlin.srcDir(generateAndroidSupabaseConfig)

            dependencies {
                implementation(libs.compose.uiToolingPreview)
                implementation(libs.androidx.activity.compose)

                // Koin Android
                implementation(libs.koin.android)

                // Ktor Android (OkHttp: necesario para WebSockets de Realtime)
                implementation(libs.ktor.client.okhttp)

                // Google Sign-In (Android native via Credential Manager)
                implementation(libs.credentials)
                implementation(libs.credentials.play.services)
                implementation(libs.google.identity)

                // Firebase Cloud Messaging (push Android)
                implementation(libs.firebase.messaging)
            }
        }

        iosMain {
            // Generated SupabaseConfig.ios.kt from local.properties
            kotlin.srcDir(generateIosSupabaseConfig)

            dependencies {
                // Ktor Darwin (iOS)
                implementation(libs.ktor.client.darwin)
            }
        }

        commonMain.dependencies {
            // Compose
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            // Navigation
            implementation(libs.navigation.compose)

            // Koin
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            // Supabase Realtime (chat en vivo)
            implementation(libs.supabase.realtime)

            // Supabase Edge Functions (exportar/borrar cuenta)
            implementation(libs.supabase.functions)

            // Ktor
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.serialization)
            implementation(libs.ktor.client.logging)

            // Kotlinx
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)

            // Coil
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)

            // Supabase
            implementation(libs.supabase.postgrest)
            implementation(libs.supabase.auth)
            implementation(libs.supabase.storage)

            // Persistent cache (replaces MVP in-memory cache - see CACHE_MIGRATION_PLAN.md)
            implementation(libs.multiplatform.settings)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
