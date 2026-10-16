package com.example.login_team.common

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.example.login_team.auth.LoginActivity
import com.example.login_team.auth.SignUpActivity
import com.example.login_team.auth.SocialSignupActivity
import com.example.login_team.onboarding.OnboardingActivity
import com.example.login_team.tour.TourActivity
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

// 세션 만료(refresh 실패 또는 refresh token 없이 보호 API 401)를 화면에 알려 로그인 화면으로 보낸다.
// 공통 BaseActivity가 없어서 Activity마다 구독하지 않고 Application 수준에서 현재 화면을 추적해 처리한다.
// - 여러 요청이 동시에 실패해도 expiredHandled로 한 번만 처리하고, 새 세션이 저장되면 reset()으로 다시 연다.
// - 앱이 백그라운드면(Android 10+ 백그라운드 Activity 시작 제한) 대기했다가 다음 화면 복귀 때 이동한다.
object SessionExpiryNotifier : Application.ActivityLifecycleCallbacks {

    // 이미 로그인·가입 흐름에 있는 화면에서는 이동하지 않는다.
    private val authFlowActivities: Set<Class<out Activity>> = setOf(
        LoginActivity::class.java,
        SocialSignupActivity::class.java,
        OnboardingActivity::class.java,
        SignUpActivity::class.java,
        TourActivity::class.java
    )

    private val expiredHandled = AtomicBoolean(false)

    // 생명주기 콜백(메인 스레드)에서 갱신한다.
    private var resumedActivity: WeakReference<Activity>? = null

    // 백그라운드에서 만료돼 다음 화면 복귀 때 로그인으로 보내야 하는지. reset()은 다른 스레드에서도 호출된다.
    @Volatile
    private var pendingNavigation = false

    // install() 전(JVM 단위 테스트 등 Application이 없는 환경)에는 null이라 화면 처리 없이 지나간다.
    @Volatile
    private var postToMain: ((() -> Unit) -> Unit)? = null

    fun install(app: Application) {
        val handler = Handler(Looper.getMainLooper())
        postToMain = { block -> handler.post(block) }
        app.registerActivityLifecycleCallbacks(this)
    }

    // OkHttp·코루틴 스레드에서 호출될 수 있다. 화면 처리는 메인 스레드로 넘긴다.
    fun notifyExpired() {
        if (!expiredHandled.compareAndSet(false, true)) return
        postToMain?.invoke { handleExpiredOnMain() }
    }

    // 사용자가 직접 로그아웃한 경우: 남은 요청이 401을 받아도 만료 안내를 띄우지 않는다 (다음 로그인 때 reset).
    fun suppressUntilNextSession() {
        pendingNavigation = false
        expiredHandled.set(true)
    }

    // 새 세션이 저장되면 다음 만료를 다시 처리할 수 있게 한다.
    fun reset() {
        pendingNavigation = false
        expiredHandled.set(false)
    }

    private fun handleExpiredOnMain() {
        val activity = resumedActivity?.get()
        if (activity == null || activity.isFinishing) {
            pendingNavigation = true
        } else {
            openLogin(activity)
        }
    }

    private fun openLogin(from: Activity) {
        pendingNavigation = false
        if (from.javaClass in authFlowActivities) return
        from.startActivity(Intent(from, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(LoginActivity.EXTRA_SESSION_EXPIRED, true)
        })
    }

    override fun onActivityResumed(activity: Activity) {
        resumedActivity = WeakReference(activity)
        if (pendingNavigation) openLogin(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumedActivity?.get() === activity) resumedActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}

    // ─── 테스트 전용 ───
    internal fun setMainDispatcherForTesting(dispatcher: ((() -> Unit) -> Unit)?) {
        postToMain = dispatcher
    }

    internal fun resetForTesting() {
        expiredHandled.set(false)
        pendingNavigation = false
        resumedActivity = null
        postToMain = null
    }
}
