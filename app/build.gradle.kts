import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Release signing: reads key.properties in the project root (never committed).
// Without it the release APK is left unsigned rather than signed with the public debug key.
val keyProps = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun property(name: String) = (findProperty(name) as String?)?.trim().orEmpty()

// -PapiBaseUrl=https://your-domain.com
val apiBaseUrl = property("apiBaseUrl").ifEmpty { "https://amrohub.space" }
require(Regex("https://[A-Za-z0-9._~:/-]+").matches(apiBaseUrl)) { "apiBaseUrl must be an https URL" }

// -PstripeTestLink=https://buy.stripe.com/test_...  (TEST mode Payment Link only)
val stripeTestLink = property("stripeTestLink")
require(stripeTestLink.isEmpty() || Regex("https://buy\\.stripe\\.com/test_[A-Za-z0-9]+").matches(stripeTestLink)) {
    "stripeTestLink must be a Stripe TEST Payment Link (https://buy.stripe.com/test_...)"
}

android {
    namespace = "com.gazahub.app"
    // The current Compose and Coil releases need Android 37.1 or later to compile against.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // Same id as the Flutter app so it can replace it and reuse its Firebase setup.
        applicationId = "com.gazahub.gazahub_app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "2.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "STRIPE_TEST_LINK", "\"$stripeTestLink\"")
    }

    signingConfigs {
        if (keyProps.containsKey("storeFile")) {
            create("release") {
                storeFile = rootProject.file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    lint {
        textReport = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation(libs.coroutines.android)
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation)
    implementation(libs.androidx.splash)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.espresso)
    androidTestImplementation(libs.mockwebserver)
    debugImplementation(libs.compose.ui.test.manifest)
}

// Firebase push is only wired when app/google-services.json is present.
// Without it the app still builds and runs, with push notifications disabled.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}
