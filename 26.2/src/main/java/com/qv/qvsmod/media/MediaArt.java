package com.qv.qvsmod.media;

import com.mojang.blaze3d.platform.NativeImage;
import com.qv.qvsmod.QvsMod;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Album cover as a Minecraft texture, from Windows (PNG file) or from the internet (OnlineCover). */
public final class MediaArt {
	private MediaArt() {}

	public static final Identifier ID = Identifier.fromNamespaceAndPath(QvsMod.MOD_ID, "media_art");
	private static boolean loaded = false;
	private static String key = "";   // the song ("title|artist") this cover belongs to
	private static int texW = 64, texH = 64;

	public static boolean loaded() {
		return loaded;
	}

	/** True if the loaded cover is for this song. */
	public static boolean isFor(String songKey) {
		return loaded && key.equals(songKey);
	}

	public static String key() {
		return key;
	}

	public static int width() {
		return texW;
	}

	public static int height() {
		return texH;
	}

	/** Game thread only. From the PNG the Windows media reader writes. */
	public static void load(Path png, String songKey) {
		try {
			if (!Files.exists(png)) return;
			set(NativeImage.read(Files.readAllBytes(png)), songKey);
		} catch (Exception e) {
			QvsMod.LOGGER.warn("qvsmod: could not load album art", e);
		} finally {
			try {
				Files.deleteIfExists(png);
			} catch (Exception ignored) {
			}
		}
	}

	/** Game thread only. From downloaded image bytes (PNG directly, or JPEG through Java's image reader). */
	public static boolean load(byte[] bytes, String songKey) {
		try {
			set(NativeImage.read(bytes), songKey); // PNG
			return true;
		} catch (Exception notPng) {
			try {
				java.awt.image.BufferedImage src = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes));
				if (src == null) return false;
				NativeImage img = new NativeImage(64, 64, false);
				for (int y = 0; y < 64; y++) {
					for (int x = 0; x < 64; x++) {
						int argb = src.getRGB(x * src.getWidth() / 64, y * src.getHeight() / 64);
						img.setPixel(x, y, argb | 0xFF000000);
					}
				}
				set(img, songKey);
				return true;
			} catch (Throwable e) {
				QvsMod.LOGGER.warn("qvsmod: could not read downloaded album art", e);
				return false;
			}
		}
	}

	private static void set(NativeImage img, String songKey) {
		texW = img.getWidth();
		texH = img.getHeight();
		DynamicTexture tex = new DynamicTexture(() -> "qvsmod media art", img);
		Minecraft.getInstance().getTextureManager().register(ID, tex);
		loaded = true;
		key = songKey == null ? "" : songKey;
	}
}
