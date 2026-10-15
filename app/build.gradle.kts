import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// 카카오 네이티브 앱 키·서버 주소는 Git에서 제외되는 local.properties에서 읽는다.
//   kakao.nativeAppKey=<카카오 개발자 콘솔의 네이티브 앱 키>
//   litcut.apiBaseUrl=https://<승인된-서버-호스트>/api/
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val kakaoNativeAppKey: String = localProperties.getProperty("kakao.nativeAppKey", "").trim()
val apiBaseUrl: String = localProperties.getProperty("litcut.apiBaseUrl", "http://52.53.12.26:3000/api/").trim()

android {
    namespace = "com.example.login_team"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.login_team"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        // 카카오 로그인 리다이렉트 스킴(kakao{앱키}). 키가 없으면 어떤 앱과도 겹치지 않는 값을 넣는다.
        manifestPlaceholders["kakaoScheme"] =
            if (kakaoNativeAppKey.isNotEmpty()) "kakao$kakaoNativeAppKey" else "kakao-not-configured"
    }

    buildFeatures {
        buildConfig = true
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation("com.github.Dimezis:BlurView:version-2.0.3")
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.coil)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kakao.sdk.user)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
