package io.github.mangi.eta.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.mangi.eta.agent.device.AgentNotificationHistoryService
import io.github.mangi.eta.agent.device.notifications.NotificationActivityFeed
import io.github.mangi.eta.agent.device.notifications.NotificationAdaptiveSettings
import io.github.mangi.eta.agent.device.notifications.NotificationFilterMode
import io.github.mangi.eta.agent.device.notifications.NotificationFilterSettings
import io.github.mangi.eta.agent.device.notifications.NotificationTopics
import io.github.mangi.eta.agent.device.notifications.remote.HealthResponse
import io.github.mangi.eta.agent.device.notifications.remote.HomelabPreferences
import io.github.mangi.eta.agent.device.notifications.remote.MastraConnection
import io.github.mangi.eta.agent.device.notifications.remote.MastraNotificationClient
import io.github.mangi.eta.agent.device.notifications.remote.MastraNotificationSync
import io.github.mangi.eta.data.car.MyPeugeotCarSource
import io.github.mangi.eta.data.repository.NotificationHistoryRepository
import io.github.mangi.eta.ui.components.coui.CouiButton
import io.github.mangi.eta.ui.components.coui.CouiConfirmDialog
import io.github.mangi.eta.ui.components.coui.CouiInputDialog
import io.github.mangi.eta.ui.components.coui.CouiScaffoldPage
import io.github.mangi.eta.ui.components.coui.CouiTextField
import io.github.mangi.eta.ui.components.coui.PreferenceFooter
import io.github.mangi.eta.ui.components.coui.PreferenceSection
import io.github.mangi.eta.ui.preview.CouiPhonePreviews
import io.github.mangi.eta.ui.preview.CouiPreviewTheme
import io.github.mangi.eta.ui.preview.CouiStressPreviews
import io.github.mangi.eta.ui.screens.home.brief.BriefCardId
import io.github.mangi.eta.ui.screens.home.brief.BriefCustomizationRows
import io.github.mangi.eta.ui.screens.home.brief.BriefVisibility
import io.github.mangi.eta.ui.screens.home.brief.BriefVisibilityPreferences
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.ExpandableGroupHeader
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BriefSettingsSection(val title: String, val summary: String) {
    CONNECTION("Connexion", "Association et synchronisation avec le homelab"),
    CONTENT("Contenu", "Cartes affichées dans le briefing"),
    SORTING("Tri", "Retrait sur Android, préférences et catégories"),
    PRIVACY("Confidentialité", "Données envoyées et apprentissage"),
    HISTORY("Historique", "Consulter ou restaurer les notifications archivées"),
}

@Composable
internal fun IntelligentNotificationsScreen(onBack: () -> Unit, onOpen: (BriefSettingsSection) -> Unit) {
    CouiScaffoldPage(title = "Brief Me", onBack = onBack, compactTitle = true) {
        PreferenceSection(title = null) {
            CardListGroup {
                BriefSettingsSection.entries.forEach { section ->
                    item(key = section.name) {
                        ArrowPreference(title = section.title, summary = section.summary, onClick = { onOpen(section) })
                    }
                }
            }
        }
    }
}

