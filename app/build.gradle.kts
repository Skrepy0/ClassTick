plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.skrepy.classtick"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.skrepy.classtick"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("appVersionCode").get().toInt()
        versionName = providers.gradleProperty("appVersionName").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val signingPath = System.getenv("CLASSTICK_KEYSTORE_PATH")
    if (!signingPath.isNullOrBlank()) {
        signingConfigs.create("release") {
            storeFile = file(signingPath)
            storePassword = System.getenv("CLASSTICK_STORE_PASSWORD")
            keyAlias = System.getenv("CLASSTICK_KEY_ALIAS")
            keyPassword = System.getenv("CLASSTICK_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            if (!signingPath.isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime)
    implementation(libs.lifecycle.livedata)
    implementation("io.noties.markwon:core:4.6.2")
    testImplementation(libs.junit)
    testImplementation(libs.arch.core.testing)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
