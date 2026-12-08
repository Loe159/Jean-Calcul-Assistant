package io.github.mangi.eta.ui.screens.food.components

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipePictureRequestTest {
    @Test fun recipePicturesIdentifyTheAppToImageHosts() {
        val request = recipePictureRequest("https://upload.wikimedia.org/wikipedia/commons/5/5c/Chicken_quesadilla_1.jpg")

        assertEquals(RECIPE_IMAGE_USER_AGENT, request.header("User-Agent"))
        assertEquals("upload.wikimedia.org", request.url.host)
    }
}
