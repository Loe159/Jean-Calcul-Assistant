package io.github.mangi.eta.ui.screens.food.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.food.RecipeImage
import io.github.mangi.eta.R
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Surface
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

// Image hosts such as Wikimedia reject generic client identifiers (HTTP 403), so name the app.
internal const val RECIPE_IMAGE_USER_AGENT = "Jean-Calcul-Recipe-Images (+https://github.com/Loe159/Jean-Calcul-Assistant)"

private val recipeImages by lazy { OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).build() }

internal fun recipePictureRequest(url: String): Request =
    Request.Builder().url(url).header("User-Agent", RECIPE_IMAGE_USER_AGENT).build()

@Composable
internal fun RecipePicture(
    image: RecipeImage?,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(1.8f).clip(SquircleShape(18.dp)),
    placeholder: Boolean = false,
    showLabel: Boolean = false,
) {
    val bitmap by produceState<Bitmap?>(null, image?.url) {
        value = null
        value = image?.url?.let { withContext(Dispatchers.IO) { loadRecipePicture(it) } }
    }
    val picture = bitmap
    if (picture != null) {
        Image(picture.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else if (placeholder) {
        val colors = COUITheme.colorScheme
        Surface(modifier, color = colors.containerOrange) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val ink = cuisineTint(colors.orange)
                    Icon(CuisineIcons.Utensils, null, Modifier.size(if (showLabel) 36.dp else 24.dp), tint = ink)
                    if (showLabel) Text(stringResource(R.string.food_no_photo), style = COUITheme.textStyles.bodyXS, color = ink)
                }
            }
        }
    }
}

internal fun loadRecipePicture(url: String): Bitmap? {
    return try {
        val request = recipePictureRequest(url)
        recipeImages.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body
            if (body.contentType()?.type != "image") return null
            val source = body.source()
            if (source.request(4L * 1024 * 1024 + 1)) return null
            val bytes = source.readByteArray()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 16384 || bounds.outHeight > 16384) return null
            val options = BitmapFactory.Options().apply {
                while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize.coerceAtLeast(1) > 1600) {
                    inSampleSize = inSampleSize.coerceAtLeast(1) * 2
                }
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
