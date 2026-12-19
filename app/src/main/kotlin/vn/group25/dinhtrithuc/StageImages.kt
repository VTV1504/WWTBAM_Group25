package vn.group25.dinhtrithuc

import android.content.res.Resources
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

// The artwork is in drawable-nodpi. Share only the pixels the stage and ladder actually
// sample, with the same lifetime as the root composition.
internal class StageImages(private val resources: Resources) {
    val sky by lazy { region(R.drawable.studio_sky, Rect(0, 0, 560, 1080)) }
    val icons by lazy { region(R.drawable.tree_reference, Rect(1313, 154, 1785, 225)) }
    val emblem by lazy { region(R.drawable.intro_frame, Rect(411, 126, 879, 594)) }
    val straps by lazy { BitmapFactory.decodeResource(resources, R.drawable.olga_straps).asImageBitmap() }
    // The platform is always seen in perspective. Even the wide shot uses 25.8% of
    // the screen height. Pre-scale the vertical axis once and retain the full width.
    val floor by lazy {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resources, R.drawable.stage_floor)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(info.size.width, minOf(info.size.height, 448))
        }.asImageBitmap()
    }

    private fun region(id: Int, bounds: Rect): ImageBitmap {
        val source = ImageDecoder.createSource(resources, id)
        return ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setCrop(bounds)
        }.asImageBitmap()
    }
}

internal val LocalStageImages = staticCompositionLocalOf<StageImages> { error("Missing stage artwork") }
