plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.trinetra.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.trinetra.app"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0-hackathon"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    // ⚠️ TEAM NOTE (Member 3): DO NOT add any tasks.withType<KotlinCompile> { exclude(...) } block here.
    // The ai/kavach/app/** sources (CallViewModel, SimulatedCallScreen, KavachSecurity, Theme)
    // are Member 3 deliverables and MUST be compiled. Excluding them silently drops
    // the entire safety UI and privacy logger from the build. — @shantanu7410
}

dependencies {
    // ⚠️ TEAM NOTE: All four modules are required. Do not remove any of these.
    implementation(project(":core-contracts"))   // Member 3: contracts, mocks
    implementation(project(":audio-engine"))     // Member 1/2: Whisper offline engine
    implementation(project(":risk-engine"))      // Member 2: DeterministicRiskEngine
    implementation(project(":safety-controller")) // Member 3: SafetyController

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.google.material)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}