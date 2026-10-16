package com.example.login_team

import android.app.Application
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.SessionExpiryNotifier
import com.kakao.sdk.common.KakaoSdk

class LoginApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthTokenStore.init(this)
        SessionExpiryNotifier.install(this)
        // 네이티브 앱 키가 local.properties에 없으면 SDK를 초기화하지 않는다 (LoginActivity에서 안내).
        if (isKakaoConfigured()) {
            KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        }
    }

    companion object {
        fun isKakaoConfigured(): Boolean = BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()
    }
}
