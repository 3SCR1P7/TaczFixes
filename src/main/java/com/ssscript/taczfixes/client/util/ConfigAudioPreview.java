package com.ssscript.taczfixes.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public final class ConfigAudioPreview extends AbstractSoundInstance {
    private static ConfigAudioPreview current;
    private final float noise;
    private final float soundProofing;

    private ConfigAudioPreview(SoundEvent sample, float volume, float noise, float soundProofing) {
        super(sample, SoundSource.PLAYERS, RandomSource.create(0L));
        this.volume = volume;
        this.noise = noise;
        this.soundProofing = soundProofing;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    public static void playRing(int max, int threshold, double strength) {
        float volume = max > threshold ? (float) strength : 0.0F;
        play(volume > 0.0F ? new ConfigAudioPreview(NoiseState.RING, volume, 0.0F, 0.0F) : null);
    }

    public static void playFilter(int max, int threshold, double strength) {
        float noise = max > threshold ? (float) strength : 0.0F;
        play(new ConfigAudioPreview(SoundEvents.FIREWORK_ROCKET_BLAST, 0.4F, noise, 0.0F));
    }

    public static void playSoundProofing(double isolation) {
        play(new ConfigAudioPreview(SoundEvents.FIREWORK_ROCKET_BLAST, 0.4F, 0.0F, (float) isolation));
    }

    public static void playDry() {
        play(new ConfigAudioPreview(SoundEvents.FIREWORK_ROCKET_BLAST, 0.4F, 0.0F, 0.0F));
    }

    private static void play(ConfigAudioPreview preview) {
        var soundManager = Minecraft.getInstance().getSoundManager();
        if (current != null) {
            soundManager.stop(current);
        }
        current = preview;
        if (preview != null) {
            soundManager.play(preview);
        }
    }

    public void filter(ChannelFilter channel) {
        channel.taczfixes$setPreviewFilter(noise, soundProofing);
    }

    public interface ChannelFilter {
        void taczfixes$setPreviewFilter(float noise, float soundProofing);
    }
}
