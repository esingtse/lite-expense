import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun localValue(key: String, fallback: String = ""): String =
    (localProps.getProperty(key) ?: fallback)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

android {
    namespace = "com.esing.jizhang"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.esing.jizhang"
        minSdk = 26
        targetSdk = 36
        // 每次发版必须递增 versionCode，并同步更新 versionName
        versionCode = 49
        versionName = "1.7.1"
        buildConfigField("String", "IFLYTEK_APP_ID", "\"${localValue("iflytek.appId")}\"")
        buildConfigField("String", "IFLYTEK_API_KEY", "\"${localValue("iflytek.apiKey")}\"")
        buildConfigField("String", "IFLYTEK_API_SECRET", "\"${localValue("iflytek.apiSecret")}\"")
        buildConfigField("String", "SYNC_SERVER", "\"${localValue("sync.server")}\"")
        buildConfigField("String", "SYNC_TOKEN", "\"${localValue("sync.token")}\"")
        // 检查更新默认复用同步服务器；也可单独指定静态更新站点
        buildConfigField("String", "UPDATE_SERVER", "\"${localValue("update.server")}\"")
    }

    signingConfigs {
        create("release") {
            val storePath = localProps.getProperty("release.storeFile").orEmpty()
            if (storePath.isNotBlank()) {
                storeFile = rootProject.file(storePath)
                storePassword = localProps.getProperty("release.storePassword").orEmpty()
                keyAlias = localProps.getProperty("release.keyAlias").orEmpty()
                keyPassword = localProps.getProperty("release.keyPassword").orEmpty()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
