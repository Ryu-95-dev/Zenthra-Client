package client.zenthra.ui

import com.mojang.authlib.GameProfile
import net.minecraft.WorldVersion
import net.minecraft.client.GameNarrator
import net.minecraft.client.OptionInstance
import net.minecraft.client.Options
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.network.chat.Component
import net.minecraft.tags.TagKey
import net.minecraft.world.flag.FeatureFlagSet
import net.minecraft.world.level.GameRules

/* What the menus ask of the game under its newer names. */

internal fun GameNarrator.saySystemNow(text: Component) = sayNow(text)
internal fun WorldVersion.name(): String = name
internal fun WorldVersion.protocolVersion(): Int = protocolVersion
internal fun LocalPlayer.nameAndId(): GameProfile = gameProfile
internal fun <T> HolderLookup.RegistryLookup<T>.getTagOrEmpty(tag: TagKey<T>): Iterable<Holder<T>> = get(tag).map { it.toList() }.orElse(emptyList())
@Suppress("UNUSED_PARAMETER")
internal fun GameRules.copy(features: FeatureFlagSet): GameRules = copy()

/* The options of the settings that this version does not have: null, they are not shown. */

private val NONE: OptionInstance<*>? = null
internal fun Options.graphicsPreset(): OptionInstance<*>? = graphicsMode()
internal fun Options.inactivityFpsLimit() = NONE
internal fun Options.vignette() = NONE
internal fun Options.chunkSectionFadeInTime() = NONE
internal fun Options.cloudRange() = NONE
internal fun Options.weatherRadius() = NONE
internal fun Options.cutoutLeaves() = NONE
internal fun Options.improvedTransparency() = NONE
internal fun Options.musicFrequency() = NONE
internal fun Options.musicToast() = NONE
internal fun Options.invertMouseX() = NONE
internal fun Options.invertMouseY(): OptionInstance<*>? = invertYMouse()
internal fun Options.toggleAttack() = NONE
internal fun Options.toggleUse() = NONE
internal fun Options.sprintWindow() = NONE
internal fun Options.saveChatDrafts() = NONE
internal fun Options.highContrastBlockOutline() = NONE
internal fun Options.rotateWithMinecart() = NONE
internal fun GameRules.visit(visitor: GameRules.GameRuleTypeVisitor) = GameRules.visitGameRuleTypes(visitor)
