package client.zenthra.hud

import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.level.material.MapColor

/* What the HUD asks of the game under its newer names. */

internal val ClientLevel.minY: Int get() = minBuildHeight
internal val Minecraft.deltaTracker: DeltaTracker get() = timer

/** This version keeps red and blue the other way round. */
private fun swapped(color: Int) = color and 0xFF00FF00.toInt() or (color shr 16 and 255) or (color and 255 shl 16)
internal fun MapColor.calculateARGBColor(shade: MapColor.Brightness): Int = swapped(calculateRGBColor(shade))
internal fun NativeImage.setPixel(x: Int, y: Int, argb: Int) = setPixelRGBA(x, y, swapped(argb))