internal fun briefHealthStatus(health: HealthResponse): String {
    val model = health.model
    val availability = when {
        !model.enabled -> "Modèle désactivé"
        model.available == true -> "Modèle disponible"
        model.available == false -> "Modèle indisponible"
        else -> "Disponibilité du modèle inconnue"
    }
    return listOfNotNull(
        "État du homelab : ${health.status}",
        "Politique : ${health.policyVersion}",
        availability,
        model.version?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
}

@Composable
internal fun BriefNotificationSettings(section: BriefSettingsSection, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var listenerGranted by remember { mutableStateOf(AgentNotificationHistoryService.isEnabled(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) listenerGranted = AgentNotificationHistoryService.isEnabled(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var status by remember { mutableStateOf("") }
    var config by remember { mutableStateOf(NotificationFilterSettings.load(context)) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var categoryName by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(MastraConnection.enabled(context)) }
    var homelabHost by remember { mutableStateOf(MastraConnection.displayHost(context)) }
    var preferencesError by remember { mutableStateOf(false) }
    var pairingDialog by remember { mutableStateOf(false) }
    var pairingText by remember { mutableStateOf("") }
    var confirmForget by remember { mutableStateOf(false) }
    var learningConsent by remember { mutableStateOf(MastraConnection.learningConsent(context)) }
    var lastSync by remember { mutableStateOf(MastraConnection.lastStatus(context)) }
    var preferences by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var showPreferences by rememberSaveable { mutableStateOf(false) }

    fun action(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                status = ""
                task()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = "Action impossible. Vérifiez la connexion et réessayez."
            } finally {
                busy = false
                lastSync = MastraConnection.lastStatus(context)
            }
        }
    }

    fun loadPreferences() = action {
        preferences = null
        preferencesError = false
        try {
            val pairing = MastraConnection.load(context) ?: error("Homelab non associé")
            preferences = withContext(Dispatchers.IO) { HomelabPreferences.list(pairing) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            preferencesError = true
        }
    }

    LaunchedEffect(section, showPreferences, paired) {
        if (section == BriefSettingsSection.SORTING && showPreferences && paired) loadPreferences()
    }

    // COUI dialogs must be drawn in the page overlay slot, where the overlay host lives.
    val dialogs: @Composable () -> Unit = {
        CouiInputDialog(
            visible = pairingDialog,
            title = "Associer le homelab",
            message = "La chaîne contient un secret : elle est chiffrée par Android Keystore puis effacée de cet écran.",
            value = pairingText,
            onValueChange = { pairingText = it.trim().take(600) },
            confirmText = "Associer",
            confirmEnabled = MastraConnection.parsePairing(pairingText) != null,
            onConfirm = {
                val pairing = MastraConnection.parsePairing(pairingText)
                pairingText = ""
                pairingDialog = false
                if (pairing == null) status = "Chaîne invalide (HTTPS requis)."
                else {
                    MastraConnection.save(context, pairing)
                    paired = true
                    homelabHost = MastraConnection.displayHost(context)
                    status = "Homelab associé. Les nouvelles notifications seront analysées."
                    MastraNotificationSync.request(context, delayMs = 0)
                }
            },
            onDismissRequest = { pairingText = ""; pairingDialog = false },
        )
        CouiConfirmDialog(
            visible = confirmForget, title = "Dissocier ce téléphone ?",
            message = "Les notifications ne seront plus analysées. Révoquez aussi l'appareil sur le homelab.",
            confirmText = "Dissocier", destructive = true,
            onConfirm = {
                MastraConnection.forget(context)
                paired = false
                confirmForget = false
                status = "Homelab dissocié"
            },
            onDismissRequest = { confirmForget = false },
        )
        CouiConfirmDialog(
            visible = confirmReset, title = "Réinitialiser l'apprentissage ?",
            message = "Les notifications restent dans l'historique. Les préférences explicites du homelab sont conservées.",
            confirmText = "Réinitialiser", destructive = true,
            onConfirm = { confirmReset = false; action {
                withContext(Dispatchers.IO) { NotificationHistoryRepository(context).resetLearning() }
                NotificationActivityFeed.notifyChanged()
                status = try {
                    withContext(Dispatchers.IO) {
                        MastraConnection.load(context)?.let {
                            MastraNotificationClient(it).resetLearning(includeUserPreferences = false)
                        }
                    }
                    "Apprentissage réinitialisé"
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    "Apprentissage effacé sur ce téléphone. Le homelab n’a pas confirmé la réinitialisation. Réessayez."
                }
            } },
            onDismissRequest = { confirmReset = false },
        )
    }
    CouiScaffoldPage(title = section.title, onBack = onBack, compactTitle = true, overlay = dialogs) {
        if (status.isNotBlank()) PreferenceFooter(text = status)
        when (section) {
            BriefSettingsSection.CONNECTION -> BriefConnectionRows(
                host = if (paired) homelabHost ?: "Homelab associé" else null,
                syncStatus = lastSync,
                busy = busy,
                onPair = { pairingText = ""; pairingDialog = true },
                onTest = { action {
                    val pairing = MastraConnection.load(context) ?: error("Homelab non associé")
                    status = briefHealthStatus(withContext(Dispatchers.IO) { MastraNotificationClient(pairing).health() })
                } },
                onSync = { action {
                    val outcome = withContext(Dispatchers.IO) { MastraNotificationSync(context).run() }
                    NotificationActivityFeed.notifyChanged()
                    status = if (outcome == MastraNotificationSync.Outcome.DONE) "Synchronisation terminée"
                        else "Synchronisation incomplète · nouvel essai automatique"
                } },
                onForget = { if (!busy) confirmForget = true },
            )
            BriefSettingsSection.SORTING -> BriefSortingRows(
                autoRemoval = config.mode == NotificationFilterMode.PERSONALIZED,
                listenerGranted = listenerGranted,
                onAutoRemovalChange = { enabled ->
                    if (enabled && !listenerGranted) status = "Autorisez d'abord l'accès aux notifications Android."
                    else {
                        val next = config.copy(mode = if (enabled) NotificationFilterMode.PERSONALIZED else NotificationFilterMode.OFF)
                        NotificationFilterSettings.save(context, next)
                        config = next
                        if (enabled) AgentNotificationHistoryService.reconsiderAndroidDismissals(context)
                    }
                },
                onOpenListenerSettings = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                paired = paired,
                showPreferences = showPreferences,
                onShowPreferencesChange = { showPreferences = it },
                preferences = preferences,
                preferencesError = preferencesError,
                busy = busy,
                onRetryPreferences = { loadPreferences() },
                onDeletePreference = { id -> action {
                    val pairing = MastraConnection.load(context) ?: error("Homelab non associé")
                    withContext(Dispatchers.IO) { HomelabPreferences.delete(pairing, id) }
                    preferences = withContext(Dispatchers.IO) { HomelabPreferences.list(pairing) }
                    status = "Préférence supprimée"
                } },
                categories = NotificationTopics.titles.map { (id, _) -> id to NotificationAdaptiveSettings.title(context, id) },
                showCategories = showCategories,
                onShowCategoriesChange = { showCategories = it; if (!it) editingName = null },
                editingCategory = editingName,
                onEditCategory = { id, title ->
                    editingName = if (editingName == id) null else id
                    categoryName = title
                },
                categoryName = categoryName,
                onCategoryNameChange = { categoryName = it.take(50) },
                onSaveCategory = { id ->
                    val name = categoryName.trim()
                    if (name.length in 3..50) {
                        NotificationAdaptiveSettings.setTitle(context, id, name)
                        editingName = null
                        status = "Catégorie renommée"
                    } else status = "Nom invalide"
                },
            )
            BriefSettingsSection.PRIVACY -> BriefPrivacyRows(
                learningConsent = learningConsent,
                onConsent = { learningConsent = it; MastraConnection.setLearningConsent(context, it) },
                onReset = { if (!busy) confirmReset = true },
            )
            else -> error("Not a notification settings section: $section")
        }
    }
}

@Composable
private fun BriefConnectionRows(
    host: String?, syncStatus: String?, busy: Boolean,
    onPair: () -> Unit, onTest: () -> Unit, onSync: () -> Unit, onForget: () -> Unit,
) {
    PreferenceSection(title = "Homelab") {
        CardListGroup {
            if (host == null) item {
                ArrowPreference(
                    title = "Associer le homelab",
                    summary = "Coller la chaîne affichée par « npm run mobile:device -- add »",
                    onClick = onPair,
                )
            } else {
                item {
                    BasicComponent(
                        title = host,
                        summary = syncStatus ?: "Aucune synchronisation pour l'instant",
                    )
                }
                item {
                    ArrowPreference(
                        title = "Tester la connexion",
                        summary = "Vérifie l'authentification et le modèle configuré",
                        enabled = !busy,
                        onClick = onTest,
                    )
                }
                item {
                    ArrowPreference(
                        title = "Synchroniser maintenant",
                        summary = "Envoie les notifications et retours en attente",
                        enabled = !busy,
                        onClick = onSync,
                    )
                }
                item {
                    ArrowPreference(
                        title = "Dissocier ce téléphone",
                        summary = "Efface le secret de l'appareil ; l'historique local est conservé",
                        onClick = onForget,
                    )
                }
            }
        }
    }
}

@Composable
private fun BriefSortingRows(
    autoRemoval: Boolean,
    listenerGranted: Boolean,
    onAutoRemovalChange: (Boolean) -> Unit,
    onOpenListenerSettings: () -> Unit,
    paired: Boolean,
    showPreferences: Boolean,
    onShowPreferencesChange: (Boolean) -> Unit,
    preferences: List<Pair<String, String>>?,
    preferencesError: Boolean,
    busy: Boolean,
    onRetryPreferences: () -> Unit,
    onDeletePreference: (String) -> Unit,
    categories: List<Pair<String, String>>,
    showCategories: Boolean,
    onShowCategoriesChange: (Boolean) -> Unit,
    editingCategory: String?,
    onEditCategory: (id: String, title: String) -> Unit,
    categoryName: String,
    onCategoryNameChange: (String) -> Unit,
    onSaveCategory: (String) -> Unit,
) {
    PreferenceSection(title = "Android") {
        CardListGroup {
            item {
                SwitchPreference(
                    title = "Retrait automatique",
                    summary = "Garder dans Android les notifications « À traiter maintenant »",
                    checked = autoRemoval,
                    onCheckedChange = onAutoRemovalChange,
                )
            }
            if (!listenerGranted) item {
                ArrowPreference(
                    title = "Accès aux notifications Android",
                    summary = "À autoriser pour recevoir les notifications",
                    onClick = onOpenListenerSettings,
                )
            }
        }
    }
    PreferenceFooter(text = "« À voir aujourd’hui » et « Sans importance » restent dans le briefing. " +
        "Certaines notifications restent dans le panneau tant qu’Android bloque leur retrait ou que leur groupe contient d’autres notifications.")
    PreferenceSection(title = "Préférences du homelab") {
        CardListGroup {
            if (!paired) item {
                BasicComponent(title = "Homelab non associé", summary = "Associez-le dans Connexion pour voir vos préférences.")
            } else item {
                ExpandableGroupHeader(
                    title = "Préférences enregistrées",
                    expanded = showPreferences,
                    onExpandedChange = onShowPreferencesChange,
                    summary = "Issues de vos corrections · modifiables sans mise à jour de l'app",
                )
            }
            if (paired && showPreferences) {
                if (preferencesError) item { ArrowPreference(title = "Préférences indisponibles", summary = "Toucher pour réessayer", enabled = !busy, onClick = onRetryPreferences) }
                else if (preferences == null) item { BasicComponent(title = "Chargement…") }
                else if (preferences.isEmpty()) item { BasicComponent(title = "Aucune préférence", summary = "Corrigez une priorité depuis Mon briefing") }
                else preferences.forEach { (id, label) ->
                    item(key = "pref_$id") {
                        ArrowPreference(title = label, summary = "Toucher pour supprimer", enabled = !busy, onClick = { onDeletePreference(id) })
                    }
                }
            }
        }
    }
    PreferenceSection(title = "Catégories") {
        CardListGroup {
            item {
                ExpandableGroupHeader(
                    title = "Renommer les catégories",
                    expanded = showCategories,
                    onExpandedChange = onShowCategoriesChange,
                    summary = "Change les noms affichés, pas le classement",
                )
            }
            if (showCategories) categories.forEach { (id, title) ->
                item(key = "category_$id") {
                    ArrowPreference(
                        title = title,
                        summary = if (editingCategory == id) "Modification" else "Toucher pour renommer",
                        onClick = { onEditCategory(id, title) },
                    )
                }
                if (editingCategory == id) item(key = "category_edit_$id", showDivider = false) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CouiTextField(value = categoryName, onValueChange = onCategoryNameChange, label = "Nom affiché", singleLine = true)
                        CouiButton(text = "Enregistrer", modifier = Modifier.align(Alignment.End), onClick = { onSaveCategory(id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefPrivacyRows(learningConsent: Boolean, onConsent: (Boolean) -> Unit, onReset: () -> Unit) {
    PreferenceFooter(text = "Les codes numériques sont masqués avant l’envoi et les icônes restent sur le téléphone. Si les règles ne suffisent pas, le homelab peut transmettre le contenu filtré au modèle configuré.")
    PreferenceSection(title = "Apprentissage") {
        CardListGroup {
            item {
                SwitchPreference(
                    title = "Apprentissage sur le homelab",
                    summary = "Autoriser la conservation de retours et d’exemples anonymisés lors des prochains envois. Désactiver n’efface pas les données déjà conservées.",
                    checked = learningConsent,
                    onCheckedChange = onConsent,
                )
            }
            item {
                ArrowPreference(
                    title = "Réinitialiser l’apprentissage",
                    summary = "Efface les retours locaux et, si vous êtes associé, l’apprentissage du homelab.",
                    onClick = onReset,
                )
            }
        }
    }
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun BriefSettingsIndexPreview() = CouiPreviewTheme {
    IntelligentNotificationsScreen(onBack = {}, onOpen = {})
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun BriefConnectionPreview() = CouiPreviewTheme {
    CouiScaffoldPage(title = BriefSettingsSection.CONNECTION.title, onBack = {}, compactTitle = true) {
        BriefConnectionRows("homelab.example", "Synchronisation terminée", false, {}, {}, {}, {})
    }
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun BriefPrivacyPreview() = CouiPreviewTheme {
    CouiScaffoldPage(title = BriefSettingsSection.PRIVACY.title, onBack = {}, compactTitle = true) {
        BriefPrivacyRows(false, {}, {})
    }
}

@Composable
internal fun BriefContentSettings(onBack: () -> Unit, onOpenSorting: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { BriefVisibilityPreferences(context) }
    val visibility by preferences.observeVisibility()
    val carSource = remember(context) { MyPeugeotCarSource.get(context) }
    val carSettings by carSource.settings.collectAsState()
    BriefContentPage(visibility, carSettings.hasSession, onBack, onOpenSorting, preferences::setVisible, preferences::setFoodCardsVisible)
}

@Composable
private fun BriefContentPage(
    visibility: BriefVisibility,
    hasCarSession: Boolean,
    onBack: () -> Unit,
    onOpenSorting: () -> Unit,
    onVisibilityChange: (BriefCardId, Boolean) -> Unit,
    onFoodCardsVisibilityChange: (Boolean) -> Unit,
) {
    CouiScaffoldPage(title = BriefSettingsSection.CONTENT.title, onBack = onBack, compactTitle = true) {
        BriefCustomizationRows(visibility, hasCarSession, true, onVisibilityChange, onFoodCardsVisibilityChange)
        PreferenceSection(title = null) {
            CardListGroup { item { ArrowPreference(title = "Tri des notifications", onClick = onOpenSorting) } }
        }
    }
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun BriefContentPreview() = CouiPreviewTheme {
    BriefContentPage(BriefVisibility(emptySet(), true), false, {}, {}, { _, _ -> }, {})
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun BriefSortingPreview() = CouiPreviewTheme {
    CouiScaffoldPage(title = BriefSettingsSection.SORTING.title, onBack = {}, compactTitle = true) {
        BriefSortingRows(
            autoRemoval = false, listenerGranted = false, onAutoRemovalChange = {}, onOpenListenerSettings = {},
            paired = true, showPreferences = true, onShowPreferencesChange = {},
            preferences = listOf("1" to "exemple · canal factures → À voir aujourd'hui"), preferencesError = false, busy = false,
            onRetryPreferences = {}, onDeletePreference = {},
            categories = listOf("work" to "Travail", "agenda" to "Agenda"), showCategories = true, onShowCategoriesChange = {},
            editingCategory = "agenda", onEditCategory = { _, _ -> }, categoryName = "Agenda", onCategoryNameChange = {}, onSaveCategory = {},
        )
    }
}
