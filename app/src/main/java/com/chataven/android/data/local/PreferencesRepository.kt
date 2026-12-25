package com.chataven.android.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chataven.android.domain.AppThemeMode
import com.chataven.android.domain.EffortLevel
import com.chataven.android.domain.PermissionMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "chataven_prefs")

data class UserPrefs(
    val onboardingCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val selectedModelId: String = "",
    val selectedModelLabel: String = "Account Model",
    val effortLevel: EffortLevel = EffortLevel.HIGH,
    val permissionMode: PermissionMode = PermissionMode.ASK,
    val activeRepoFullName: String? = null,
    val cachedModelsJson: String = "[]"
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        UserPrefs(
            onboardingCompleted = p[KEY_ONBOARDING] ?: false,
            themeMode = runCatching { AppThemeMode.valueOf(p[KEY_THEME] ?: "DARK") }.getOrDefault(AppThemeMode.DARK),
            selectedModelId = p[KEY_MODEL_ID] ?: "",
            selectedModelLabel = p[KEY_MODEL_LABEL] ?: "Account Model",
            effortLevel = runCatching { EffortLevel.valueOf(p[KEY_EFFORT] ?: "HIGH") }.getOrDefault(EffortLevel.HIGH),
            permissionMode = runCatching { PermissionMode.valueOf(p[KEY_PERM] ?: "ASK") }.getOrDefault(PermissionMode.ASK),
            activeRepoFullName = p[KEY_ACTIVE_REPO]?.takeIf { it.isNotBlank() },
            cachedModelsJson = p[KEY_CACHED_MODELS] ?: "[]"
        )
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING] = done }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setSelectedModel(id: String, label: String) {
        context.dataStore.edit {
            it[KEY_MODEL_ID] = id
            it[KEY_MODEL_LABEL] = label
        }
    }

    suspend fun setEffort(level: EffortLevel) {
        context.dataStore.edit { it[KEY_EFFORT] = level.name }
    }

    suspend fun setPermissionMode(mode: PermissionMode) {
        context.dataStore.edit { it[KEY_PERM] = mode.name }
    }

    suspend fun setActiveRepo(fullName: String?) {
        context.dataStore.edit { it[KEY_ACTIVE_REPO] = fullName ?: "" }
    }

    suspend fun setCachedModelsJson(json: String) {
        context.dataStore.edit { it[KEY_CACHED_MODELS] = json }
    }

    companion object {
        private val KEY_ONBOARDING = booleanPreferencesKey("onboarding_done")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_MODEL_ID = stringPreferencesKey("model_id")
        private val KEY_MODEL_LABEL = stringPreferencesKey("model_label")
        private val KEY_EFFORT = stringPreferencesKey("effort_level")
        private val KEY_PERM = stringPreferencesKey("permission_mode")
        private val KEY_ACTIVE_REPO = stringPreferencesKey("active_repo")
        private val KEY_CACHED_MODELS = stringPreferencesKey("cached_models_json")
    }
}
