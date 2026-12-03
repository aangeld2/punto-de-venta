import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

fun prop(name: String): String = providers.gradleProperty(name).get()

// El ID de cliente WEB de Google (no es secreto) va en local.properties: googleWebClientId=xxxx.apps.googleusercontent.com
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.vendofacil.app"
    compileSdk = 37

    defaultConfig {
        applicationId = prop("vendo.applicationId")
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "SUPABASE_URL", "\"${prop("vendo.supabaseUrl")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${prop("vendo.supabasePublishableKey")}\"")
        buildConfigField("String", "DOWNLOAD_URL", "\"${prop("vendo.downloadUrl")}\"")
        buildConfigField("String", "SUPPORT_EMAIL", "\"${prop("vendo.supportEmail")}\"")
        buildConfigField("String", "PRIVACY_URL", "\"${prop("vendo.privacyUrl")}\"")
        buildConfigField("String", "TERMS_URL", "\"${prop("vendo.termsUrl")}\"")
        buildConfigField("String", "DELETE_ACCOUNT_URL", "\"${prop("vendo.deleteAccountUrl")}\"")
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            "\"${localProps.getProperty("googleWebClientId", "")}\""
        )
    }

    buildTypes {
        debug {
            buildConfigField(
                "boolean",
                "DEV_UNLOCK",
                providers.gradleProperty("vendo.devUnlock").getOrElse("false")
            )
        }
        release {
            buildConfigField("boolean", "DEV_UNLOCK", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true   // java.time en Android 7 (API 24)
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg(
        "room.schemaLocation",
        "$projectDir/schemas"
    )   // RF-LOC-06: esquemas versionados para migraciones
}

dependencies {
    coreLibraryDesugaring(libs.desugar)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.navigation.suite)   // navegación adaptable M3 (barra / riel)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)

    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose)

    implementation(libs.browser)   // Stripe Checkout en una pestaña personalizada
    implementation(libs.shimmer)          // siluetas de carga con brillo
    implementation(libs.vico.compose.m3)  // gráficas de estadísticas
    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.exifinterface)
    implementation(libs.appcompat)   // idioma por app (AppCompatDelegate.setApplicationLocales) desde Android 7

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}
