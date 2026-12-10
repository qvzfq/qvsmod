package com.qv.qvsmod.feature;

import com.qv.qvsmod.util.Msg;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/**
 * Your own sounds: any .wav file in config/qvsmod/sounds (Open Sounds Folder). Played straight to your
 * speakers, at the feature's volume times your Minecraft Master volume.
 */
public final class CustomSound {
	private CustomSound() {}

	public static Path folder() {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("qvsmod").resolve("sounds");
		try {
			Files.createDirectories(p);
		} catch (Exception ignored) {
		}
		return p;
	}

	/** Plays config/qvsmod/sounds/file (".wav" may be left off). volumePercent 100 = the file as it is. */
	public static void play(String file, int volumePercent) {
		if (file == null || file.isBlank() || volumePercent <= 0) return;
		String name = file.trim();
		Path p = folder().resolve(name);
		if (!Files.isRegularFile(p) && !name.toLowerCase(java.util.Locale.ROOT).endsWith(".wav")) p = folder().resolve(name + ".wav");
		if (!Files.isRegularFile(p)) {
			Msg.info("Custom sound not found: config/qvsmod/sounds/" + name + " (only .wav files work)");
			return;
		}
		float master = 1f;
		try {
			master = Minecraft.getInstance().options.getFinalSoundSourceVolume(SoundSource.MASTER);
		} catch (Throwable ignored) {
		}
		float vol = volumePercent / 100f * master;
		if (vol <= 0.0001f) return;
		Path path = p;
		Thread t = new Thread(() -> {
			try (AudioInputStream in = AudioSystem.getAudioInputStream(path.toFile())) {
				Clip clip = AudioSystem.getClip();
				clip.open(in);
				if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
					FloatControl g = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
					float db = (float) (20 * Math.log10(vol));
					g.setValue(Math.max(g.getMinimum(), Math.min(g.getMaximum(), db)));
				}
				clip.addLineListener(e -> {
					if (e.getType() == LineEvent.Type.STOP) clip.close();
				});
				clip.start();
			} catch (Throwable e) {
				Minecraft.getInstance().execute(() -> Msg.info("Couldn't play " + path.getFileName() + ": " + e.getMessage()));
			}
		}, "qvsmod-sound");
		t.setDaemon(true);
		t.start();
	}
}
