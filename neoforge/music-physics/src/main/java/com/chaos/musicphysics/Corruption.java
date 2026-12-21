package com.chaos.musicphysics;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.biome.Biomes;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.EXTEfx;

import java.util.Random;

/**
 * "Corrupted" music deep underground / in the Deep Dark:
 * an OpenAL effect (ring modulator, flanger, echo or distortion) on the music via one aux send,
 * a muffled / quieter dry signal, and a slowed, warbling pitch with random tape-stretch dips.
 *
 * Factor and pitch are computed on the main thread; all OpenAL calls happen on the sound thread.
 */
public final class Corruption {
    private Corruption() {}

    public enum Effect { RING_MODULATOR, FLANGER, ECHO, DISTORTION, NONE }

    /** Smoothed 0..1, main thread writes, sound thread reads. */
    private static volatile float factor;
    private static final Random RNG = new Random();

    // random pitch dip ("tape stretch") state, main thread
    private static int dipTick, dipLen;
    private static float dipDepth;

    /** Called once per client tick before music channels are processed. */
    static void tick() {
        float target = 0f;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (MusicPhysics.CORRUPT_ENABLED.get() && mc.player != null && mc.level != null) {
                double y = mc.player.getY();
                int below = MusicPhysics.CORRUPT_BELOW_Y.get();
                target = clamp((float) ((below - y) / 16.0)); // fades in over 16 blocks below the threshold
                if (MusicPhysics.CORRUPT_DEEP_DARK.get()
                        && mc.level.getBiome(mc.player.blockPosition()).is(Biomes.DEEP_DARK)) {
                    target = 1f;
                }
            }
        } catch (Throwable ignored) {
        }
        float f = factor;
        f += Math.max(-0.0125f, Math.min(0.0125f, target - f)); // ~4 s fade
        factor = f;

