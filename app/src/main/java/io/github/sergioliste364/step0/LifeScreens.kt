package io.github.sergioliste364.step0

import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.FlowRow
import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.life.MINUTES_PER_STOP
import io.github.sergioliste364.step0.life.WeekReport
import io.github.sergioliste364.step0.life.formatDuration
import io.github.sergioliste364.step0.life.screenTimeCost
import io.github.sergioliste364.step0.life.yearsNumber
import io.github.sergioliste364.step0.life.yearsQuantity
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.format.TextStyle

/**
 * Calculadora: con tu media de pantalla al día, cuántas horas, días y años se van.
 * No necesita permisos: el usuario mira su media en Bienestar digital y la pone aquí.
 */
@Composable
fun ScreenTimeCalculator(
    initialMinutes: Int?,
    action: String,
    onBack: () -> Unit,
    onDone: (minutes: Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var minutes by rememberSaveable { mutableIntStateOf(initialMinutes ?: 240) }
    val cost = screenTimeCost(minutes)

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            IconButton(Glyph.BACK, stringResource(R.string.life_back), onBack, Modifier.enter(0))
            Column(Modifier.padding(horizontal = 4.dp).enter(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.life_calc_title), Modifier.asHeading(), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                Text(
                    stringResource(R.string.life_calc_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
            }

            Panel(Modifier.enter(2)) {
                Text(stringResource(R.string.life_per_day), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                // Con letra grande, los minutos bajan a otra línea.
                FlowRow(Modifier.semantics(mergeDescendants = true) {}) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingNumber(minutes / 60, MaterialTheme.typography.displayMedium, colors.onSurface)
                        Text(" h ", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingNumber(minutes % 60, MaterialTheme.typography.displayMedium, colors.onSurface)
                        Text(" min", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                val perDay = stringResource(R.string.life_per_day)
                Slider(
                    modifier = Modifier.semantics {
                        contentDescription = perDay
                        stateDescription = formatDuration(minutes)
                    },
                    value = minutes.toFloat(),
                    onValueChange = {
                        val v = (Math.round(it / 15f) * 15).coerceIn(15, 12 * 60)
                        if (v != minutes) {
                            minutes = v
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    },
                    valueRange = 15f..(12 * 60f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.surfaceContainerHighest,
                        activeTickColor = colors.primary,
                        inactiveTickColor = colors.surfaceContainerHighest,
                    ),
                )
                Row(
                    Modifier.actionTarget(20.sp).pressable(CircleShape) { openWellbeing(context) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(R.string.life_open_wellbeing), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    GlyphIcon(Glyph.ARROW, colors.primary, size = 16.dp)
                }
            }

            val ink = Ink
            Column(
                Modifier
                    .fillMaxWidth()
                    .enter(3)
                    .clip(CardShape)
                    .background(ink.surface)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(R.string.life_per_year), style = MaterialTheme.typography.labelMedium, color = ink.muted)
                FlowRow(Modifier.semantics(mergeDescendants = true) {}) {
                    RollingNumber(cost.hoursPerYear, MaterialTheme.typography.displayMedium, ink.content, Modifier.align(Alignment.Bottom))
                    Text(" " + pluralStringResource(R.plurals.life_hours_unit, cost.hoursPerYear), Modifier.align(Alignment.Bottom).padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge, color = ink.muted)
                }
                Text(
                    pluralStringResource(R.plurals.life_full_days, cost.daysPerYear, cost.daysPerYear),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ink.content,
                )
            }

            Row(Modifier.enter(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Fact(stringResource(R.string.life_percent, cost.awakePercent), stringResource(R.string.life_awake_label), Modifier.weight(1f))
                Fact(
                    pluralStringResource(
                        R.plurals.life_years,
                        yearsQuantity(cost.yearsIn50),
                        yearsNumber(cost.yearsIn50, LocalConfiguration.current.locales[0]),
                    ),
                    stringResource(R.string.life_in50_label),
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        PrimaryButton(
            action,
            { onDone(minutes) },
            Modifier.fillMaxWidth().padding(16.dp),
            glyph = Glyph.ARROW,
        )
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier.semantics(mergeDescendants = true) {}, padding = 16.dp) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** Abre Bienestar digital (Google o Samsung); si no está, los Ajustes. */
private fun openWellbeing(context: Context) {
    val pm = context.packageManager
    val intent = listOf("com.google.android.apps.wellbeing", "com.samsung.android.forest")
        .firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }
        ?: Intent(AndroidSettings.ACTION_SETTINGS)
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Informe de la semana: tiempo que no se fue en deslizar vídeos, por día. */
@Composable
fun WeekReportPanel(report: WeekReport, dailyScreenMinutes: Int?, onCalculator: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier) {
        Text(stringResource(R.string.life_saved_title), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
            if (report.savedMinutes >= 60) {
                RollingNumber(report.savedMinutes / 60, MaterialTheme.typography.displaySmall, colors.onSurface)
                Text(" h ", Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
            }
            RollingNumber(report.savedMinutes % 60, MaterialTheme.typography.displaySmall, colors.onSurface)
            Text(" min", Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
        }
        Text(
            if (report.stops == 0) {
                stringResource(R.string.life_nothing_yet)
            } else {
                pluralStringResource(R.plurals.life_average, report.stops, formatDuration(report.avgMinutesPerDay), report.stops)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        WeekBars(report.stopsPerDay)
        Spacer(Modifier.height(16.dp))
        Divider(Modifier.padding(horizontal = 0.dp))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.life_last_week, formatDuration(report.lastWeekSavedMinutes)),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            TextAction(stringResource(if (dailyScreenMinutes == null) R.string.life_calc_year else R.string.life_my_year), onCalculator)
        }
        Text(
            stringResource(R.string.life_estimate, MINUTES_PER_STOP),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun WeekBars(stopsPerDay: List<Int?>) {
    val colors = MaterialTheme.colorScheme
    val max = (stopsPerDay.maxOf { it ?: 0 }).coerceAtLeast(1)
    val todayIndex = stopsPerDay.indexOfLast { it != null }
    val locale = LocalConfiguration.current.locales[0]
    val weekdays = DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) }
    val still = animationsOff()
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stopsPerDay.forEachIndexed { i, v ->
            key(i) {
                val target = (v ?: 0) / max.toFloat()
                val grow = remember { Animatable(0f) }
                LaunchedEffect(target) {
                    if (!still) delay(200L + i * 50L)
                    grow.animateTo(target, tween(700, easing = FastOutSlowInEasing))
                }
                val bar = when {
                    v == null -> colors.surfaceContainerHigh
                    i == todayIndex -> colors.primary
                    else -> colors.primary.copy(alpha = 0.45f)
                }
                val track = colors.surfaceContainerHigh
                // Los días que aún no han llegado no se leen.
                val description = v?.let {
                    pluralStringResource(R.plurals.life_bar_description, it, DayOfWeek.entries[i].getDisplayName(TextStyle.FULL, locale), it)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { if (description != null) contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.weight(1f).width(20.dp)) {
                        val r = CornerRadius(size.width / 2)
                        drawRoundRect(track, cornerRadius = r)
                        val h = (size.height * grow.value).coerceAtLeast(if (v != null && v > 0) size.width else 0f)
                        if (h > 0f) drawRoundRect(bar, Offset(0f, size.height - h), Size(size.width, h), r)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        weekdays[i],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (i == todayIndex) colors.onSurface else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
