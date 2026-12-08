package io.github.mangi.eta.ui.screens.home.brief

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.coui.PreferenceSection
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.preference.SwitchPreference

internal class BriefVisibilityPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("now_brief_visibility", Context.MODE_PRIVATE)

    fun hiddenCards(): Set<BriefCardId> =
        BriefCardId.entries.filterTo(mutableSetOf()) { preferences.getBoolean(it.key, false) }

    fun setVisible(card: BriefCardId, visible: Boolean) {
        preferences.edit { putBoolean(card.key, !visible) }
    }

    fun foodCardsVisible() = preferences.getBoolean("food_cards_visible", true)

    fun setFoodCardsVisible(visible: Boolean) {
        preferences.edit { putBoolean("food_cards_visible", visible) }
    }

    fun previewsExpanded(): Boolean = preferences.getBoolean(PREVIEWS_EXPANDED, false)

    fun setPreviewsExpanded(expanded: Boolean) {
        preferences.edit { putBoolean(PREVIEWS_EXPANDED, expanded) }
    }

    @Composable
    fun observeVisibility(): State<BriefVisibility> {
        fun read() = BriefVisibility(hiddenCards(), foodCardsVisible())
        val state = remember(this) { mutableStateOf(read()) }
        DisposableEffect(this) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.value = read() }
            preferences.registerOnSharedPreferenceChangeListener(listener)
            state.value = read()
            onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return state
    }

    private companion object {
        const val PREVIEWS_EXPANDED = "previews_expanded"
    }
}

internal data class BriefVisibility(val hiddenCards: Set<BriefCardId>, val foodCardsVisible: Boolean)

@Composable
internal fun BriefCustomizationRows(
    visibility: BriefVisibility,
    hasCarSession: Boolean,
    showFoodSwitch: Boolean,
    onVisibilityChange: (BriefCardId, Boolean) -> Unit,
    onFoodCardsVisibilityChange: (Boolean) -> Unit,
) {
    val (previews, cards) = BriefCardId.entries.partition { it.isPreview(hasCarSession) }
    val cardSwitch: @Composable (BriefCardId) -> Unit = { card ->
        SwitchPreference(
            title = card.title,
            checked = card !in visibility.hiddenCards,
            onCheckedChange = { onVisibilityChange(card, it) },
            startAction = { Icon(card.icon, null, tint = briefTintedLabel(card.tint())) },
        )
    }
    PreferenceSection(title = "Cartes") {
        CardListGroup {
            if (showFoodSwitch) item {
                SwitchPreference(
                    title = stringResource(R.string.food_brief_customization),
                    checked = visibility.foodCardsVisible,
                    onCheckedChange = onFoodCardsVisibilityChange,
                )
            }
            cards.forEach { card -> item(key = card.key) { cardSwitch(card) } }
        }
    }
    if (previews.isNotEmpty()) PreferenceSection(title = "Aperçus") {
        CardListGroup {
            previews.forEach { card -> item(key = card.key) { cardSwitch(card) } }
        }
    }
}
