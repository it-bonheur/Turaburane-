package com.example.data

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String
) {
    ENGLISH("en", "English", "English"),
    KINYARWANDA("rw", "Ikinyarwanda", "Kinyarwanda"),
    FRENCH("fr", "Français", "French"),
    KISWAHILI("sw", "Kiswahili", "Kiswahili");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class CommentControl(val label: String) {
    EVERYONE("Everyone"),
    FOLLOWING("People you follow"),
    OFF("Off")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val privateAccount: Boolean = false,
    val blockScreenshots: Boolean = false,
    val showActivityStatus: Boolean = true,
    val readReceipts: Boolean = true,
    val hideLikeCounts: Boolean = false,
    val autoPlayVideos: Boolean = true,
    val dataSaver: Boolean = false,
    val highQualityUploads: Boolean = true,
    val saveOriginalMedia: Boolean = false,
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFollowers: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyStories: Boolean = true,
    val commentControl: CommentControl = CommentControl.EVERYONE,
    val closeFriendIds: Set<String> = emptySet(),
    val blockedUserIds: Set<String> = emptySet(),
    val mutedConversationIds: Set<String> = emptySet(),
    val pinnedConversationIds: Set<String> = emptySet(),
    val hiddenConversationIds: Set<String> = emptySet(),
    val notInterestedPostIds: Set<String> = emptySet()
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val themeStr = prefs.getString("themeMode", ThemeMode.SYSTEM.name)
        val langStr = prefs.getString("language", AppLanguage.ENGLISH.code)
        val commentStr = prefs.getString("commentControl", CommentControl.EVERYONE.name)
        return AppSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeStr } ?: ThemeMode.SYSTEM,
            language = AppLanguage.fromCode(langStr),
            privateAccount = prefs.getBoolean("privateAccount", false),
            blockScreenshots = prefs.getBoolean("blockScreenshots", false),
            showActivityStatus = prefs.getBoolean("showActivityStatus", true),
            readReceipts = prefs.getBoolean("readReceipts", true),
            hideLikeCounts = prefs.getBoolean("hideLikeCounts", false),
            autoPlayVideos = prefs.getBoolean("autoPlayVideos", true),
            dataSaver = prefs.getBoolean("dataSaver", false),
            highQualityUploads = true,
            saveOriginalMedia = prefs.getBoolean("saveOriginalMedia", false),
            notifyLikes = prefs.getBoolean("notifyLikes", true),
            notifyComments = prefs.getBoolean("notifyComments", true),
            notifyFollowers = prefs.getBoolean("notifyFollowers", true),
            notifyMessages = prefs.getBoolean("notifyMessages", true),
            notifyStories = prefs.getBoolean("notifyStories", true),
            commentControl = CommentControl.entries.firstOrNull { it.name == commentStr } ?: CommentControl.EVERYONE,
            closeFriendIds = prefs.getStringSet("closeFriendIds", emptySet())?.toSet().orEmpty(),
            blockedUserIds = prefs.getStringSet("blockedUserIds", emptySet())?.toSet().orEmpty(),
            mutedConversationIds = prefs.getStringSet("mutedConversationIds", emptySet())?.toSet().orEmpty(),
            pinnedConversationIds = prefs.getStringSet("pinnedConversationIds", emptySet())?.toSet().orEmpty(),
            hiddenConversationIds = prefs.getStringSet("hiddenConversationIds", emptySet())?.toSet().orEmpty(),
            notInterestedPostIds = prefs.getStringSet("notInterestedPostIds", emptySet())?.toSet().orEmpty()
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value).copy(highQualityUploads = true)
        _settings.value = next
        prefs.edit()
            .putString("themeMode", next.themeMode.name)
            .putString("language", next.language.code)
            .putBoolean("privateAccount", next.privateAccount)
            .putBoolean("blockScreenshots", next.blockScreenshots)
            .putBoolean("showActivityStatus", next.showActivityStatus)
            .putBoolean("readReceipts", next.readReceipts)
            .putBoolean("hideLikeCounts", next.hideLikeCounts)
            .putBoolean("autoPlayVideos", next.autoPlayVideos)
            .putBoolean("dataSaver", next.dataSaver)
            .putBoolean("highQualityUploads", true)
            .putBoolean("saveOriginalMedia", next.saveOriginalMedia)
            .putBoolean("notifyLikes", next.notifyLikes)
            .putBoolean("notifyComments", next.notifyComments)
            .putBoolean("notifyFollowers", next.notifyFollowers)
            .putBoolean("notifyMessages", next.notifyMessages)
            .putBoolean("notifyStories", next.notifyStories)
            .putString("commentControl", next.commentControl.name)
            .putStringSet("closeFriendIds", next.closeFriendIds)
            .putStringSet("blockedUserIds", next.blockedUserIds)
            .putStringSet("mutedConversationIds", next.mutedConversationIds)
            .putStringSet("pinnedConversationIds", next.pinnedConversationIds)
            .putStringSet("hiddenConversationIds", next.hiddenConversationIds)
            .putStringSet("notInterestedPostIds", next.notInterestedPostIds)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "turaburane_settings"

        fun readSavedLanguage(context: Context): AppLanguage {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AppLanguage.fromCode(prefs.getString("language", AppLanguage.ENGLISH.code))
        }

        fun createLocalizedContext(base: Context, language: AppLanguage): Context {
            val locale = Locale.forLanguageTag(language.code)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            val configContext = base.createConfigurationContext(config)
            return LocalizedContextWrapper(base, configContext.resources)
        }
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): android.content.res.AssetManager = localizedResources.assets
}
