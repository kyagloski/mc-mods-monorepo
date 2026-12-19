package com.chaos.musicphysics;

import com.chaos.musicphysics.mixin.ChannelSourceAccessor;
import com.chaos.musicphysics.mixin.SoundEngineAccessor;
import com.chaos.musicphysics.mixin.SoundManagerAccessor;
import com.sonicether.soundphysics.SoundPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;

import java.util.ArrayList;
import java.util.Map;

public final class MusicUpdater {
    private MusicUpdater() {}

    /** Re-entrancy guard; only touched on the sound thread. */
    private static boolean redirecting;
    private static boolean wasEnabled;
    private static boolean broken;

    static int interval() {
        try { return MusicPhysics.UPDATE_TICKS.get(); } catch (Throwable t) { return 40; }
    }

    public static boolean enabled() {
        try { return MusicPhysics.ENABLED.get(); } catch (Throwable t) { return false; }
    }

    /** Called from the SoundPhysics.processSound HEAD mixin. Returns true if handled. */
    public static boolean redirect(int source, double x, double y, double z, SoundSource category,
                                   net.minecraft.resources.ResourceLocation name, float f) {
        if (redirecting || category != SoundSource.MUSIC || x != 0 || y != 0 || z != 0 || !enabled()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return false;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        redirecting = true;
        try {
            // tiny offset so the "sound -> listener" vector is never zero-length
            SoundPhysics.processSound(source, cam.x, cam.y + 0.05, cam.z, category, name, f);
        } finally {
            redirecting = false;
            // music is a listener-relative source: undo any direction re-positioning Sound Physics applied
            AL10.alSource3f(source, AL10.AL_POSITION, 0f, 0f, 0f);
            Corruption.afterSoundPhysics(source);
        }
        return true;
    }

    private static boolean applying;
    /** Strongest reverb send Sound Physics computed for the music at the last evaluation (before our shaping). */
    private static volatile float rawReverb;
    /** Smoothed 0..1 "how cave-like" the surroundings are (from Sound Physics' measured reverb). Main thread writes. */
    private static volatile float caveness;
    /** Smoothed 0..1 "below the detune Y level" factor, main thread. */
    private static float heightFactor;

    // ---- detune / warble (main thread) ----
    private static final java.util.Map<SoundInstance, float[]> PITCH_STATE = new java.util.WeakHashMap<>();
    private static final java.util.Random RNG = new java.util.Random();
    private static boolean pitchBroken;
    private static boolean corruptWasActive;

    /** Every client tick: give each music track a random detune and optional warble. */
    static void tickPitch() {
        if (pitchBroken) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            Corruption.tick();
            boolean corrupt = Corruption.factor() > 0.001f;
            boolean sendCorrupt = corrupt || corruptWasActive;
            corruptWasActive = corrupt;
            var engine = ((SoundManagerAccessor) mc.getSoundManager()).musicphysics$getEngine();
            Map<SoundInstance, ChannelAccess.ChannelHandle> map = ((SoundEngineAccessor) engine).musicphysics$getChannels();
            double chance = MusicPhysics.DETUNE_CHANCE.get();
            double amount = MusicPhysics.DETUNE_AMOUNT.get();
            var dir = MusicPhysics.DETUNE_DIRECTION.get();
            double wobble = MusicPhysics.WOBBLE_AMOUNT.get();
            double speed = MusicPhysics.WOBBLE_SPEED.get();
            double t = net.minecraft.Util.getMillis() / 1000.0;
            float th = MusicPhysics.CAVE_THRESHOLD.get().floatValue();
            float target = enabled() && mc.level != null ? clamp((rawReverb - th) / 0.25f + 0.5f) : 0f;
            // glide ~2.5 s between "outside" and "in a cave" so effects bend in instead of jumping
            float cv = caveness;
            cv += Math.max(-0.02f, Math.min(0.02f, target - cv));
            caveness = cv;
            float caveFactor = MusicPhysics.ONLY_IN_CAVES.get() ? cv : 1f;
            int belowY = MusicPhysics.DETUNE_BELOW_Y.get();
            if (belowY < 320) {
                float hTarget = mc.player != null ? clamp((float) ((belowY - mc.player.getY()) / 16.0)) : 0f;
                heightFactor += Math.max(-0.02f, Math.min(0.02f, hTarget - heightFactor));
            } else {
                heightFactor = 1f;
            }
            caveFactor *= heightFactor;
            for (var e : new ArrayList<>(map.entrySet())) {
                SoundInstance inst = e.getKey();
                if (inst.getSource() != SoundSource.MUSIC || !inst.isRelative()) continue;
                ChannelAccess.ChannelHandle h = e.getValue();
                if (h == null || h.isStopped()) continue;
                float[] st = PITCH_STATE.get(inst);
                if (st == null) {
                    // st[0] = roll in [0,1) deciding if detuned, st[1] = magnitude fraction, st[2] = sign, st[3] = warble phase, st[4] = last applied pitch
                    st = new float[] {RNG.nextFloat(), 0.3f + 0.7f * RNG.nextFloat(), RNG.nextBoolean() ? 1f : -1f,
                            (float) (RNG.nextFloat() * Math.PI * 2), Float.NaN};
                    PITCH_STATE.put(inst, st);
                }
                double offset = 0;
                if (st[0] < chance && amount > 0) {
                    double sign = switch (dir) { case SLOWER -> -1; case FASTER -> 1; default -> st[2]; };
                    offset = sign * amount * st[1];
                }
                if (wobble > 0) {
                    // two detuned sines so the drift feels irregular rather than perfectly periodic
                    double w = Math.sin(t * speed * Math.PI * 2 + st[3]) * 0.7
                             + Math.sin(t * speed * 0.37 * Math.PI * 2 + st[3] * 1.7) * 0.3;
                    offset += wobble * w;
                }
                offset *= caveFactor;
                offset += Corruption.pitchOffset(t);
                float pitch = (float) Math.max(0.5, Math.min(2.0, inst.getPitch() + offset));
                boolean pitchChanged = !(Math.abs(pitch - st[4]) < 1e-4f);
                if (!pitchChanged && !sendCorrupt) continue; // nothing to do -> don't spam the sound thread
                st[4] = pitch;
                final float p = pitch;
                h.execute(ch -> {
                    int src = ((ChannelSourceAccessor) ch).musicphysics$getSource();
                    if (pitchChanged) AL10.alSourcef(src, AL10.AL_PITCH, p);
                    if (sendCorrupt) Corruption.applyAL(src);
                });
            }
        } catch (Throwable t) {
            pitchBroken = true;
            org.slf4j.LoggerFactory.getLogger("musicphysics").error("Music Physics detune disabled after error", t);
        }
    }

