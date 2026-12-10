package io.github.mangi.eta.agent.confirm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.coui.CouiButton
import io.github.mangi.eta.ui.components.coui.CouiButtonRole
import io.github.mangi.eta.ui.components.coui.CouiScaffoldPage
import io.github.mangi.eta.ui.preview.CouiPhonePreviews
import io.github.mangi.eta.ui.preview.CouiPreviewTheme
import io.github.mangi.eta.ui.preview.CouiStressPreviews
import io.github.mangi.eta.ui.preview.previewAction
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.squircle.squircleSurface
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.basic.Icon

/** What the fingerprint zone of a sensitive request is showing. */
internal enum class FingerprintState { Idle, Scanning, Failed, Locked, None }

/**
 * The confirmation sheet. A [ActionRisk.LOW] request is allowed with a button; a [ActionRisk.HIGH] one has no
 * allow button: only the fingerprint (or the device code after a failure) authorizes it.
 */
@Composable
internal fun ActionConfirmationScreen(
    request: ConfirmationRequest,
    fingerprint: FingerprintState,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onRetry: () -> Unit,
    onUseCode: () -> Unit,
) {
    CouiScaffoldPage(
        title = stringResource(R.string.action_confirmation_title),
        onBack = onDeny,
        compactTitle = true,
        overlay = {
            OverlayBottomSheet(show = true, onDismissRequest = onDeny, showDragHandle = true) {
                ActionConfirmationSheetContent(request, fingerprint, onAllow, onDeny, onRetry, onUseCode)
            }
        },
    ) {}
}

@Composable
private fun ActionConfirmationSheetContent(
    request: ConfirmationRequest,
    fingerprint: FingerprintState,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onRetry: () -> Unit,
    onUseCode: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val high = request.risk == ActionRisk.HIGH
    val tint = if (high) scheme.red else scheme.blue
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(48.dp).squircleSurface(tint.copy(alpha = .22f), cornerRadius = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(request.category.icon(), null, Modifier.size(26.dp), tint = tint)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.action_confirmation_asks), scheme.labelSecondary)
            if (high) {
                Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = scheme.labelSecondary)
                Text(stringResource(R.string.action_confirmation_sensitive), scheme.labelSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(request.summary, scheme.labelPrimary, size = 18, weight = FontWeight.Medium)
        Spacer(Modifier.height(20.dp))
        if (high) {
            FingerprintZone(fingerprint, onRetry)
            if (fingerprint == FingerprintState.Failed || fingerprint == FingerprintState.Locked) {
                Spacer(Modifier.height(8.dp))
                CouiButton(
                    text = stringResource(R.string.action_confirmation_use_code),
                    onClick = onUseCode,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            CouiButton(
                text = stringResource(R.string.action_confirmation_decline),
                onClick = onDeny,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 48.dp,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CouiButton(
                    text = stringResource(R.string.action_confirmation_decline),
                    onClick = onDeny,
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                )
                CouiButton(
                    text = stringResource(R.string.action_confirmation_allow),
                    onClick = onAllow,
                    modifier = Modifier.weight(1f),
                    role = CouiButtonRole.Primary,
                    minHeight = 48.dp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FingerprintZone(state: FingerprintState, onRetry: () -> Unit) {
    val scheme = COUITheme.colorScheme
    val ring = when (state) {
        FingerprintState.Scanning -> scheme.primary
        FingerprintState.Failed, FingerprintState.Locked -> scheme.error
        else -> scheme.labelSecondary.copy(alpha = .35f)
    }
    val (title, hint) = when (state) {
        FingerprintState.Idle -> R.string.action_confirmation_fp_idle to R.string.action_confirmation_fp_idle_hint
        FingerprintState.Scanning -> R.string.action_confirmation_fp_scan to R.string.action_confirmation_fp_idle_hint
        FingerprintState.Failed -> R.string.action_confirmation_fp_fail to R.string.action_confirmation_fp_fail_hint
        FingerprintState.Locked -> R.string.action_confirmation_fp_lock to R.string.action_confirmation_fp_lock_hint
        FingerprintState.None -> R.string.action_confirmation_fp_none to R.string.action_confirmation_fp_none_hint
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(ring.copy(alpha = .12f))
                .border(3.dp, ring, CircleShape)
                .clickable(enabled = state == FingerprintState.Idle || state == FingerprintState.Failed, role = Role.Button, onClick = onRetry),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Fingerprint, null, Modifier.size(52.dp), tint = if (state == FingerprintState.Scanning) scheme.primary else scheme.labelPrimary)
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(title), scheme.labelPrimary, weight = FontWeight.Medium)
        Text(stringResource(hint), scheme.labelSecondary)
    }
}

@Composable
private fun Text(text: String, color: Color, size: Int = 14, weight: FontWeight = FontWeight.Normal) {
    io.github.suqi8.coui.kmp.basic.Text(text, color = color, fontSize = size.sp, fontWeight = weight, textAlign = TextAlign.Center)
}

private fun ActionCategory.icon(): ImageVector = when (this) {
    ActionCategory.CALENDAR -> Icons.Rounded.Event
    ActionCategory.ALARM -> Icons.Rounded.Alarm
    ActionCategory.NOTE -> Icons.Rounded.Description
    ActionCategory.SETTINGS -> Icons.Rounded.Settings
    ActionCategory.APP -> Icons.Rounded.Apps
    ActionCategory.ASSISTANT -> Icons.Rounded.AutoAwesome
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun ActionConfirmationLowPreview() = CouiPreviewTheme {
    ActionConfirmationScreen(
        request = ConfirmationRequest("Créer l'événement « Dentiste » mardi 2 déc. 14:00", ActionRisk.LOW, ActionCategory.CALENDAR),
        fingerprint = FingerprintState.Idle,
        onAllow = previewAction("onAllow"),
        onDeny = previewAction("onDeny"),
        onRetry = previewAction("onRetry"),
        onUseCode = previewAction("onUseCode"),
    )
}

@CouiPhonePreviews
@CouiStressPreviews
@Composable
private fun ActionConfirmationHighPreview() = CouiPreviewTheme {
    ActionConfirmationScreen(
        request = ConfirmationRequest("Supprimer l'alarme de 07:00", ActionRisk.HIGH, ActionCategory.ALARM),
        fingerprint = FingerprintState.Idle,
        onAllow = previewAction("onAllow"),
        onDeny = previewAction("onDeny"),
        onRetry = previewAction("onRetry"),
        onUseCode = previewAction("onUseCode"),
    )
}

@CouiPhonePreviews
@Composable
private fun ActionConfirmationHighFailedPreview() = CouiPreviewTheme {
    ActionConfirmationScreen(
        request = ConfirmationRequest("Supprimer l'alarme de 07:00", ActionRisk.HIGH, ActionCategory.ALARM),
        fingerprint = FingerprintState.Failed,
        onAllow = previewAction("onAllow"),
        onDeny = previewAction("onDeny"),
        onRetry = previewAction("onRetry"),
        onUseCode = previewAction("onUseCode"),
    )
}
