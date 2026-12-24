package client.zenthra.ui

//? if >1.21.1 && <1.21.11 {
/*import net.minecraft.client.OptionInstance
import net.minecraft.client.Options
import net.minecraft.world.level.GameRules

/^ What the menus ask of the game under its newer names. An option this version does not have is null: it is not shown. ^/

private val NONE: OptionInstance<*>? = null
internal fun Options.graphicsPreset(): OptionInstance<*>? = graphicsMode()
internal fun Options.vignette() = NONE
internal fun Options.chunkSectionFadeInTime() = NONE
internal fun Options.weatherRadius() = NONE
internal fun Options.cutoutLeaves() = NONE
internal fun Options.improvedTransparency() = NONE
internal fun Options.musicToast(): OptionInstance<*>? = showNowPlayingToast()

internal fun GameRules.visit(visitor: GameRules.GameRuleTypeVisitor) = visitGameRuleTypes(visitor)
*///?}
