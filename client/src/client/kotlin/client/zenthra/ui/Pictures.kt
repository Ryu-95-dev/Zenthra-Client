package client.zenthra.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.theme.PolyTheme

/* Pictures of the worlds and servers. The blurred wash is PolyPlus' (LobbyPlayUnit), GPL-3.0, © Polyfrost. */

/** Decoded away from the game's thread; null while waiting, or when the file is not a picture. */
@Composable
private fun picture(bytes: ByteArray?, change: (PolyBitmap) -> PolyBitmap = { it }): ImageBitmap? {
	val image by produceState<ImageBitmap?>(null, bytes) {
		value = if (bytes == null) null else withContext(Dispatchers.IO) { runCatching { PolyBitmap.decode(bytes)?.let(change)?.asComposeImageBitmap() }.getOrNull() }
	}
	return image
}

@Composable
internal fun Picture(bytes: ByteArray?, placeholder: String, size: Dp) {
	val shape = PolyTheme.shape(if (size > 48.dp) 12.dp else 8.dp)
	val image = picture(bytes)
	Box(Modifier.size(size).clip(shape).background(PolyTheme.current.componentBackground).border(1.dp, PolyTheme.current.borderColor, shape), contentAlignment = Alignment.Center) {
		if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.None)
		else Icon(icon(placeholder), null, Modifier.size(size * 0.42f), PolyTheme.current.mutedText)
	}
}

/** The picture, blurred, fading downwards behind the name. */
@Composable
internal fun Wash(bytes: ByteArray?, modifier: Modifier) {
	val image = picture(bytes, ::blurred)
	Box(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
		drawContent()
		drawRect(Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent), blendMode = BlendMode.DstIn)
	}.background(PolyTheme.accent.copy(alpha = 0.35f))) {
		if (image != null) Image(image, null, Modifier.fillMaxSize().alpha(0.9f), Alignment.TopCenter, ContentScale.Crop, filterQuality = FilterQuality.High)
	}
}

private const val SIZE = 192
private const val RADIUS = 12

private fun blurred(source: PolyBitmap): PolyBitmap {
	val channels = Array(4) { IntArray(SIZE * SIZE) }
	for (y in 0 until SIZE) for (x in 0 until SIZE) {
		val from = (y * source.height / SIZE * source.width + x * source.width / SIZE) * 4
		val alpha = source.pixels[from + 3].toInt() and 255
		for (c in 0 until 3) channels[c][y * SIZE + x] = (source.pixels[from + c].toInt() and 255) * alpha / 255
		channels[3][y * SIZE + x] = alpha
	}
	val soft = channels.map(::softened)
	val pixels = ByteArray(SIZE * SIZE * 4)
	for (i in 0 until SIZE * SIZE) {
		val alpha = soft[3][i]
		for (c in 0 until 3) pixels[i * 4 + c] = (soft[c][i] * 255 / alpha.coerceAtLeast(1)).coerceAtMost(255).toByte()
		pixels[i * 4 + 3] = alpha.toByte()
	}
	return PolyBitmap(SIZE, SIZE, pixels)
}

/** Three box blurs in each direction are close to a real one. */
private fun softened(channel: IntArray): IntArray {
	var current = channel
	var spare = IntArray(channel.size)
	repeat(6) {
		for (line in 0 until SIZE) {
			val start = line * SIZE
			var sum = (-RADIUS..RADIUS).sumOf { current[start + it.coerceIn(0, SIZE - 1)] }
			for (i in 0 until SIZE) {
				spare[i * SIZE + line] = sum / (RADIUS * 2 + 1)
				sum += current[start + (i + RADIUS + 1).coerceAtMost(SIZE - 1)] - current[start + (i - RADIUS).coerceAtLeast(0)]
			}
		}
		current = spare.also { spare = current }
	}
	return current
}
