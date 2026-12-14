plugins { alias(libs.plugins.android.application) }

// Cấu hình thật tải từ Firebase Console. Khi chưa có tệp, app vẫn chạy các nghiệp vụ hiện tại.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Override locally with -Pfixnear.apiBaseUrl=http://10.0.2.2:5150/ for the emulator.
val apiBaseUrl =
    providers.gradleProperty("fixnear.apiBaseUrl").orElse("http://192.168.100.156:5150/").get()

require(apiBaseUrl.matches(Regex("https?://[A-Za-z0-9.\\-\\[\\]:]+(?:/[A-Za-z0-9_./-]*)?/"))) {
    "fixnear.apiBaseUrl must be an http(s) base URL ending in /"
}

android {
    namespace = "com.example.fixnear"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "com.example.fixnear"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        debug { manifestPlaceholders["allowCleartext"] = "true" }
        release {
            manifestPlaceholders["allowCleartext"] = "false"
            optimization { enable = false }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
