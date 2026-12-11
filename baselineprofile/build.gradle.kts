// Collects the app's Baseline Profile (D55): drives a logged-in `.benchmark` install through the
// main journeys and records which code runs, so a fresh install starts precompiled. Run on a
// phone with the `baseline` build installed; the result goes to app/src/main/baseline-prof.txt.
plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "com.grabsterstudios.materialx.baselineprofile"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 31
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("baseline") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro)
}
