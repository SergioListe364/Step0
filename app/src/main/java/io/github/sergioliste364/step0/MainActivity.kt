package io.github.sergioliste364.step0

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sergioliste364.step0.onboarding.OnboardingScreen
import io.github.sergioliste364.step0.onboarding.Permissions
import io.github.sergioliste364.step0.onboarding.Step
import io.github.sergioliste364.step0.onboarding.firstPending
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Step0Theme { App() } }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val welcomeSeen by remember { Settings.flag(context, WELCOME) }.collectAsState(initial = null)
    val restrictedConfirmed by remember { Settings.flag(context, RESTRICTED) }.collectAsState(initial = false)
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    val seen = welcomeSeen ?: return // aún cargando
    val state = remember(seen, restrictedConfirmed, resumes) { Permissions.state(context, seen, restrictedConfirmed) }
    var onboarding by rememberSaveable { mutableStateOf(firstPending(state) != Step.DONE) }

    if (onboarding) {
        OnboardingScreen(
            state = state,
            onWelcomeSeen = { scope.launch { Settings.setFlag(context, WELCOME) } },
            onRestrictedConfirmed = { scope.launch { Settings.setFlag(context, RESTRICTED) } },
            onClose = { onboarding = false },
        )
    } else {
        HomeScreen(
            state,
            onFix = { onboarding = true },
            onOpenApps = { context.startActivity(Intent(context, AppsActivity::class.java)) },
        )
    }
}

private const val WELCOME = "welcome_seen"
private const val RESTRICTED = "restricted_confirmed"
