package io.github.mangi.eta.agent.confirm

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.mangi.eta.R
import io.github.mangi.eta.data.model.AppearanceSettings
import io.github.mangi.eta.ui.app.AgentAppTheme
import io.github.mangi.eta.ui.preview.CouiPhonePreviews
import io.github.mangi.eta.ui.preview.CouiPreviewTheme
import io.github.mangi.eta.ui.preview.CouiStressPreviews
import io.github.mangi.eta.ui.preview.previewAction

/**
 * Bottom sheet asking the user to confirm one sensitive agent action. Accepter is enough for a
 * [ActionRisk.LOW] action; a [ActionRisk.HIGH] one is authorized by the fingerprint alone (device PIN as fallback).
 */
class ActionConfirmationActivity : ComponentActivity() {
    private var requestId: String? = null
    private var request by mutableStateOf<ConfirmationRequest?>(null)
    private var fingerprint by mutableStateOf(FingerprintState.Idle)
    private var verifying = false
    private var answered = false
    private var biometricCancel: CancellationSignal? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        if (!bind(intent)) {
            finish()
            return
        }
        startVerification()
        lifecycleScope.launch {
            // The request ended (timeout, run over): close instead of leaving a popup nobody listens to.
            ActionConfirmation.current()?.active?.collect { active ->
                if (active == null) {
                    answered = true
                    finish()
                }
            }
        }
        setContent {
            AgentAppTheme(appearance = AppearanceSettings(), applyInterfaceScale = false) {
                val current = request
                if (current != null) {
                    ActionConfirmationScreen(
                        request = current,
                        fingerprint = fingerprint,
                        onAllow = { answer(ConfirmationDecision.APPROVED) },
                        onDeny = { answer(ConfirmationDecision.DECLINED) },
                        onRetry = { verifyUser(credentialOnly = false) },
                        onUseCode = { verifyUser(credentialOnly = true) },
                    )
                }
            }
        }
    }

    /** A new request reuses this singleTask instance: forget the previous one and show the new one. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        biometricCancel?.cancel()
        verifying = false
        fingerprint = FingerprintState.Idle
        if (!bind(intent)) finish() else startVerification()
    }

    private fun bind(intent: Intent): Boolean {
        requestId = ActionConfirmation.requestId(intent)
        request = requestId?.let { ActionConfirmation.current()?.requestFor(it) }
        answered = request == null
        return request != null
    }

    /** A sensitive action opens the system prompt on its own: the fingerprint is the only way to allow it. */
    private fun startVerification() {
        if (request?.risk == ActionRisk.HIGH) verifyUser(credentialOnly = false)
    }

    private fun verifyUser(credentialOnly: Boolean) {
        if (verifying) return
        val strong = BiometricManager.Authenticators.BIOMETRIC_STRONG
        val credential = BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canStrong = getSystemService(BiometricManager::class.java)
            ?.canAuthenticate(strong) == BiometricManager.BIOMETRIC_SUCCESS
        val canCredential = getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        val useCredential = canCredential && (credentialOnly || !canStrong)
        if (!canStrong && !useCredential) {
            fingerprint = FingerprintState.None
            return
        }
        verifying = true
        fingerprint = FingerprintState.Scanning
        val builder = BiometricPrompt.Builder(this)
            .setTitle(getString(R.string.action_confirmation_title))
            .setDescription(request?.summary.orEmpty())
        if (useCredential) {
            builder.setAllowedAuthenticators(credential)
        } else {
            builder.setAllowedAuthenticators(strong)
            builder.setNegativeButton(getString(R.string.action_confirmation_cancel), mainExecutor) { _, _ -> }
        }
        val signal = CancellationSignal().also { biometricCancel = it }
        builder.build().authenticate(signal, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                answer(ConfirmationDecision.APPROVED)
            }

            override fun onAuthenticationFailed() {
                fingerprint = FingerprintState.Failed
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                verifying = false
                fingerprint = when (errorCode) {
                    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> FingerprintState.Locked
                    BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
                    BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE -> FingerprintState.None
                    else -> if (fingerprint == FingerprintState.Failed) FingerprintState.Failed else FingerprintState.Idle
                }
            }
        })
    }

    private fun answer(decision: ConfirmationDecision) {
        if (answered) return
        answered = true
        biometricCancel?.cancel()
        requestId?.let { ActionConfirmation.current()?.resolve(it, decision) }
        finish()
    }

    override fun onDestroy() {
        if (!answered && isFinishing) {
            answered = true
            requestId?.let { ActionConfirmation.current()?.resolve(it, ConfirmationDecision.DECLINED) }
        }
        super.onDestroy()
    }

}

