// The sources are written for the newest version; the others are derived from them, never the opposite.
// To support another one: settings.gradle.kts, versions/<minecraft>/gradle.properties, then the names below.
stonecutter active "26.4.1"

stonecutter parameters {
	if (current.parsed < "26.1") replacements {
		string(true) {
			// Drawing: the mouse used to be given to every method.
			replace("extractContents(GuiGraphicsExtractor g)", "renderContents(GuiGraphics g, int mouseX, int mouseY, float delta)")
			replace("extractWidgetRenderState(GuiGraphicsExtractor g)", "renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta)")
			replace("extractRenderState(GuiGraphicsExtractor g)", "render(GuiGraphics g, int mouseX, int mouseY, float delta)")
			replace("extractBackground(GuiGraphicsExtractor g)", "renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta)")
			replace(".extractRenderState(g)", ".render(g, mouseX, mouseY, delta)")
			replace("extractPanorama(g)", "renderPanorama(g, delta)")
			replace("extractBlurredBackground(g)", "renderBlurredBackground(g)")
			replace("GuiGraphicsExtractor", "GuiGraphics")
			replace("g.text(", "g.drawString(")
			replace("g.centeredText(", "g.drawCenteredString(")
			replace("g.textWithWordWrap(", "g.drawWordWrap(")
			replace("g.outline(", "g.renderOutline(")
			replace("g.skin(", "g.submitSkinRenderState(")
			replace("net.minecraft.client.gui.GuiPipeline", "net.minecraft.client.renderer.RenderPipelines")
			replace("GuiPipeline.TEXTURED", "RenderPipelines.GUI_TEXTURED")
			replace("isHighlighted()", "isHoveredOrFocused()")
			// Screens belonged to the game itself.
			replace(".gui.setScreen(", ".setScreen(")
			replace(".gui.screen()", ".screen")
			replace(".gui.overlay()", ".getOverlay()")
			replace(".gui.setOverlay(", ".setOverlay(")
			replace("forUI(SoundEvents.UI_BUTTON_CLICK)", "forUI(SoundEvents.UI_BUTTON_CLICK, 1f)")
			// World data
			replace("RegistryLayer.WORLD", "RegistryLayer.WORLDGEN")
			replace("DynamicRegistries.getWorldRegistries()", "DynamicRegistries.getDynamicRegistries()")
			// Fabric
			replace("client.keymapping.v1.KeyMappingHelper", "client.keybinding.v1.KeyBindingHelper")
			replace("KeyMappingHelper.registerKeyMapping(", "KeyBindingHelper.registerKeyBinding(")
		}
	}
}
