plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.hotel"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.hotel"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "4.0 Pro"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
