// Generates the app's Baseline Profile: the code ART compiles ahead of time at install, so Home starts
// and moves smoothly from the first swipe after an update. Run it on an emulator (API 33+), never on a
// phone in use, then copy the result over app/src/main/generated/baselineProfiles/baseline-prof.txt:
//   ./gradlew :app:assembleNonMinifiedRelease :baselineprofile:assembleNonMinifiedRelease
//   adb -s <emulator> install -r app/build/outputs/apk/nonMinifiedRelease/app-nonMinifiedRelease.apk
//   adb -s <emulator> install -r -t baselineprofile/build/outputs/apk/nonMinifiedRelease/baselineprofile-nonMinifiedRelease.apk
//   adb -s <emulator> shell am instrument -w -e targetAppId media.whitewhale.iduo \
//       -e androidx.benchmark.enabledRules BaselineProfile \
//       media.whitewhale.iduo.baselineprofile/androidx.test.runner.AndroidJUnitRunner
//   adb -s <emulator> pull /sdcard/Android/media/media.whitewhale.iduo.baselineprofile/BaselineProfileGenerator_generate-baseline-prof.txt
plugins {
    id("com.android.test")
    id("org.jetbrains.kotlin.android")
    id("androidx.baselineprofile")
}

android {
    namespace = "media.whitewhale.iduo.baselineprofile"
    compileSdk = 36
    defaultConfig {
        minSdk = 31
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation("androidx.test.ext:junit:1.3.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation("androidx.benchmark:benchmark-macro-junit4:1.4.1")
}
