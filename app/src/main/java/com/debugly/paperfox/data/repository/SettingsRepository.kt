package com.debugly.paperfox.data.repository

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.debugly.paperfox.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val filteringEnabled: Boolean = true,
    val onboardingComplete: Boolean = false,
    /** ISO country used as the Explore default filter; empty means all countries. */
    val defaultCountry: String = "BD",
    /** WebView text zoom in percent. */
    val textZoom: Int = 100,
    /** DNS preset the user said they configured; purely an acknowledgement, never verified. */
    val dnsAcknowledgedPreset: String = "",
    /** Explore shows newspapers as a grid of tiles instead of a list. */
    val exploreGrid: Boolean = false,
    /** Latest tab language filter (BCP-47), empty for all papers. */
    val latestLanguage: String = "",
    /** Latest tab single-paper filter (catalog id), empty for every paper. */
    val latestSourceId: String = "",
    /** Manual Data saver: no page or headline images, gentler feed fetching. No network detection (INTERNET only). */
    val dataSaver: Boolean = false,
)

/** Small typed settings in Preferences DataStore (PRD §10: AppPreferences). */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val preferences: Flow<AppPreferences> = dataStore.data
        .catch { e ->
            if (e is IOException) {
                Log.w(TAG, "Preferences unreadable; using defaults", e)
                emit(emptyPreferences())
            } else {
                throw e
            }
        }
        .map { p ->
            AppPreferences(
                themeMode = p[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.System,
                dynamicColor = p[DYNAMIC_COLOR] ?: true,
                filteringEnabled = p[FILTERING] ?: true,
                onboardingComplete = p[ONBOARDING_DONE] ?: false,
                defaultCountry = p[DEFAULT_COUNTRY] ?: "BD",
                textZoom = p[TEXT_ZOOM] ?: 100,
                dnsAcknowledgedPreset = p[DNS_ACK] ?: "",
                exploreGrid = p[EXPLORE_GRID] ?: false,
                latestLanguage = p[LATEST_LANGUAGE] ?: "",
                latestSourceId = p[LATEST_SOURCE] ?: "",
                dataSaver = p[DATA_SAVER] ?: false,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[THEME] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    suspend fun setFilteringEnabled(enabled: Boolean) = dataStore.edit { it[FILTERING] = enabled }
    suspend fun setOnboardingComplete() = dataStore.edit { it[ONBOARDING_DONE] = true }
    suspend fun setDefaultCountry(country: String) = dataStore.edit { it[DEFAULT_COUNTRY] = country }
    suspend fun setTextZoom(percent: Int) = dataStore.edit { it[TEXT_ZOOM] = percent.coerceIn(50, 300) }
    suspend fun setDnsAcknowledged(preset: String) = dataStore.edit { it[DNS_ACK] = preset }
    suspend fun setExploreGrid(grid: Boolean) = dataStore.edit { it[EXPLORE_GRID] = grid }
    suspend fun setDataSaver(enabled: Boolean) = dataStore.edit { it[DATA_SAVER] = enabled }

    /** Setting a language clears the paper filter, which may belong to another language. */
    suspend fun setLatestLanguage(language: String) = dataStore.edit {
        it[LATEST_LANGUAGE] = language
        it[LATEST_SOURCE] = ""
    }

    suspend fun setLatestSource(sourceId: String?) = dataStore.edit { it[LATEST_SOURCE] = sourceId.orEmpty() }

    /** Resets everything except the onboarding flag, so the user isn't sent back to the intro. */
    suspend fun reset() = dataStore.edit { prefs ->
        val onboarded = prefs[ONBOARDING_DONE] ?: false
        prefs.clear()
        prefs[ONBOARDING_DONE] = onboarded
    }

    private companion object {
        const val TAG = "SettingsRepository"
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FILTERING = booleanPreferencesKey("filtering_enabled")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_complete")
        val DEFAULT_COUNTRY = stringPreferencesKey("default_country")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val DNS_ACK = stringPreferencesKey("dns_acknowledged_preset")
        val EXPLORE_GRID = booleanPreferencesKey("explore_grid")
        val LATEST_LANGUAGE = stringPreferencesKey("latest_language")
        val LATEST_SOURCE = stringPreferencesKey("latest_source")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
    }
}
