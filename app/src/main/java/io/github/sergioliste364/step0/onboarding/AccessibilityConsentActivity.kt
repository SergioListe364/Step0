package io.github.sergioliste364.step0.onboarding

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.PrimaryButton
import io.github.sergioliste364.step0.QuietButton
import io.github.sergioliste364.step0.R
import io.github.sergioliste364.step0.Step0Theme
import io.github.sergioliste364.step0.asHeading
import io.github.sergioliste364.step0.pressable

/**
 * Aviso destacado y consentimiento de la accesibilidad. Solo "Aceptar" abre los ajustes;
 * "Ahora no" o atrás cierran sin apuntar nada, y la próxima vez vuelve a salir.
 */
class AccessibilityConsentActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Step0Theme {
                val colors = MaterialTheme.colorScheme
                Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().padding(24.dp)) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(stringResource(R.string.consent_title), Modifier.asHeading(), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                        if (Permissions.advancedProtectionOn(this@AccessibilityConsentActivity)) {
                            Text(stringResource(R.string.onb_advanced_protection), style = MaterialTheme.typography.bodyLarge, color = colors.error)
                        }
                        listOf(R.string.consent_api, R.string.consent_reads, R.string.consent_why, R.string.consent_data).forEach {
                            Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                        Text(
                            stringResource(R.string.consent_privacy),
                            Modifier.pressable(CircleShape) { openPrivacyPolicy(this@AccessibilityConsentActivity) }.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                            color = colors.primary,
                        )
                    }
                    PrimaryButton(
                        stringResource(R.string.consent_accept),
                        {
                            Permissions.acceptAccessibility(this@AccessibilityConsentActivity)
                            finish()
                        },
                        Modifier.fillMaxWidth(),
                    )
                    QuietButton(stringResource(R.string.onb_not_now), ::finish, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
