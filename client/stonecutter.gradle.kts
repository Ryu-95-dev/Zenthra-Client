// The sources are written for the newest version; the others are derived from them, never the opposite.
// To support another one: settings.gradle.kts, versions/<minecraft>/gradle.properties, then the names below.
stonecutter active "26.4.1"

stonecutter parameters {
	// The mouse was still given to every method, and the pictures of the interface had another name.
	if (current.parsed >= "26.1" && current.parsed < "26.4") replacements {
		string(true) {
			for (name in listOf("extractContents", "extractWidgetRenderState", "extractRenderState", "extractBackground")) replace("$name(GuiGraphicsExtractor g)", "$name(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta)")
			replace(".extractRenderState(g)", ".extractRenderState(g, mouseX, mouseY, delta)")
			replace("extractPanorama(g)", "extractPanorama(g, delta)")
			replace("net.minecraft.client.gui.GuiPipeline", "net.minecraft.client.renderer.RenderPipelines")
			replace("GuiPipeline.TEXTURED", "RenderPipelines.GUI_TEXTURED")
		}
	}
	if (current.parsed < "26.3") replacements {
		string(true) { replace("RegistryLayer.WORLD", "RegistryLayer.WORLDGEN") }
	}
	if (current.parsed < "26.2") replacements {
		string(true) {
			replace("renderer.gameRenderState()", "renderer.getGameRenderState()")
			replace("renderer.mainCamera()", "renderer.getMainCamera()")
			replace("mc.levelExtractor.extract(", "mc.levelRenderer.extractLevel(")
		}
	}
	if (current.parsed < "26.3" && current.parsed >= "26.1") replacements {
		string(true) {
			replace("pack.openMetadata()", "pack.open()")
			replace("OptionsScreen(from!!, mc.options)", "OptionsScreen(from!!, mc.options, mc.level != null)")
			replace("OptionsScreen(this@SettingsScreen, game)", "OptionsScreen(this@SettingsScreen, game, mc.level != null)")
		}
	}
	if (current.parsed < "26.2") replacements {
		string(true) {
			// Screens belonged to the game itself.
			replace(".gui.setScreen(", ".setScreen(")
			replace(".gui.screen()", ".screen")
			replace(".gui.overlay()", ".getOverlay()")
			replace(".gui.setOverlay(", ".setOverlay(")
		}
	}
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
			replace("forUI(SoundEvents.UI_BUTTON_CLICK)", "forUI(SoundEvents.UI_BUTTON_CLICK, 1f)")
			// World data
			replace("DynamicRegistries.getWorldRegistries()", "DynamicRegistries.getDynamicRegistries()")
			// Fabric
			replace("client.keymapping.v1.KeyMappingHelper", "client.keybinding.v1.KeyBindingHelper")
			replace("KeyMappingHelper.registerKeyMapping(", "KeyBindingHelper.registerKeyBinding(")
		}
	}
	// Older names.
	if (current.parsed < "1.21.11") replacements {
		string(true) {
			replace("Identifier", "ResourceLocation")
			replace("identifier()", "location()")
			replace("net.minecraft.util.Util", "net.minecraft.Util")
			replace("net.minecraft.world.level.gamerules.GameRules", "net.minecraft.world.level.GameRules")
			replace("net.minecraft.client.model.player.PlayerModel", "net.minecraft.client.model.PlayerModel")
			replace("net.minecraft.world.entity.monster.zombie.Husk", "net.minecraft.world.entity.monster.Husk")
			replace("net.minecraft.client.renderer.rendertype.", "net.minecraft.client.renderer.")
			replace("RenderTypes", "RenderType")
		}
	}
	// Before the pictures of the interface were prepared apart from being drawn, and before the events of the keyboard. What is missing is in versions/1.21.1/src.
	if (current.parsed < "1.21.2") replacements {
		string(true) {
			// Drawing
			replace("g.pose()", "client.zenthra.old.Flat.of(g)")
			replace("g.nextStratum()", "client.zenthra.old.Old.raise(g)")
			// Keyboard and mouse
			replace("net.minecraft.client.input.", "client.zenthra.old.")
			replace("override fun keyPressed(event: KeyEvent): Boolean {", "override fun keyPressed(key: Int, scan: Int, modifiers: Int): Boolean { val event = KeyEvent(key, scan, modifiers)")
			replace("override fun keyReleased(event: KeyEvent): Boolean {", "override fun keyReleased(key: Int, scan: Int, modifiers: Int): Boolean { val event = KeyEvent(key, scan, modifiers)")
			replace(".keyPressed(event)", ".keyPressed(event.key(), event.scancode(), event.modifiers())")
			replace(".keyReleased(event)", ".keyReleased(event.key(), event.scancode(), event.modifiers())")
			replace(".matches(event)", ".matches(event.key(), event.scancode())")
			replace("InputConstants.getKey(event)", "InputConstants.getKey(event.key(), event.scancode())")
			replace("mc.hasShiftDown()", "Screen.hasShiftDown()")
			replace("mc.hasControlDown()", "Screen.hasControlDown()")
			// Other places and names
			replace("net.minecraft.server.level.ParticleStatus", "net.minecraft.client.ParticleStatus")
			replace("getDeltaTracker()", "getTimer()")
			replace(".deltaTracker", ".timer")
			replace("net.minecraft.world.entity.player.PlayerSkin;", "net.minecraft.client.resources.PlayerSkin;")
			replace("snapTo(rest.x", "moveTo(rest.x")
			replace("getMinSectionY()", "getMinSection()")
			replace("level.getMaxSectionY()", "level.getMaxSection() - 1")
			replace("mc.schedule(", "mc.tell(")
			replace("walkAnimation.stop()", "walkAnimation.setSpeed(0)")
			replace("mc.mouseHandler.getScaledXPos(mc.getWindow()) / mc.getWindow().getGuiScaledWidth()", "mc.mouseHandler.xpos() / mc.getWindow().getScreenWidth()")
			replace("mc.mouseHandler.getScaledYPos(mc.getWindow()) / mc.getWindow().getGuiScaledHeight()", "mc.mouseHandler.ypos() / mc.getWindow().getScreenHeight()")
			// Saved places: the older data has neither default values nor optional ones.
			replace("net.minecraft.world.level.chunk.PalettedContainerFactory", "client.zenthra.old.PalettedContainerFactory")
			replace("new LevelChunkSection(factory)", "factory.section()")
			replace("level.palettedContainerFactory()", "client.zenthra.old.PalettedContainerFactory.create(level.registryAccess())")
			replace("getCompoundOrEmpty(", "getCompound(")
			replace("compoundStream()", "stream().map(CompoundTag.class::cast)")
			replace("properties.keySet()", "properties.getAllKeys()")
			replace("tag.keySet()", "tag.getAllKeys()")
			replace("name.asString().orElse(\"\")", "name.getAsString()")
			replace("tag.getLongArray(\"data\").orElse(null)", "client.zenthra.old.Nbt.longs(tag, \"data\")")
			for (from in listOf("root", "stage", "chunk", "section", "tag", "properties")) for (kind in listOf("getListOrEmpty", "getDoubleOr", "getFloatOr", "getLongOr", "getIntOr", "getStringOr")) replace("$from.$kind(", "client.zenthra.old.Nbt.$kind($from, ")
			replace("model: PlayerModel", "model: PlayerModel<*>")
			replace("model.root()", "client.zenthra.old.Old.ROOT")
		}
	}
}