    /**
     * Called from the SoundPhysics.setEnvironment HEAD mixin (sound thread).
     * Only reshapes the parameters while we are evaluating music. Returns true if it applied its own values.
     */
    public static boolean shapeEnvironment(int source, float g0, float g1, float g2, float g3,
                                           float c0, float c1, float c2, float c3,
                                           float directHF, float directGain) {
        if (!redirecting || applying) return false;
        rawReverb = Math.max(Math.max(g0, g1), Math.max(g2, g3));
        float d, amount, min;
        float[] w;
        try {
            d = MusicPhysics.DISTANCE.get().floatValue();
            amount = MusicPhysics.REVERB_AMOUNT.get().floatValue();
            min = MusicPhysics.MIN_REVERB.get().floatValue();
            w = MusicPhysics.REVERB_SIZE.get().weights;
        } catch (Throwable t) {
            return false;
        }
        // On the surface the music stays normal: distance, minimum reverb and the reverb boost
        // fade in with how cave-like the surroundings are.
        if (MusicPhysics.EFFECTS_ONLY_IN_CAVES.get()) {
            float cf = caveness;
            d *= cf;
            min *= cf;
            amount = 1f + (amount - 1f) * cf;
        }
        float mult = amount * (1f + 0.5f * d);  // keeps growing past d=1 (values are clamped below)
        float[] g = {g0, g1, g2, g3};
        float[] c = {c0, c1, c2, c3};
        for (int i = 0; i < 4; i++) {
            float floor = min * w[i];
            float v = g[i] * mult;
            if (floor > v) {
                v = floor;
                c[i] = Math.max(c[i], 0.6f);
            }
            g[i] = clamp(v);
            c[i] = clamp(c[i] * falloff(d, 0.3f));
        }
        float dg = clamp(directGain * falloff(d, 0.65f));
        float dhf = clamp(directHF * falloff(d, 0.8f));
        Corruption.lastDirectGain = dg;
        Corruption.lastDirectHF = dhf;
        applying = true;
        try {
            SoundPhysics.setEnvironment(source, g[0], g[1], g[2], g[3], c[0], c[1], c[2], c[3], dhf, dg);
        } finally {
            applying = false;
        }
        return true;
    }

    /** 1 - a*d up to d = 1 (unchanged from earlier versions), then a smooth exponential tail so d up to 3 keeps getting further away. */
    private static float falloff(float d, float a) {
        if (d <= 1f) return 1f - a * d;
        return (1f - a) * (float) Math.exp(-(d - 1f) * 0.8f);
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    /** Main thread: periodically re-evaluate (or clear) the environment of currently playing music. */
    static void tick() {
        if (broken) return;
        try {
            boolean en = enabled();
            if (!en && !wasEnabled) return;
            Minecraft mc = Minecraft.getInstance();
            if (en && (mc.player == null || mc.level == null)) return;
            var engine = ((SoundManagerAccessor) mc.getSoundManager()).musicphysics$getEngine();
            Map<SoundInstance, ChannelAccess.ChannelHandle> map = ((SoundEngineAccessor) engine).musicphysics$getChannels();
            for (var e : new ArrayList<>(map.entrySet())) {
                SoundInstance inst = e.getKey();
                if (inst.getSource() != SoundSource.MUSIC || !inst.isRelative()) continue;
                ChannelAccess.ChannelHandle h = e.getValue();
                if (h == null || h.isStopped()) continue;
                var loc = inst.getLocation();
                h.execute(ch -> {
                    int src = ((ChannelSourceAccessor) ch).musicphysics$getSource();
                    if (en) SoundPhysics.processSound(src, 0, 0, 0, SoundSource.MUSIC, loc);
                    else {
                        SoundPhysics.setDefaultEnvironment(src);
                        Corruption.lastDirectGain = 1f;
                        Corruption.lastDirectHF = 1f;
                    }
                });
            }
            wasEnabled = en;
        } catch (Throwable t) {
            broken = true;
            org.slf4j.LoggerFactory.getLogger("musicphysics").error("Music Physics updater disabled after error", t);
        }
    }
}
