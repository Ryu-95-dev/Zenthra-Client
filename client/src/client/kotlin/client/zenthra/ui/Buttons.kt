package client.zenthra.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.ConfirmDefaults
import org.polyfrost.design.ui.components.ControlDefaults
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.internal.components.animatedFrame
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * Deeper at the top, lighter at the bottom, whatever the colour under it; the other way round while it is held.
 * To be put after the background: it is drawn on it, and behind the words.
 */
internal fun Modifier.shaded(shape: Shape, pressed: Boolean = false): Modifier = drawWithCache {
	val outline = shape.createOutline(size, layoutDirection, this)
	val colors = listOf(Color.Black.copy(alpha = 0.24f), Color.White.copy(alpha = 0.16f))
	val brush = Brush.verticalGradient(if (pressed) colors.reversed() else colors)
	onDrawWithContent {
		drawOutline(outline, brush)
		drawContent()
	}
}

/** Polyfrost's button, whose colours it takes, with Zenthra's gradient between the background and the words. Flat when it cannot be used. */
@Composable
internal fun TextButton(
	text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: ControlStyle = ControlStyle.Secondary, size: ControlSize = ControlSize.Regular,
	enabled: Boolean = true, active: Boolean = false, fillWidth: Boolean = false, icon: String? = null, trailing: (@Composable () -> Unit)? = null,
) {
	val theme = PolyTheme.current
	val source = remember { MutableInteractionSource() }
	val pressed by source.collectIsPressedAsState()
	val hovered by source.collectIsHoveredAsState()
	val lit = enabled && (hovered || active)
	val fill by Motion.animateColorAsState(when (style) {
		ControlStyle.DangerFilled -> theme.error.copy(alpha = if (lit) ButtonDefaults.FILLED_HOVER_ALPHA else 1f)
		ControlStyle.Danger -> theme.error.copy(alpha = if (lit) ButtonDefaults.DANGER_HOVER_ALPHA else ButtonDefaults.DANGER_REST_ALPHA)
		ControlStyle.Tinted -> PolyTheme.accent.copy(alpha = if (lit) ButtonDefaults.TINT_HOVER_ALPHA else ButtonDefaults.TINT_REST_ALPHA)
		ControlStyle.Primary -> Color.Transparent
		ControlStyle.Ghost -> if (lit) theme.componentBackground else Color.Transparent
		else -> theme.componentBackground
	})
	val border by Motion.animateColorAsState(when (style) {
		ControlStyle.Secondary -> if (lit) theme.textColorSecondary else theme.borderColor
		ControlStyle.Tinted -> PolyTheme.accent.copy(alpha = if (lit) 1f else ButtonDefaults.TINT_BORDER_ALPHA)
		else -> Color.Transparent
	})
	val accent by Motion.animateFloatAsState(if (style != ControlStyle.Primary) 0f else if (lit) ButtonDefaults.FILLED_HOVER_ALPHA else 1f)

	val shape = ButtonDefaults.shape(style)
	val metrics = ControlDefaults.metrics(size)
	val content = ButtonDefaults.contentColor(style)
	Row(
		modifier.then(if (fillWidth) Modifier.fillMaxWidth() else Modifier).heightIn(min = metrics.height)
			.graphicsLayer { alpha = if (enabled) 1f else theme.disabledAlpha }
			.animatedFrame(shape, { fill }, { accent }) { border }
			.then(if (enabled && style != ControlStyle.Ghost) Modifier.shaded(shape, pressed) else Modifier)
			.control(text, onClick, enabled = enabled, shape = shape, indication = false, interactionSource = source)
			.padding(horizontal = metrics.horizontalPadding, vertical = 4.dp),
		Arrangement.spacedBy(ButtonDefaults.contentSpacing, Alignment.CenterHorizontally), Alignment.CenterVertically,
	) {
		if (icon != null) Icon(icon, null, Modifier.size(ButtonDefaults.iconSize(size)), content)
		Text(text, Modifier, content, PolyTheme.typography.body.copy(fontSize = ButtonDefaults.fontSize(size), fontWeight = FontWeight.Normal), 1, TextOverflow.Ellipsis, textAlign = TextAlign.Center)
		trailing?.invoke()
	}
}

@Composable
internal fun TextButton(
	text: String, icon: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: ControlStyle = ControlStyle.Secondary, size: ControlSize = ControlSize.Regular,
	enabled: Boolean = true, active: Boolean = false, fillWidth: Boolean = false,
) = TextButton(text, onClick, modifier, style, size, enabled, active, fillWidth, icon)

/** Asks for a second click, and forgets the first one after a while. */
@Composable
internal fun ArmedConfirmButton(text: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, armedText: String, style: ControlStyle = ControlStyle.Danger) {
	var armedAt by remember { mutableStateOf<Long?>(null) }
	var width by remember { mutableIntStateOf(0) }
	val armed = armedAt != null
	LaunchedEffect(armedAt) {
		if (armedAt == null) return@LaunchedEffect
		delay(ConfirmDefaults.timeoutMillis)
		armedAt = null
	}
	TextButton(
		if (armed) armedText else text,
		{
			val at = armedAt
			if (at == null) armedAt = System.currentTimeMillis()
			// A double click is not a yes.
			else if (System.currentTimeMillis() - at >= ConfirmDefaults.armDelayMillis) {
				armedAt = null
				onConfirm()
			}
		},
		modifier.onFocusChanged { if (!it.hasFocus) armedAt = null }.onSizeChanged { if (!armed) width = it.width }
			.then(if (armed) Modifier.widthIn(min = with(LocalDensity.current) { width.toDp() }) else Modifier),
		if (!armed) style else if (style == ControlStyle.Danger) ControlStyle.DangerFilled else ControlStyle.Primary,
	)
}
