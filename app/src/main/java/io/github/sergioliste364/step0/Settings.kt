package io.github.sergioliste364.step0

import android.content.ComponentName
import android.content.Context
import android.provider.Settings.Secure
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

/** Configuración local (solo en el dispositivo). */
object Settings {
    private fun key(app: BlockedApp) = booleanPreferencesKey("vertical_${app.key}")

    /** Claves de las apps con el bloqueo de contenido vertical activo (por defecto, todas). */
    fun verticalBlocked(context: Context): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            BlockedApp.entries.filter { prefs[key(it)] ?: true }.map { it.key }.toSet()
        }

    suspend fun setVerticalBlocked(context: Context, app: BlockedApp, on: Boolean) {
        context.dataStore.edit { it[key(app)] = on }
    }

    fun isServiceEnabled(context: Context): Boolean {
        val me = ComponentName(context, VerticalContentBlockerService::class.java)
        val list = Secure.getString(context.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}
