plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.curlyahn.dotbible"
    compileSdk = 35

    val releaseVersion = (System.getenv("RELEASE_VERSION") ?: "1.0.0").removePrefix("v")
    val (vMajor, vMinor, vPatch) = (releaseVersion.split(".").map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)).take(3)

    defaultConfig {
        applicationId = "com.curlyahn.dotbible"
        minSdk = 26
        targetSdk = 35
        // 빌드한 시각(분)으로 매김 → 나중에 만든 APK(테스트·정식 모두)가 항상 앞의 것을 덮어 설치됨
        versionCode = (System.currentTimeMillis() / 60_000L - 29_000_000L).toInt()
        versionName = releaseVersion
    }

    signingConfigs {
        // 가족용 앱: 테스트·정식 빌드 모두 같은 키로 서명 → 정식판을 테스트판 위에 덮어 설치해도 기록 유지
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-test.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
            resValue("string", "app_name", "닷바이블")
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            // 안 쓰는 코드·리소스를 빼서 몸집을 줄임 (assets 의 성경/찬송 DB는 그대로)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            resValue("string", "app_name", "닷바이블")
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    androidResources { noCompress += "db" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.media:media:1.7.0")   // 알림창 미디어 조절(재생·일시정지)
}
