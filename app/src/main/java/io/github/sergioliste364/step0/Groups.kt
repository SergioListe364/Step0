package io.github.sergioliste364.step0

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sergioliste364.step0.focus.AppsSheet
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.Group
import kotlinx.coroutines.launch

/** Grupos de apps con un tiempo al día para todas juntas. */
@Composable
fun GroupsSection(usage: DailyUsage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val groups by remember { Settings.groups(context) }.collectAsState(initial = emptyList())
    val gate = strictGate()
    var editing by remember { mutableStateOf<Group?>(null) }
    fun new() {
        editing = Group((groups.maxOfOrNull { it.id } ?: 0) + 1, "", 60, emptySet())
    }

    SectionTitle(stringResource(R.string.groups_title), modifier) { if (groups.isNotEmpty()) TextAction(stringResource(R.string.groups_new), ::new) }
    if (groups.isEmpty()) {
        EmptyState(Glyph.APPS, stringResource(R.string.groups_empty_title), stringResource(R.string.groups_empty_body), stringResource(R.string.groups_empty_action), ::new, modifier)
    } else {
        Panel(modifier, padding = 4.dp) {
            groups.forEachIndexed { i, group ->
                if (i > 0) Divider()
                GroupRow(group, (group.usedMs(usage, today()) / 60_000).toInt()) { editing = group }
            }
        }
    }

    editing?.let { group ->
        val old = groups.find { it.id == group.id }
        fun save(new: Group?) {
            editing = null
            gate(old != null && old.loosenedBy(new)) {
                scope.launch { Settings.editGroups(context) { all -> all.filter { it.id != group.id } + listOfNotNull(new) } }
            }
        }
        GroupSheet(group, isNew = old == null, onDismiss = { editing = null }, onDelete = { save(null) }, onSave = ::save)
    }
}

@Composable
private fun GroupRow(group: Group, usedMin: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val minutes = group.minutesOn(today())
    val fraction = usedMin / minutes.toFloat()
    Column(
        Modifier.fillMaxWidth().pressable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                group.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            group.apps.take(4).forEach { AppIcon(it, it, 24.dp, Modifier.padding(start = 4.dp)) }
        }
        ProgressBar(fraction, if (fraction >= 0.9f) colors.error else colors.primary, colors.surfaceContainerHighest)
        Text(
            pluralStringResource(R.plurals.groups_row_today, group.apps.size, usedMin, minutes, group.apps.size),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun GroupSheet(initial: Group, isNew: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Group) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initial.name) }
    var minutes by remember { mutableIntStateOf(initial.minutes) }
    var weekend by remember { mutableStateOf(initial.weekend) }
    var apps by remember { mutableStateOf(initial.apps) }
    var picking by remember { mutableStateOf(false) }
    val defaultName = stringResource(R.string.groups_default_name)

    BottomSheet(onDismiss) {
        Text(if (isNew) stringResource(R.string.groups_sheet_new) else stringResource(R.string.groups_sheet_edit), Modifier.asHeading(), style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
        SearchField(name, { name = it.take(30) }, placeholder = stringResource(R.string.groups_name_hint), glyph = Glyph.APPS)
        Row(
            Modifier.fillMaxWidth().pressable { picking = true }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.groups_apps), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    if (apps.isEmpty()) stringResource(R.string.groups_pick_one)
                    else pluralStringResource(R.plurals.groups_app_count, apps.size, apps.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            apps.take(4).forEach { AppIcon(it, it, 28.dp, Modifier.padding(start = 4.dp)) }
            Spacer(Modifier.width(12.dp))
            GlyphIcon(Glyph.ARROW, colors.outline, size = 16.dp)
        }
        MinutesPicker(minutes, caption = stringResource(R.string.groups_minutes_caption)) { minutes = it }
        WeekendPicker(minutes, weekend) { weekend = it }
        Column {
            PrimaryButton(
                stringResource(R.string.groups_save),
                { onSave(initial.copy(name = name.trim().ifEmpty { defaultName }, minutes = minutes, apps = apps, weekend = weekend)) },
                Modifier.fillMaxWidth(),
                enabled = apps.isNotEmpty(),
            )
            if (!isNew) {
                Spacer(Modifier.height(8.dp))
                QuietButton(stringResource(R.string.groups_delete), onDelete, Modifier.fillMaxWidth())
            }
        }
    }
    if (picking) AppsSheet(stringResource(R.string.groups_apps), apps, { picking = false }) { apps = it }
}
