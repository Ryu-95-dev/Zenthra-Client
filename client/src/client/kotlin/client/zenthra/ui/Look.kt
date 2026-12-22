package client.zenthra.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import client.zenthra.Zenthra
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.resources.language.I18n
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.locale.Language
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.Util
import org.polyfrost.compose.host.ComposeOptions
import org.polyfrost.compose.host.FocusRingStyle
import org.polyfrost.compose.host.SceneKind
import org.polyfrost.compose.host.WheelHandler
import org.polyfrost.compose.minecraft.hud.HudLayer
import org.polyfrost.design.ui.a11y.A11y
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.UiSound
import org.polyfrost.design.ui.components.releaseFeedback
import org.polyfrost.design.ui.host.DesignUi
import org.polyfrost.design.ui.host.PolyAccent
import org.polyfrost.design.ui.host.PolyFocusRing
import org.polyfrost.design.ui.host.PolyHost
import org.polyfrost.design.ui.host.PolyLayer
import org.polyfrost.design.ui.host.PolyPrefs
import org.polyfrost.design.ui.host.PolyRoot
import org.polyfrost.design.ui.internal.components.AnimationsMotionScale
import org.polyfrost.design.ui.internal.components.WheelGlideRouter
import org.polyfrost.design.ui.internal.themes.UITheme
import org.polyfrost.design.ui.theme.PolyTheme
import java.net.URI

/** Zenthra's colours and settings, given to Polyfrost's components (LGPL-3.0, used unmodified). */
internal object Look : PolyHost {
	private var opacity = -1f
	private var dark by mutableStateOf<UITheme?>(null)
	private var light by mutableStateOf<UITheme?>(null)
	private var chosen by mutableStateOf<UITheme?>(null)
	private var ready = false

	/** To be called when a screen opens, and after a change of the interface settings. */
	fun refresh() {
		if (!ready) {
			ready = true
			DesignUi.host = this
		}
		val wanted = Zenthra.UI.opacity.get().toFloat()
		if (wanted != opacity) {
			opacity = wanted
			dark = theme(PolyTheme.POLYFROSTED_DARK, "dark", 0xFF101013, 0xFF17171B, 0xFF1F1F25, 0xFF1A1A1F, 0xFFF4F4F6, 0xFFB2B2BC, 0x1FFFFFFF)
			light = theme(PolyTheme.POLYFROSTED_LIGHT, "light", 0xFFF3F3F6, 0xFFFFFFFF, 0xFFE6E6EC, 0xFFFAFAFC, 0xFF17171B, 0xFF5A5A66, 0x24000000)
		}
		chosen = when (Zenthra.UI.theme.get()) {
			"light" -> light
			"minecraft" -> PolyTheme.MINECRAFT_DARK as UITheme
			else -> dark
		}
	}

	private fun theme(base: org.polyfrost.design.ui.theme.PolyThemeData, id: String, page: Long, card: Long, control: Long, popup: Long, text: Long, soft: Long, line: Long): UITheme =
		PolyTheme.custom(base, "zenthra_$id", "Zenthra") {
			pageBackground = Color(page).copy(alpha = opacity)
			sidebarBackground = Color(card).copy(alpha = opacity)
			modCardBackground = Color(card).copy(alpha = 0.75f)
			componentBackground = Color(control).copy(alpha = 0.9f)
			chipBackground = Color(control)
			popupBackground = Color(popup).copy(alpha = maxOf(opacity, 0.94f))
			textColor = Color(text)
			textColorSecondary = Color(soft)
			borderColor = Color(line)
		} as UITheme

	override val activeTheme: UITheme? get() = chosen

	override fun ensureThemeLoaded() = refresh()

	override fun themeSibling(theme: UITheme, light: Boolean): UITheme? = if (light) this.light else dark

	override val accent: PolyAccent get() = PolyAccent(Color(Zenthra.UI.accent.get()))

	override val prefs: PolyPrefs = object : PolyPrefs {
		override val animationsEnabled get() = Zenthra.UI.animations.get()
		override val backgroundBlur get() = Zenthra.UI.blur.get()
		override val reduceTransparency get() = Zenthra.UI.opacity.get() >= 1
	}

	/** Zenthra only exists for Windows. */
	override val isWindows: Boolean get() = true

	/** The few words written by the components themselves. */
	override fun translate(key: String, vararg args: Any?): String? = "zenthra.kit.$key".takeIf(Language.getInstance()::has)?.let { tr(it, *args) }

	override fun openLink(url: String): Boolean {
		val screen = mc.gui.screen() ?: return false
		ConfirmLinkScreen.confirmLinkNow(screen, URI(url))
		return true
	}

	override fun clipboardText(): String? = mc.keyboardHandler.clipboard

	override fun setClipboardText(text: String) {
		mc.keyboardHandler.clipboard = text
	}

	override fun screenKey(): Any? = mc.gui.screen()

	override fun playSound(sound: UiSound) {
		if (sound == UiSound.Click) mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK))
	}

	override fun runAsync(task: Runnable) = Util.backgroundExecutor().execute(task)
}

/** How a scene of the engine is set up. */
internal object Engine : ComposeOptions() {
	override val animationScale: Float get() = AnimationsMotionScale.scaleFactor

	override val reducedMotion: Boolean get() = Motion.reduced

	@Composable
	override fun Decorate(owner: Any, content: @Composable () -> Unit) {
		PolyRoot(owner, if (owner is HudLayer) PolyLayer.Hud else PolyLayer.Screen, provideTheme = true, content = content)
	}

	override fun onInputKind(owner: Any, keyboard: Boolean) = A11y.reportInput(keyboard)

	override fun onRemoved(owner: Any) = releaseFeedback(owner)

	override val focusRing: FocusRingStyle
		get() = PolyFocusRing.active?.let { FocusRingStyle(it.color, it.gapColor, it.width, it.gap, it.cornerRadius) } ?: FocusRingStyle.Default

	override fun createWheelHandler(kind: SceneKind): WheelHandler = WheelGlideRouter()
}

internal val mc: Minecraft get() = Minecraft.getInstance()

internal fun tr(key: String, vararg args: Any?): String = I18n.get(key, *args.map { it ?: "" }.toTypedArray())
