package com.example.login_team

import android.app.Application
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.SessionExpiryNotifier
import com.kakao.sdk.common.KakaoSdk
import com.navercorp.nid.NaverIdLoginSDK

class LoginApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthTokenStore.init(this)
        SessionExpiryNotifier.install(this)
        // 네이티브 앱 키가 local.properties에 없으면 SDK를 초기화하지 않는다 (LoginActivity에서 안내).
        if (isKakaoConfigured()) {
            KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        }
        // Client Secret까지 있어야 네이버 로그인 화면이 정상 동작한다 (FRONT_NAVER_LOGIN.md 1절).
        if (isNaverConfigured()) {
            NaverIdLoginSDK.initialize(
                this,
                BuildConfig.NAVER_CLIENT_ID,
                BuildConfig.NAVER_CLIENT_SECRET,
                BuildConfig.NAVER_CLIENT_NAME
            )
        }
    }

    companion object {
        fun isKakaoConfigured(): Boolean = BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()
        fun isGoogleConfigured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
        fun isNaverConfigured(): Boolean =
            BuildConfig.NAVER_CLIENT_ID.isNotBlank() && BuildConfig.NAVER_CLIENT_SECRET.isNotBlank()
    }
}