        // random tape-stretch dips, more frequent the deeper the corruption
        if (dipLen > 0) {
            if (++dipTick >= dipLen) dipLen = 0;
        } else if (f > 0.05f && RNG.nextFloat() < 0.006f * f) {
            dipTick = 0;
            dipLen = 15 + RNG.nextInt(30);
            dipDepth = 0.05f + RNG.nextFloat() * 0.12f;
        }
    }

    static float factor() {
        return factor;
    }

    private static float strength() {
        try { return MusicPhysics.CORRUPT_STRENGTH.get().floatValue(); } catch (Throwable t) { return 0.7f; }
    }

    /** Pitch offset to add to the music (main thread). */
    static double pitchOffset(double t) {
        float f = factor * strength();
        if (f <= 0.0005f) return 0;
        double slow = MusicPhysics.CORRUPT_SLOWDOWN.get();
        double warble = 0.025 * (Math.sin(t * 0.17 * Math.PI * 2) * 0.6 + Math.sin(t * 0.61 * Math.PI * 2 + 1.3) * 0.4);
        double dip = dipLen > 0 ? dipDepth * Math.sin(Math.PI * dipTick / (double) dipLen) : 0;
        return f * (-slow + warble - dip);
    }

    // ---------------- sound thread ----------------

    private static int slot, effect, sendFilter, directFilter;
    private static Effect builtType;
    private static boolean effectBroken;
    private static final java.util.Set<Integer> APPLIED = new java.util.HashSet<>();
    /** Per source: direct-path {gain, HF} Sound Physics (as shaped by us) last set; restored when corruption ends. */
    private static final java.util.Map<Integer, float[]> LAST_DIRECT = new java.util.concurrent.ConcurrentHashMap<>();
    private static final float[] DRY = {1f, 1f};

    static void setLastDirect(int src, float gain, float hf) {
        LAST_DIRECT.put(src, new float[] {gain, hf});
    }

    private static Effect effectType() {
        try { return MusicPhysics.CORRUPT_EFFECT.get(); } catch (Throwable t) { return Effect.RING_MODULATOR; }
    }

    private static boolean ensureObjects(Effect type) {
        if (directFilter == 0 || !EXTEfx.alIsFilter(directFilter)) {
            directFilter = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(directFilter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            sendFilter = EXTEfx.alGenFilters();
            EXTEfx.alFilteri(sendFilter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            slot = 0; // device was (re)created -> rebuild everything
            APPLIED.clear();
        }
        if (effectBroken || type == Effect.NONE) return false;
        if (slot == 0 || !EXTEfx.alIsAuxiliaryEffectSlot(slot)) {
            slot = EXTEfx.alGenAuxiliaryEffectSlots();
            effect = EXTEfx.alGenEffects();
            builtType = null;
        }
        if (builtType != type) {
            configureEffect(type);
            EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
            builtType = type;
        }
        return true;
    }

    private static void configureEffect(Effect type) {
        switch (type) {
            case RING_MODULATOR -> {
                EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_RING_MODULATOR);
                EXTEfx.alEffectf(effect, EXTEfx.AL_RING_MODULATOR_FREQUENCY, 55f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_RING_MODULATOR_HIGHPASS_CUTOFF, 300f);
                EXTEfx.alEffecti(effect, EXTEfx.AL_RING_MODULATOR_WAVEFORM, 0);
            }
            case FLANGER -> {
                EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_FLANGER);
                EXTEfx.alEffecti(effect, EXTEfx.AL_FLANGER_WAVEFORM, 1);
                EXTEfx.alEffecti(effect, EXTEfx.AL_FLANGER_PHASE, 90);
                EXTEfx.alEffectf(effect, EXTEfx.AL_FLANGER_RATE, 0.12f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_FLANGER_DEPTH, 1.0f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_FLANGER_FEEDBACK, 0.7f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_FLANGER_DELAY, 0.004f);
            }
            case ECHO -> {
                EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_ECHO);
                EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_DELAY, 0.207f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_LRDELAY, 0.33f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_DAMPING, 0.7f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_FEEDBACK, 0.6f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_ECHO_SPREAD, -1.0f);
            }
            case DISTORTION -> {
                EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_DISTORTION);
                EXTEfx.alEffectf(effect, EXTEfx.AL_DISTORTION_EDGE, 0.6f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_DISTORTION_GAIN, 0.25f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_DISTORTION_LOWPASS_CUTOFF, 3000f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_DISTORTION_EQCENTER, 900f);
                EXTEfx.alEffectf(effect, EXTEfx.AL_DISTORTION_EQBANDWIDTH, 1500f);
            }
            default -> {}
        }
    }

    /**
     * Sound thread: apply (or remove) the corruption on a music or jukebox source.
     * allowed = false removes it (e.g. jukebox corruption switched off).
     * Uses aux send 3, which Sound Physics uses for its shortest reverb; Sound Physics restores it on its next evaluation.
     */
    static void applyAL(int src, boolean allowed) {
        try {
            AL10.alGetError();
            float f = allowed ? factor * strength() : 0f;
            float[] last = LAST_DIRECT.getOrDefault(src, DRY);
            Effect type = effectType();
            boolean haveEffect = ensureObjects(type);
            if (f <= 0.001f) {
                if (APPLIED.remove(src)) {
                    if (haveEffect || builtType != null) {
                        org.lwjgl.openal.AL11.alSource3i(src, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 3, EXTEfx.AL_FILTER_NULL);
                    }
                    setDirect(src, last[0], last[1]);
                }
                return;
            }
            if (haveEffect) {
                EXTEfx.alFilterf(sendFilter, EXTEfx.AL_LOWPASS_GAIN, clamp(f));
                EXTEfx.alFilterf(sendFilter, EXTEfx.AL_LOWPASS_GAINHF, 1f);
                org.lwjgl.openal.AL11.alSource3i(src, EXTEfx.AL_AUXILIARY_SEND_FILTER, slot, 3, sendFilter);
                if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                    effectBroken = true; // e.g. device has fewer than 4 aux sends; keep pitch + muffling only
                    org.slf4j.LoggerFactory.getLogger("musicphysics").warn("Music Physics: corruption effect unavailable on this audio device; using pitch + muffling only");
                }
            }
            setDirect(src, last[0] * (1f - 0.45f * f), last[1] * (1f - 0.6f * f));
            APPLIED.add(src);
        } catch (Throwable t) {
            effectBroken = true;
            org.slf4j.LoggerFactory.getLogger("musicphysics").error("Music Physics corruption effect disabled after error", t);
        }
    }

    /** Sound thread, right after Sound Physics re-applied its environment to the music source. */
    static void afterSoundPhysics(int src, boolean allowed) {
        if (allowed && factor * strength() > 0.001f) applyAL(src, true);
        else APPLIED.remove(src); // Sound Physics just restored its own send/direct filter; nothing to undo
    }

    private static void setDirect(int src, float gain, float hf) {
        EXTEfx.alFilterf(directFilter, EXTEfx.AL_LOWPASS_GAIN, clamp(gain));
        EXTEfx.alFilterf(directFilter, EXTEfx.AL_LOWPASS_GAINHF, clamp(hf));
        AL10.alSourcei(src, EXTEfx.AL_DIRECT_FILTER, directFilter);
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
