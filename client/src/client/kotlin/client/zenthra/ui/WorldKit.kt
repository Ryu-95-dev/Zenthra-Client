package client.zenthra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.compose.composables.align
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.ButtonDefaults
import org.polyfrost.design.ui.components.Card
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ItemSelectionStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SelectionDefaults
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.ToggleControl
import org.polyfrost.design.ui.components.ToggleRow
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme

/* Pieces of the pages about worlds. After PolyPlus' WorldKit and LobbyCustomizeKit, GPL-3.0, © Polyfrost. */

/** A page in the middle of the scenery: its name, its body, and its buttons at the bottom. */
@Composable
internal fun BoxScope.WorldFrame(title: String, close: () -> Unit, footer: @Composable RowScope.() -> Unit, body: @Composable ColumnScope.() -> Unit) {
	Backdrop()
	Column(Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 940.dp).fillMaxWidth().heightIn(max = 780.dp).fillMaxHeight().panel().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
		Row(verticalAlignment = Alignment.CenterVertically) {
			Line(title, Modifier.weight(1f), style = PolyTheme.current.typography.titleLarge)
			BarButton("close", tr("gui.cancel"), onClick = close)
		}
		body()
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = footer)
	}
}

/** What a page holds, which scrolls. */
@Composable
internal fun Scrolling(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = ScrollContainer(rememberScrollState(), modifier.fillMaxSize(), fadingEdges = true) {
	Column(Modifier.fillMaxWidth().padding(start = 2.dp, end = 12.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(22.dp), content = content)
}

@Composable
internal fun Block(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit = {}) {
	Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
		Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Line(title, style = PolyTheme.current.typography.headingMedium)
				if (subtitle != null) Text(subtitle, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small)
			}
			trailing?.invoke()
		}
		content()
	}
}

/** Rows on one card. */
@Composable
internal fun Sheet(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().card().padding(4.dp), content = content)

@Composable
private fun IconChip(icon: String, danger: Boolean, selected: Boolean, size: Dp = 34.dp) {
	val theme = PolyTheme.current
	val tone = if (danger) theme.error else PolyTheme.accent
	Box(Modifier.size(size).background(if (selected) tone.copy(alpha = 0.28f) else theme.textColor.copy(alpha = 0.07f), PolyTheme.shape(10.dp)), contentAlignment = Alignment.Center) {
		Icon(icon(icon), null, Modifier.size(size * 0.53f), if (selected || danger) tone else theme.textColorSecondary)
	}
}

@Composable
internal fun ChoiceCard(title: String, text: String?, selected: Boolean, onClick: () -> Unit, icon: String? = null, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null) {
	val theme = PolyTheme.current
	Card(Modifier.fillMaxSize(), onClick, title, selected, enabled, PolyTheme.shape(14.dp), contentPadding = PaddingValues(14.dp)) {
		Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else theme.disabledAlpha), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
				if (leading != null) leading() else if (icon != null) IconChip(icon, false, selected)
				Line(title, Modifier.weight(1f), style = theme.typography.bodyMedium)
				if (selected) Icon(icon("check"), null, Modifier.size(16.dp), PolyTheme.accent)
			}
			if (text != null) Text(text, color = theme.textColorSecondary, style = theme.typography.small)
		}
	}
}

@Composable
internal fun <T> ChoiceGrid(items: List<T>, columns: Int, content: @Composable (T) -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
	for (row in items.chunked(columns)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
		for (item in row) Box(Modifier.weight(1f).fillMaxHeight()) { content(item) }
		repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
	}
}

/** Opens something else. */
@Composable
internal fun ActionRow(icon: String, label: String, detail: String?, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
	val theme = PolyTheme.current
	Row(
		Modifier.fillMaxWidth().heightIn(min = 56.dp).selectableRow(false, onClick, label, PolyTheme.shape(10.dp), enabled, role = A11yRole.Button).alpha(if (enabled) 1f else theme.disabledAlpha).padding(horizontal = 10.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		IconChip(icon, danger, false, 32.dp)
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
			Line(label, color = if (danger) theme.error else theme.textColor, style = theme.typography.bodyMedium)
			if (detail != null) Text(detail, color = theme.textColorSecondary, style = theme.typography.small)
		}
		Icon(icon("chevron-right"), null, Modifier.size(16.dp), theme.textColorSecondary)
	}
}

@Composable
internal fun ToggleLine(label: String, checked: Boolean, description: String?, enabled: Boolean = true, framed: Boolean = false, set: (Boolean) -> Unit) = ToggleRow(
	label, checked, set, Modifier.fillMaxWidth(), description, enabled, ToggleControl.Switch, framed, if (framed) ControlSize.Large else ControlSize.Regular,
	contentPadding = if (framed) null else PaddingValues(horizontal = 10.dp, vertical = 6.dp),
)

/** A few words side by side, one of them chosen. */
@Composable
internal fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, enabled: Boolean = true, choose: (T) -> Unit) {
	val theme = PolyTheme.current
	Row(Modifier.fillMaxWidth().alpha(if (enabled) 1f else theme.disabledAlpha).card(radius = 11.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
		for (option in options) {
			val on = option == selected
			Box(Modifier.weight(1f).height(36.dp).selectableRow(on, { if (!on) choose(option) }, label(option), PolyTheme.shape(8.dp), enabled, ItemSelectionStyle.Accent, A11yRole.RadioButton), contentAlignment = Alignment.Center) {
				Line(label(option), Modifier.padding(horizontal = 6.dp), SelectionDefaults.itemContentColor(on, ItemSelectionStyle.Accent), theme.typography.small.copy(fontWeight = if (on) FontWeight.Medium else FontWeight.Normal))
			}
		}
	}
}

/** The steps of a page, joined by lines. */
@Composable
internal fun StepBar(steps: List<String>, current: Int, wrong: Int?, go: (Int) -> Unit) {
	val theme = PolyTheme.current
	Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		steps.forEachIndexed { index, label ->
			if (index > 0) Box(Modifier.weight(1f).height(1.dp).background(if (index <= current) PolyTheme.accent else theme.borderColor))
			val on = index == current
			val error = index == wrong
			val done = index < current && !error
			Row(
				Modifier.selectableRow(on, { go(index) }, label, PolyTheme.shape(10.dp), role = A11yRole.Tab).padding(horizontal = 8.dp, vertical = 6.dp),
				verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
			) {
				val circle = PolyTheme.shape(12.dp)
				val ink = ButtonDefaults.contentColor(ControlStyle.Primary)
				val tone = if (error) theme.error else if (on || done) PolyTheme.accent else Color.Transparent
				Box(Modifier.size(24.dp).background(tone, circle).border(1.dp, if (tone == Color.Transparent) theme.borderColor else tone, circle), contentAlignment = Alignment.Center) {
					if (error || done) Icon(icon(if (error) "triangle-alert" else "check"), null, Modifier.size(14.dp), ink)
					else Line("${index + 1}", color = if (on) ink else theme.textColorSecondary, style = theme.typography.smallMedium)
				}
				Line(label, color = if (error) theme.error else if (on) theme.textColor else theme.textColorSecondary, style = if (on) theme.typography.bodyMedium else theme.typography.body)
			}
		}
	}
}

/** Slides in when {@code page} changes. */
@Composable
internal fun <T> PageSwitch(page: T, forward: Boolean, content: @Composable (T) -> Unit) = key(page) {
	val shown = reveal(220)
	Box(Modifier.fillMaxSize().graphicsLayer {
		alpha = shown
		translationX = (1 - shown) * (if (forward) 1 else -1) * 24.dp.toPx()
	}) { content(page) }
}
