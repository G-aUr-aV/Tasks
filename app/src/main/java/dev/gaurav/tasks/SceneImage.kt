package dev.gaurav.tasks

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Every scene is authored at 1236 px across with its subject on the right.
// Respect the crop in both directions, including the squarer first-launch strip.
const val SCENE_ASPECT = 2.145f

internal fun sceneSample(widthPx: Int, heightPx: Int) =
    when {
        widthPx <= 309 && heightPx <= 143 -> 4
        widthPx <= 618 && heightPx <= 287 -> 2
        else -> 1
    }

private data class ImageKey(@DrawableRes val art: Int, val sample: Int)

private val decoders = Dispatchers.Default.limitedParallelism(2)
private val cache =
    object : LruCache<ImageKey, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: ImageKey, value: Bitmap) = value.allocationByteCount
    }

@Composable
internal fun SceneImage(@DrawableRes art: Int, modifier: Modifier) {
    val resources = LocalResources.current
    BoxWithConstraints(modifier) {
        val request = ImageKey(art, sceneSample(constraints.maxWidth, constraints.maxHeight))
        key(request) {
            val cached = remember { cache.get(request) }
            val loaded by
                produceState(cached) {
                    if (cached == null)
                        value =
                            withContext(decoders) {
                                cache.get(request)
                                    ?: BitmapFactory.decodeResource(
                                            resources,
                                            art,
                                            BitmapFactory.Options().apply {
                                                inSampleSize = request.sample
                                            },
                                        )
                                        ?.also { cache.put(request, it) }
                            }
                }
            val bitmap = loaded
            if (bitmap == null) {
                Spacer(Modifier.matchParentSize().testTag("loading-scene"))
            } else {
                Image(
                    remember(bitmap) { bitmap.asImageBitmap() },
                    null,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.CenterEnd,
                )
            }
        }
    }
}
