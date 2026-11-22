import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// 카카오/구글/네이버 키와 서버 주소는 Git에서 제외되는 local.properties에서 읽는다.
//   kakao.nativeAppKey=<카카오 개발자 콘솔의 네이티브 앱 키>
//   google.webClientId=<구글 콘솔의 웹 클라이언트 ID> (비밀값 아님, FRONT_GOOGLE_LOGIN.md 기본값 사용)
//   naver.clientId=<네이버 개발자 센터 Client ID>
//   naver.clientSecret=<네이버 개발자 센터 Client Secret> (담당자가 별도 전달)
//   naver.clientName=<네이버 로그인 화면에 보일 앱 이름>
//   litcut.apiBaseUrl=https://<승인된-서버-호스트>/api/
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val kakaoNativeAppKey: String = localProperties.getProperty("kakao.nativeAppKey", "").trim()
// 공개 값(비밀 아님, FRONT_GOOGLE_LOGIN.md 1절). local.properties로 덮어쓸 수 있게 기본값만 둔다.
val googleWebClientId: String = localProperties.getProperty(
    "google.webClientId",
    "906843498452-1025igo71l8s7q1sqo60ilvc6ba5pdpf.apps.googleusercontent.com"
).trim()
val naverClientId: String = localProperties.getProperty("naver.clientId", "I6KZBmVM7joKGzFrOLKd").trim()
val naverClientSecret: String = localProperties.getProperty("naver.clientSecret", "").trim()
val naverClientName: String = localProperties.getProperty("naver.clientName", "Log-In").trim()
val apiBaseUrl: String = localProperties.getProperty("litcut.apiBaseUrl", "http://3.36.183.31:3000/api/").trim()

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
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        buildConfigField("String", "NAVER_CLIENT_ID", "\"$naverClientId\"")
        buildConfigField("String", "NAVER_CLIENT_SECRET", "\"$naverClientSecret\"")
        buildConfigField("String", "NAVER_CLIENT_NAME", "\"$naverClientName\"")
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
    implementation(libs.androidx.recyclerview)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.androidx.exifinterface)
    implementation("com.github.Dimezis:BlurView:version-2.0.3")
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.coil)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kakao.sdk.user)
    // 구글 로그인 (FRONT_GOOGLE_LOGIN.md)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    // 네이버 로그인 (FRONT_NAVER_LOGIN.md)
    implementation("com.navercorp.nid:oauth:5.10.0")
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
