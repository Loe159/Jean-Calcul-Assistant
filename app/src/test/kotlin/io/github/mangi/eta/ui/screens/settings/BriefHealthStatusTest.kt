package io.github.mangi.eta.ui.screens.settings

import io.github.mangi.eta.agent.device.notifications.remote.HealthResponse
import io.github.mangi.eta.agent.device.notifications.remote.ModelHealth
import org.junit.Assert.assertEquals
import org.junit.Test

class BriefHealthStatusTest {
    private fun status(model: ModelHealth) = briefHealthStatus(HealthResponse(1, "ok", "v1", model, ""))

    @Test
    fun modelIdentifierIsDisplayedWithoutInferringItsProvider() {
        for (version in listOf("openai/gpt", "litellm/brief", "brief-alias")) {
            assertEquals("État du homelab : ok · Politique : v1 · Modèle disponible · $version", status(ModelHealth(true, true, version)))
        }
    }

    @Test
    fun missingModelVersionAndAvailabilityDoNotImplyLocalInference() {
        val prefix = "État du homelab : ok · Politique : v1 · "
        assertEquals(prefix + "Disponibilité du modèle inconnue", status(ModelHealth(true, null, null)))
        assertEquals(prefix + "Modèle désactivé", status(ModelHealth(false, null, null)))
        assertEquals(prefix + "Modèle indisponible", status(ModelHealth(true, false, "")))
    }
}
