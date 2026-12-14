package io.github.mangi.eta.ui.screens.food.components

import android.app.Application
import android.graphics.Bitmap
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RecipePictureRequestTest {
    @Test fun recipePicturesIdentifyTheAppToImageHosts() {
        val cdnUrl = "https://images.cuisine.example/photos/recipe.jpg?width=900"
        val request = recipePictureRequest(cdnUrl)

        assertEquals(RECIPE_IMAGE_USER_AGENT, request.header("User-Agent"))
        assertEquals(cdnUrl, request.url.toString())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun decodesAnImageFromAnIndependentHostThatRequiresTheAppUserAgent() {
        val png = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/photos/recipe.png") { exchange ->
            exchange.use {
                if (it.requestHeaders.getFirst("User-Agent") == RECIPE_IMAGE_USER_AGENT) {
                    it.responseHeaders.set("Content-Type", "image/png")
                    it.sendResponseHeaders(200, png.size.toLong())
                    it.responseBody.write(png)
                } else {
                    it.sendResponseHeaders(403, -1)
                }
            }
        }
        server.start()
        try {
            val bitmap = checkNotNull(loadRecipePicture("http://127.0.0.1:${server.address.port}/photos/recipe.png"))
            assertEquals(3, bitmap.width)
            assertEquals(2, bitmap.height)
        } finally {
            server.stop(0)
        }
    }
}
