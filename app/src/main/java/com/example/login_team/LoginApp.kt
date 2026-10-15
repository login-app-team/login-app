package com.example.login_team

import android.app.Application
import com.example.login_team.common.AuthTokenStore

class LoginApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthTokenStore.init(this)
    }
}
