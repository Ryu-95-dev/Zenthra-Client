package client.zenthra.hud;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}

/** A picture written by the program, that the game can draw. */
public final class MapTexture implements AutoCloseable {
	final int side;
	public final NativeImage image;
	public final Identifier id;
//? if >=26.4 {
	private final TextureResources texture;
//?} else {
/*	private final DynamicTexture texture;
*///?}

	public MapTexture(String name, int side) {
		this(name, side, side);
	}

	public MapTexture(String name, int side, int height) {
		this.side = side;
		id = Identifier.fromNamespaceAndPath("zenthra", name);
		var textures = Minecraft.getInstance().getTextureManager();
//? if >=26.4 {
		image = new NativeImage(side, height, false);
		var device = RenderSystem.getDevice();
		// Written to, then drawn: the same two uses as the game's own maps.
		var pixels = device.createTexture(() -> "Zenthra " + name, 5, GpuFormat.RGBA8_UNORM, side, height, 1, 1);
		texture = new TextureResources(pixels, device.createTextureView(pixels), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
		textures.registerProvider(id, new ExternalTextureProvider(texture));
//?} elif <1.21.2 {
/*		texture = new DynamicTexture(side, height, false);
		image = texture.getPixels();
		textures.register(id, texture);
*///?} else {
/*		texture = new DynamicTexture(() -> "Zenthra " + name, side, height, false);
		image = texture.getPixels();
		textures.register(id, texture);
*///?}
	}

	public void upload() {
//? if >=26.4 {
		image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
//?} else {
/*		texture.upload();
*///?}
	}

	@Override
	public void close() {
		Minecraft.getInstance().getTextureManager().release(id);
//? if >=26.4 {
		texture.close();
		image.close();
//?}
	}
}
