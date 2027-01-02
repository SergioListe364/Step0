package io.github.sergioliste364.step0.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.CardShape
import io.github.sergioliste364.step0.Glyph
import io.github.sergioliste364.step0.GlyphIcon
import io.github.sergioliste364.step0.PrimaryButton
import io.github.sergioliste364.step0.QuietButton
import io.github.sergioliste364.step0.R
import io.github.sergioliste364.step0.SecondaryButton
import io.github.sergioliste364.step0.asHeading
import io.github.sergioliste364.step0.pressable
import kotlin.math.absoluteValue
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Contenido de una página del asistente. */
private class Page(
    val glyph: Glyph,
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val action: Int,
    val onAction: () -> Unit,
    val steps: List<Int> = emptyList(),
    @StringRes val note: Int? = null,
    @StringRes val secondary: Int? = null,
    val onSecondary: () -> Unit = {},
    @StringRes val tertiary: Int? = null,
    val onTertiary: () -> Unit = {},
    val canSkip: Boolean = false,
)

/**
 * Asistente de primer inicio con páginas deslizables. Se puede volver atrás para releer un paso,
 * pero no saltar uno pendiente: al volver de Ajustes, el estado se recalcula y avanza solo.
 */
@Composable
fun OnboardingScreen(
    state: PermState,
    onWelcomeSeen: () -> Unit,
    onRestrictedConfirmed: () -> Unit,
    onVendorConfirmed: () -> Unit,
    onNotificationsAsked: () -> Unit,
    onCleanupAsked: () -> Unit,
    onClose: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenCalculator: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val steps = visibleSteps(state)
    val pending = firstPending(state)
    val pendingIndex = steps.indexOf(pending).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = pendingIndex) { pendingIndex + 1 }

    // Al completar un paso, pasa solo al siguiente.
    LaunchedEffect(pendingIndex) {
        if (pager.currentPage != pendingIndex) pager.animateScrollToPage(pendingIndex)
    }

    // Pide el permiso de notificaciones (Android 13+). Pase lo que pase, no se vuelve a preguntar.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onNotificationsAsked()
    }

    fun page(step: Step): Page = when (step) {
        Step.WELCOME -> Page(
            glyph = Glyph.LEAF,
            title = R.string.onb_welcome_title,
            body = R.string.onb_welcome_body,
            note = R.string.onb_welcome_note,
            action = R.string.onb_start,
            onAction = onWelcomeSeen,
            secondary = R.string.onb_welcome_calculator,
            onSecondary = onOpenCalculator,
        )
        Step.RESTRICTED -> Page(
            glyph = Glyph.LOCK,
            title = R.string.onb_restricted_title,
            body = R.string.onb_restricted_body,
            steps = listOf(
                R.string.onb_restricted_step1,
                R.string.onb_restricted_step2,
                R.string.onb_restricted_step3,
                R.string.onb_restricted_step4,
            ),
            note = R.string.onb_restricted_note,
            action = R.string.onb_open_app_settings,
            onAction = { Permissions.openAppDetails(context) },
            secondary = R.string.onb_done_it,
            onSecondary = onRestrictedConfirmed,
            canSkip = true,
        )
        Step.ACCESSIBILITY -> Page(
            glyph = Glyph.EYE,
            title = R.string.onb_accessibility_title,
            body = R.string.onb_accessibility_body,
            steps = listOf(
                R.string.onb_accessibility_step1,
                R.string.onb_accessibility_step2,
                R.string.onb_accessibility_step3,
            ),
            // Este paso solo se ve con la accesibilidad apagada.
            note = if (Permissions.advancedProtectionOn(context)) R.string.onb_advanced_protection
            else R.string.onb_accessibility_note,
            action = R.string.onb_open_accessibility,
            onAction = { Permissions.openAccessibility(context) },
            canSkip = true,
        )
        Step.BATTERY -> Page(
            glyph = Glyph.BOLT,
            title = R.string.onb_battery_title,
            body = R.string.onb_battery_body,
            steps = listOf(R.string.onb_battery_step1, R.string.onb_battery_step2),
            note = Permissions.vendorNote(),
            action = R.string.onb_open_battery_list,
            onAction = { Permissions.openBatteryList(context) },
            secondary = if (Permissions.vendorNote() != null) R.string.onb_open_app_settings else null,
            onSecondary = { Permissions.openAppDetails(context) },
            canSkip = true,
        )
        Step.VENDOR -> when (state.vendor) {
            Vendor.SAMSUNG -> Page(
                glyph = Glyph.SHIELD,
                title = R.string.onb_samsung_title,
                body = R.string.onb_samsung_body,
                steps = listOf(
                    R.string.onb_samsung_step1,
                    R.string.onb_samsung_step2,
                ),
                note = R.string.onb_stop_note,
                action = R.string.onb_open_battery,
                onAction = { Permissions.openSamsungBattery(context) },
                tertiary = R.string.onb_done_it,
                onTertiary = onVendorConfirmed,
                canSkip = true,
            )
            Vendor.OPPO -> Page(
                glyph = Glyph.SHIELD,
                title = R.string.onb_oppo_title,
                body = R.string.onb_oppo_body,
                steps = listOf(
                    R.string.onb_autostart_step,
                    R.string.onb_oppo_step2,
                    R.string.onb_oppo_step3,
                ),
                note = R.string.onb_stop_note,
                action = R.string.onb_open_autostart,
                onAction = { Permissions.openOppoAutostart(context) },
                secondary = R.string.onb_open_app_settings,
                onSecondary = { Permissions.openAppDetails(context) },
                tertiary = R.string.onb_done_it,
                onTertiary = onVendorConfirmed,
                canSkip = true,
            )
            // Xiaomi (y por si acaso, cualquier otra marca que se añada sin texto propio).
            else -> Page(
                glyph = Glyph.SHIELD,
                title = R.string.onb_xiaomi_title,
                body = R.string.onb_xiaomi_body,
                steps = listOf(
                    R.string.onb_autostart_step,
                    R.string.onb_xiaomi_step2,
                    R.string.onb_xiaomi_step3,
                ),
                note = R.string.onb_stop_note,
                action = R.string.onb_open_autostart,
                onAction = { Permissions.openXiaomiAutostart(context) },
                secondary = R.string.onb_open_battery_saver,
                onSecondary = { Permissions.openXiaomiBattery(context) },
                tertiary = R.string.onb_done_it,
                onTertiary = onVendorConfirmed,
                canSkip = true,
            )
        }
        Step.NOTIFICATIONS -> Page(
            glyph = Glyph.BELL,
            title = R.string.onb_report_title,
            body = R.string.onb_report_body,
            steps = listOf(
                R.string.onb_report_step1,
                R.string.onb_report_step2,
                R.string.onb_report_step3,
            ),
            note = R.string.onb_report_note,
            action = R.string.onb_report_action,
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Permissions.openNotificationSettings(context)
                    onNotificationsAsked()
                }
            },
            secondary = R.string.onb_not_now,
            onSecondary = onNotificationsAsked,
        )
        Step.CLEANUP -> Page(
            glyph = Glyph.PHONE,
            title = R.string.onb_cleanup_title,
            body = R.string.onb_cleanup_body,
            steps = listOf(
                R.string.onb_cleanup_step1,
                R.string.onb_cleanup_step2,
                R.string.onb_cleanup_step3,
            ),
            note = R.string.onb_cleanup_note,
            action = R.string.onb_cleanup_action,
            onAction = { Permissions.openInstagram(context) },
            secondary = R.string.onb_done_it,
            onSecondary = onCleanupAsked,
            tertiary = R.string.onb_not_now,
            onTertiary = onCleanupAsked,
        )
        Step.DONE -> Page(
            glyph = Glyph.CHECK,
            title = R.string.onb_ready_title,
            body = R.string.onb_ready_body,
            action = R.string.onb_ready_action,
            onAction = onClose,
            secondary = R.string.onb_ready_secondary,
            onSecondary = onOpenApps,
        )
    }

    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Barra superior: progreso y "Más tarde".
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Dots(steps.size, pager, Modifier.weight(1f))
            val skippable = page(steps[pager.currentPage.coerceAtMost(steps.lastIndex)]).canSkip
            AnimatedContent(skippable, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "saltar") { show ->
                if (show) {
                    Text(
                        stringResource(R.string.onb_later),
                        Modifier.pressable(CircleShape, onClick = onClose).padding(horizontal = 12.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        HorizontalPager(pager, Modifier.weight(1f), key = { steps[it] }) { index ->
            val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
            PageBody(page(steps[index]), done = index < pendingIndex, offset = offset)
        }

        // Botones: cambian con la página asentada.
        val settled = pager.settledPage.coerceAtMost(steps.lastIndex)
        AnimatedContent(
            settled to (settled < pendingIndex),
            transitionSpec = {
                (fadeIn(tween(250, delayMillis = 60)) + slideInVertically { it / 4 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically { it / 4 })
            },
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            label = "acciones",
        ) { (index, done) ->
            val p = page(steps[index])
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (done) {
                    PrimaryButton(
                        stringResource(R.string.onb_continue),
                        onClick = { scope.launch { pager.animateScrollToPage(pendingIndex) } },
                        modifier = Modifier.fillMaxWidth(),
                        glyph = Glyph.ARROW,
                    )
                } else {
                    PrimaryButton(stringResource(p.action), p.onAction, Modifier.fillMaxWidth(), glyph = Glyph.ARROW)
                    if (p.secondary != null) SecondaryButton(stringResource(p.secondary), p.onSecondary, Modifier.fillMaxWidth())
                    if (p.tertiary != null) QuietButton(stringResource(p.tertiary), p.onTertiary, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Puntos de progreso: el actual se estira en una pastilla. */
@Composable
private fun Dots(count: Int, pager: PagerState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val active = i == pager.currentPage
            val reachable = i < pager.pageCount
            val w by animateDpAsState(if (active) 24.dp else 8.dp, label = "ancho")
            val c by animateColorAsState(
                when {
                    active -> colors.primary
                    reachable -> colors.primary.copy(alpha = 0.4f)
                    else -> colors.surfaceContainerHighest
                },
                label = "color",
            )
            Box(Modifier.width(w).height(8.dp).clip(CircleShape).background(c))
        }
    }
}

@Composable
private fun PageBody(page: Page, done: Boolean, offset: Float) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        // Paralaje: la ilustración se mueve más despacio que el texto.
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .graphicsLayer {
                    translationX = offset * size.width * 0.45f
                    alpha = 1f - offset.absoluteValue.coerceIn(0f, 1f) * 0.8f
                },
            contentAlignment = Alignment.Center,
        ) {
            Orb(page.glyph, done || page.glyph == Glyph.CHECK)
        }
        Column(
            Modifier.graphicsLayer { alpha = 1f - offset.absoluteValue.coerceIn(0f, 1f) },
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (done) DoneChip()
            Text(stringResource(page.title), Modifier.asHeading(), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
            Text(stringResource(page.body), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            if (page.steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    page.steps.forEachIndexed { i, s -> NumberedStep(i + 1, stringResource(s)) }
                }
            }
            page.note?.let { Note(stringResource(it)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DoneChip() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(colors.primaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphIcon(Glyph.CHECK, colors.onPrimaryContainer, size = 14.dp)
        Text(stringResource(R.string.onb_done_chip), style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
    }
}

@Composable
private fun NumberedStep(n: Int, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) { Text("$n", style = MaterialTheme.typography.labelMedium, color = colors.onSurface) }
        Text(text, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
    }
}

@Composable
private fun Note(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.surfaceContainer).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlyphIcon(Glyph.SHIELD, colors.primary, size = 20.dp)
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/**
 * Ilustración: el icono flota dentro de un orbe con anillos que giran despacio.
 * En los pasos hechos, la marca de verificación se dibuja sola.
 */
@Composable
private fun Orb(glyph: Glyph, celebrate: Boolean) {
    val colors = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "orbe")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "giro")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "respiro")
    val float by t.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "flota")

    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        delay(100)
        pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 200f))
    }
    val draw = remember { Animatable(0f) }
    LaunchedEffect(celebrate) {
        if (celebrate) {
            delay(250)
            draw.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }

    Box(Modifier.size(240.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = size.minDimension / 2
            // Halo que respira.
            drawCircle(colors.primary.copy(alpha = 0.06f + 0.05f * breath), r * (0.86f + 0.08f * breath), c)
            drawCircle(colors.primary.copy(alpha = 0.10f), r * 0.62f, c)
            // Anillo discontinuo que gira.
            rotate(spin, c) {
                drawCircle(
                    colors.primary.copy(alpha = 0.35f),
                    r * 0.78f,
                    c,
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 14.dp.toPx()))),
                )
                // Satélite.
                drawCircle(colors.primary, 5.dp.toPx(), Offset(c.x + r * 0.78f, c.y))
            }
            rotate(-spin * 0.6f, c) {
                drawCircle(colors.primary.copy(alpha = 0.6f), 3.dp.toPx(), Offset(c.x, c.y - r * 0.95f))
            }
            if (celebrate && draw.value > 0f) {
                // Onda de celebración.
                drawCircle(colors.primary.copy(alpha = 0.3f * (1f - draw.value)), r * (0.5f + 0.5f * draw.value), c, style = Stroke(3.dp.toPx()))
            }
        }
        Box(
            Modifier
                .size(112.dp)
                .graphicsLayer { translationY = sin(float) * 6.dp.toPx() }
                .clip(CircleShape)
                .background(if (celebrate) colors.primary else colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (celebrate) colors.onPrimary else colors.onPrimaryContainer
            if (celebrate) {
                Box(Modifier.graphicsLayer { alpha = draw.value; scaleX = 0.6f + 0.4f * draw.value; scaleY = 0.6f + 0.4f * draw.value }) {
                    GlyphIcon(Glyph.CHECK, tint, size = 48.dp)
                }
            } else {
                GlyphIcon(glyph, tint, size = 48.dp)
            }
        }
    }
}

