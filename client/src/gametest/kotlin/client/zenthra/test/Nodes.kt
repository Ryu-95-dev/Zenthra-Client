package client.zenthra.test

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.minecraft.screen.ComposeScreen

/** Finds what is written on a screen drawn by the engine, as a screen reader would. Popups are apart: not seen here. */
object Nodes {
	/** Middle of the smallest (or largest) thing to click bearing this text, in pixels of a window this wide; null when absent, hidden or disabled. */
	@JvmStatic
	fun click(screen: Screen?, label: String, largest: Boolean, windowWidth: Int): IntArray? {
		val (all, scale) = nodes(screen, windowWidth) ?: return null
		val found = all.filter { SemanticsActions.OnClick in it.config && SemanticsProperties.Disabled !in it.config && label in texts(it) }.map { it.boundsInRoot }.filter { it.width > 1 && it.height > 1 }
		val at = (if (largest) found.maxByOrNull(::area) else found.minByOrNull(::area)) ?: return null
		return intArrayOf((at.center.x * scale).toInt(), (at.center.y * scale).toInt())
	}

	/** Whether this text is seen anywhere. */
	@JvmStatic
	fun shows(screen: Screen?, text: String): Boolean = nodes(screen, 1)?.first.orEmpty().any { node -> node.boundsInRoot.height > 1 && texts(node).any { text in it } }

	/** Bounds of the field, slider or text with this name: left, top, right, bottom, in pixels of the window. */
	@JvmStatic
	fun bounds(screen: Screen?, label: String, windowWidth: Int): IntArray? {
		val (all, scale) = nodes(screen, windowWidth) ?: return null
		val slider = all.filter { SemanticsProperties.ProgressBarRangeInfo in it.config && label in texts(it) }
		return (slider.ifEmpty { all.filter { label in texts(it) } }).map { it.boundsInRoot }.firstOrNull { it.width > 1 }?.let { intArrayOf((it.left * scale).toInt(), (it.top * scale).toInt(), (it.right * scale).toInt(), (it.bottom * scale).toInt()) }
	}

	private fun area(at: Rect) = at.width * at.height

	private fun texts(node: SemanticsNode): List<String> =
		node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

	private fun nodes(screen: Screen?, windowWidth: Int): Pair<List<SemanticsNode>, Float>? {
		if (screen !is ComposeScreen) return null
//? if >=1.21.11 || <1.21.2 {
		val probe = field(ComposeScreen::class.java, screen, "sceneContextOrNull")?.let { field(it.javaClass, it, "pointerProbe") } ?: return null
		val root = field(probe.javaClass, probe, "mainRoot") ?: return null
//?} else {
/*		val scene = field(ComposeScreen::class.java, screen, "sceneHandle")?.let { field(it.javaClass, it, "scene") } ?: return null
		val root = field(scene.javaClass, scene, "mainOwner") ?: return null
*///?}
		val owner = root.javaClass.getMethod("getSemanticsOwner").apply { isAccessible = true }.invoke(root) as SemanticsOwner
		val top = owner.unmergedRootSemanticsNode
		val all = mutableListOf<SemanticsNode>()
		fun walk(node: SemanticsNode) {
			all += node
			node.children.forEach(::walk)
		}
		walk(top)
		return all to windowWidth / top.size.width.toFloat()
	}

	private fun field(type: Class<*>, target: Any, name: String): Any? = type.getDeclaredField(name).apply { isAccessible = true }.get(target)
}
