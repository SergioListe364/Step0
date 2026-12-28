package io.github.sergioliste364.step0.usage

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sergioliste364.step0.AppIcon
import io.github.sergioliste364.step0.AppInfo
import io.github.sergioliste364.step0.EmptyState
import io.github.sergioliste364.step0.Glyph
import io.github.sergioliste364.step0.IconButton
import io.github.sergioliste364.step0.Panel
import io.github.sergioliste364.step0.ProgressBar
import io.github.sergioliste364.step0.R
import io.github.sergioliste364.step0.asHeading
import io.github.sergioliste364.step0.focus.dayLetter
import io.github.sergioliste364.step0.focus.uiLocale
import io.github.sergioliste364.step0.life.formatDuration
import io.github.sergioliste364.step0.pressable
import java.time.LocalDate
import java.time.format.TextStyle

private fun timeText(context: Context, ms: Long) =
    if (ms in 1 until 60_000) context.getString(R.string.usage_less_than_minute) else formatDuration((ms / 60_000).toInt())

@Composable
fun UsageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var resumes by remember { mutableIntStateOf(0) }
    var allowed by remember { mutableStateOf(hasUsageAccess(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = hasUsageAccess(context)
        resumes++
        onPauseOrDispose { }
    }
    val usage by produceState<Map<LocalDate, Map<AppInfo, Long>>?>(null, allowed, resumes) {
        if (allowed) value = readUsage(context)
    }
    var daysAgo by rememberSaveable { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        IconButton(Glyph.BACK, stringResource(R.string.ui_back), onBack)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.usage_title), Modifier.padding(horizontal = 4.dp).asHeading(), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Spacer(Modifier.height(16.dp))

        val data = usage
        if (!allowed) {
            EmptyState(
                Glyph.EYE,
                stringResource(R.string.usage_access_title),
                stringResource(R.string.usage_access_body),
                stringResource(R.string.usage_open_settings),
                { openUsageAccess(context) },
            )
        } else if (data == null) {
            Text(stringResource(R.string.usage_loading), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            val today = LocalDate.now()
            val dates = (6 downTo 0).map { today.minusDays(it.toLong()) }
            val totals = dates.map { data[it]?.values?.sum() ?: 0L }
            val day = today.minusDays(daysAgo.toLong())
            val apps = data[day].orEmpty().toList().sortedByDescending { it.second }
            val top = apps.firstOrNull()?.second ?: 1L

            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Panel {
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Text(
                            if (daysAgo == 0) stringResource(R.string.usage_today)
                            else stringResource(R.string.usage_day_title, dayName(day).replaceFirstChar { it.uppercase() }, day.dayOfMonth),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Text(timeText(context, totals[6 - daysAgo]), style = MaterialTheme.typography.headlineLarge, color = colors.onSurface)
                        }
                        Spacer(Modifier.height(16.dp))
                        DayBars(dates, totals, day) { daysAgo = 6 - it }
                    }
                }
                if (apps.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.usage_empty),
                            Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                items(apps, key = { it.first.pkg }) { (app, ms) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app.pkg, app.label)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.onBackground, maxLines = 1)
                                Text(timeText(context, ms), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            ProgressBar(ms / top.toFloat(), colors.primary, colors.surfaceContainerHigh)
                        }
                    }
                }
                item { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 16.dp)) }
            }
        }
    }
}

private fun dayName(date: LocalDate) = date.dayOfWeek.getDisplayName(TextStyle.FULL, uiLocale())

/** Una barra por día; se toca para elegirlo. */
@Composable
private fun DayBars(dates: List<LocalDate>, totals: List<Long>, chosen: LocalDate, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val max = totals.max().coerceAtLeast(1L)
    Row(Modifier.fillMaxWidth().height(120.dp)) {
        dates.forEachIndexed { i, date ->
            val isChosen = date == chosen
            val bar = if (isChosen) colors.primary else colors.primary.copy(alpha = 0.45f)
            val track = colors.surfaceContainerHigh
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressable(role = Role.Tab) { onSelect(i) }
                    .semantics {
                        selected = isChosen
                        contentDescription = resources.getString(R.string.usage_day_description, dayName(date), timeText(context, totals[i]))
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.weight(1f).width(20.dp)) {
                    val r = CornerRadius(size.width / 2)
                    drawRoundRect(track, cornerRadius = r)
                    if (totals[i] > 0) {
                        val h = (size.height * totals[i] / max).coerceAtLeast(size.width)
                        drawRoundRect(bar, Offset(0f, size.height - h), Size(size.width, h), r)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    dayLetter(date.dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isChosen) colors.onSurface else colors.onSurfaceVariant,
                )
            }
        }
    }
}
