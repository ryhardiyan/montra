package com.montra.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.montra.app.data.local.DefaultSeedData
import com.montra.app.domain.model.AppSettings
import com.montra.app.domain.model.CurrencyOption
import com.montra.app.domain.model.LanguageOption
import com.montra.app.domain.model.NumberFormatOption
import com.montra.app.domain.model.ThemeMode
import com.montra.app.domain.model.TransactionType
import com.montra.app.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private val Context.montraSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "montra_settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val currency = stringPreferencesKey("currency")
        val numberFormat = stringPreferencesKey("number_format")
        val language = stringPreferencesKey("language")
        val startOfWeek = stringPreferencesKey("start_of_week")
        val defaultWallet = stringPreferencesKey("default_wallet")
        val defaultType = stringPreferencesKey("default_transaction_type")
        val lastUsedWallet = stringPreferencesKey("last_used_wallet")
        val reminders = booleanPreferencesKey("reminders_enabled")
        val privacy = booleanPreferencesKey("privacy_mode")
        val blockScreenshots = booleanPreferencesKey("block_screenshots")
        val lockEnabled = booleanPreferencesKey("lock_enabled")
        val pinBlob = stringPreferencesKey("pin_blob")
        val biometric = booleanPreferencesKey("biometric_enabled")
    }

    override val settings: Flow<AppSettings> = context.montraSettingsDataStore.data.map { p ->
        AppSettings(
            themeMode = enumOr(p[Keys.theme], ThemeMode.DARK),
            currency = enumOr(p[Keys.currency], CurrencyOption.IDR),
            numberFormat = enumOr(p[Keys.numberFormat], NumberFormatOption.INDONESIAN),
            language = enumOr(p[Keys.language], LanguageOption.INDONESIAN),
            startOfWeek = enumOr(p[Keys.startOfWeek], DayOfWeek.MONDAY),
            defaultWalletId = p[Keys.defaultWallet],
            defaultTransactionType = enumOr(p[Keys.defaultType], TransactionType.EXPENSE),
            lastUsedWalletId = p[Keys.lastUsedWallet],
            remindersEnabled = p[Keys.reminders] ?: false,
            privacyMode = p[Keys.privacy] ?: false,
            blockScreenshots = p[Keys.blockScreenshots] ?: false,
            lockEnabled = p[Keys.lockEnabled] ?: false,
            pinBlob = p[Keys.pinBlob],
            biometricEnabled = p[Keys.biometric] ?: false
        )
    }

    override suspend fun snapshot(): AppSettings = settings.first()

    override suspend fun setTheme(mode: ThemeMode) = put(Keys.theme, mode.name)
    override suspend fun setCurrency(currency: CurrencyOption) = put(Keys.currency, currency.name)
    override suspend fun setNumberFormat(format: NumberFormatOption) = put(Keys.numberFormat, format.name)

    override suspend fun setLanguage(language: LanguageOption) {
        put(Keys.language, language.name)
        context.getSharedPreferences(DefaultSeedData.LANG_PREFS, Context.MODE_PRIVATE)
            .edit().putString(DefaultSeedData.KEY_LANGUAGE, language.tag).apply()
    }

    override suspend fun setStartOfWeek(day: DayOfWeek) = put(Keys.startOfWeek, day.name)
    override suspend fun setDefaultWallet(walletId: String?) = put(Keys.defaultWallet, walletId)
    override suspend fun setDefaultTransactionType(type: TransactionType) = put(Keys.defaultType, type.name)
    override suspend fun setLastUsedWallet(walletId: String?) = put(Keys.lastUsedWallet, walletId)
    override suspend fun setRemindersEnabled(enabled: Boolean) = put(Keys.reminders, enabled)
    override suspend fun setPrivacyMode(enabled: Boolean) = put(Keys.privacy, enabled)
    override suspend fun setBlockScreenshots(enabled: Boolean) = put(Keys.blockScreenshots, enabled)
    override suspend fun setLockEnabled(enabled: Boolean) = put(Keys.lockEnabled, enabled)
    override suspend fun setPinBlob(blob: String?) {
        context.montraSettingsDataStore.edit { p ->
            if (blob == null) p.remove(Keys.pinBlob) else p[Keys.pinBlob] = blob
        }
    }
    override suspend fun setBiometricEnabled(enabled: Boolean) = put(Keys.biometric, enabled)

    private suspend fun put(key: Preferences.Key<String>, value: String?) {
        context.montraSettingsDataStore.edit { p ->
            if (value == null) p.remove(key) else p[key] = value
        }
    }

    private suspend fun put(key: Preferences.Key<Boolean>, value: Boolean) {
        context.montraSettingsDataStore.edit { p -> p[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumOr(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
