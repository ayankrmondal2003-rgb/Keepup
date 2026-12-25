package com.ayan.keepup.debug

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.feature.onboarding.OnboardingContent
import com.ayan.keepup.feature.signin.SignInContent
import com.ayan.keepup.feature.signin.SignInUiState
import com.ayan.keepup.feature.splash.SplashScreen

/**
 * Debug builds only (Momentum M7): the splash, the four first-launch pages and the sign-in screen
 * in each state, for stills without clearing the app's data.
 *   adb shell am start -S -n com.ayan.keepup/.debug.FirstLaunchStillActivity --es show <state> [--ei page 0..3]
 * States: splash, pages (with page), signin, signinproblem, signinbusy, signinoff.
 */
class FirstLaunchStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val show = intent.getStringExtra("show") ?: "pages"
        val page = intent.getIntExtra("page", 0)
        setContent {
            StoicTheme(uiScale = stillUiScale()) {
                when (show) {
                    "splash" -> SplashScreen(onFinished = {})
                    "signin" -> SignInContent(SignInUiState(), {}, {}, {})
                    "signinproblem" -> SignInContent(SignInUiState(problem = SignInProblem.OFFLINE), {}, {}, {})
                    "signinbusy" -> SignInContent(SignInUiState(busy = true), {}, {}, {})
                    "signinoff" -> SignInContent(SignInUiState(available = false, problem = SignInProblem.NOT_AVAILABLE), {}, {}, {})
                    else -> OnboardingContent(onDone = {}, firstPage = page)
                }
            }
        }
    }
}
