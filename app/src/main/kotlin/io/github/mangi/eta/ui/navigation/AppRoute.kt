package io.github.mangi.eta.ui.navigation

import io.github.mangi.eta.ui.screens.settings.BriefSettingsSection
import kotlinx.serialization.Serializable
import io.github.mangi.eta.agent.browser.BrowserSessionRegistry
import io.github.suqi8.coui.kmp.nav.core.NavKey

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data class Browser(val sessionKey: String = BrowserSessionRegistry.MANUAL_SESSION_KEY) : AppRoute

    @Serializable
    data object Terminal : AppRoute

    @Serializable
    /** [tab] is a [io.github.mangi.eta.ui.screens.food.CuisineTab] name; null opens Recettes. */
    data class FoodHome(val tab: String? = null) : AppRoute

    @Serializable
    data class Inventory(val filter: String? = null) : AppRoute

    @Serializable
    data class RecipeDetail(val recipeId: String, val briefCardId: String? = null, val servings: Int? = null) : AppRoute

    @Serializable
    data class RecipeGenerate(val recipeId: String? = null, val servings: Int? = null) : AppRoute

    @Serializable
    data object FoodPreferences : AppRoute

    @Serializable
    data class CookingSession(val sessionId: String) : AppRoute

    @Serializable
    data object Tools : AppRoute

    @Serializable
    data object WebToolsSettings : AppRoute

    @Serializable
    data object Skills : AppRoute

    @Serializable
    data object Subagents : AppRoute

    @Serializable
    data object ConversationTitleSettings : AppRoute

    @Serializable
    data object AssistantOverlaySettings : AppRoute

    @Serializable
    data object IntelligentNotifications : AppRoute

    @Serializable
    data class BriefSettings(val section: BriefSettingsSection) : AppRoute

    @Serializable
    data object AppImprovements : AppRoute

    @Serializable
    data object Characters : AppRoute

    @Serializable
    data class CharacterDetail(val characterId: String) : AppRoute

    @Serializable
    data class CharacterEditor(val characterId: String? = null) : AppRoute

    @Serializable
    data object CharacterPersona : AppRoute

    @Serializable
    data class CharacterMemory(val characterId: String) : AppRoute

    @Serializable
    data object Permissions : AppRoute

    @Serializable
    data object SystemEnhance : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object AppearanceSettings : AppRoute

    @Serializable
    data object SpeechSettings : AppRoute

    @Serializable
    data object SpeechRecognition : AppRoute

    @Serializable
    data object SpeechSynthesis : AppRoute

    @Serializable
    data object DataBackup : AppRoute

    @Serializable
    data object Memory : AppRoute

    @Serializable
    data object LinuxEnvironment : AppRoute

    @Serializable
    data object SharedFolders : AppRoute

    @Serializable
    data object Workspace : AppRoute

    @Serializable
    data class LinuxFiles(val distribution: String) : AppRoute

    @Serializable
    data object ModelProviders : AppRoute

    @Serializable
    data object CommunityCatalog : AppRoute

    @Serializable
    data class CommunityCatalogProvider(val catalogId: String) : AppRoute

    @Serializable
    data object McpServers : AppRoute

    @Serializable
    data class McpServerDetail(val serverId: String) : AppRoute

    @Serializable
    data class ModelProviderDetail(val providerId: String) : AppRoute

    @Serializable
    data class ModelProviderNew(val providerType: NewProviderType) : AppRoute
}

@Serializable
enum class NewProviderType { OpenAiCompatible, Anthropic, Gemini }
