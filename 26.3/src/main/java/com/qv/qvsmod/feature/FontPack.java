package com.qv.qvsmod.feature;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;

/**
 * A tiny resource pack that only exists in memory. It holds two things: Minecraft's default font
 * definition (pointing at one font file) and that font file. It's put on top of every other pack, so its
 * font wins over a texture pack's; letters the font doesn't have still come from the packs below.
 */
public final class FontPack implements PackResources {
	private static final PackLocationInfo INFO = new PackLocationInfo(
			"qvsmod_custom_font", Component.literal("qvsmod custom font"), PackSource.BUILT_IN, Optional.empty());
	static final String FONT_NS = "qvsmod", FONT_FILE = "custom_font.ttf";
	private static final String JSON_PATH = "font/default.json", FILE_PATH = "font/" + FONT_FILE;

	private final byte[] json;
	private final Path fontFile;

	FontPack(byte[] json, Path fontFile) {
		this.json = json;
		this.fontFile = fontFile;
	}

	@Override
	public IoSupplier<InputStream> getRootResource(String... path) {
		return null;
	}

	@Override
	public IoSupplier<InputStream> getResource(PackType type, Identifier id) {
		if (type != PackType.CLIENT_RESOURCES) return null;
		if (id.getNamespace().equals("minecraft") && id.getPath().equals(JSON_PATH)) return () -> new ByteArrayInputStream(json);
		if (id.getNamespace().equals(FONT_NS) && id.getPath().equals(FILE_PATH)) return IoSupplier.create(fontFile);
		return null;
	}

	@Override
	public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
		if (type != PackType.CLIENT_RESOURCES) return;
		String dir = path.endsWith("/") ? path : path + "/";
		if (namespace.equals("minecraft") && JSON_PATH.startsWith(dir)) {
			output.accept(Identifier.fromNamespaceAndPath("minecraft", JSON_PATH), () -> new ByteArrayInputStream(json));
		}
		if (namespace.equals(FONT_NS) && FILE_PATH.startsWith(dir)) {
			output.accept(Identifier.fromNamespaceAndPath(FONT_NS, FILE_PATH), IoSupplier.create(fontFile));
		}
	}

	@Override
	public Set<String> getNamespaces(PackType type) {
		return type == PackType.CLIENT_RESOURCES ? Set.of("minecraft", FONT_NS) : Set.of();
	}

	@Override
	public <T> T getMetadataSection(MetadataSectionType<T> type) {
		return null;
	}

	@Override
	public PackLocationInfo location() {
		return INFO;
	}

	@Override
	public void close() {
	}
}
