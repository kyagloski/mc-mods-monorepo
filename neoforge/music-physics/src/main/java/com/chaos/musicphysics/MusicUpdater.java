package com.chaos.musicphysics;

import com.chaos.musicphysics.mixin.ChannelHandleAccessor;
import com.chaos.musicphysics.mixin.ChannelSourceAccessor;
import com.chaos.musicphysics.mixin.SoundEngineAccessor;
import com.chaos.musicphysics.mixin.SoundManagerAccessor;
import com.mojang.blaze3d.audio.Channel;
import com.sonicether.soundphysics.SoundPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MusicUpdater {
    private MusicUpdater() {}

    /** Re-entrancy guard while re-evaluating music from the camera; only touched on the sound thread. */
    private static boolean redirecting;
    /** Source of the jukebox song Sound Physics is evaluating for us, or -1; only touched on the sound thread. */
    private static int recordSrc = -1;
    private static boolean wasEnabled, wasRecords;
    private static boolean broken;

    static int interval() {
        try { return MusicPhysics.UPDATE_TICKS.get(); } catch (Throwable t) { return 40; }
    }

    public static boolean enabled() {
        try { return MusicPhysics.ENABLED.get(); } catch (Throwable t) { return false; }
    }

    static boolean recordsEnabled() {
        try { return MusicPhysics.JUKEBOX_ENABLED.get(); } catch (Throwable t) { return false; }
    }

    private static boolean recordDetune() {
        try { return MusicPhysics.JUKEBOX_DETUNE.get(); } catch (Throwable t) { return false; }
    }

    private static boolean recordCorruption() {
        try { return MusicPhysics.JUKEBOX_CORRUPTION.get(); } catch (Throwable t) { return false; }
    }

    /** True while Sound Physics evaluates a jukebox song on our behalf (read by the evaluateEnvironment redirect). */
    public static boolean evaluatingRecord() {
        return recordSrc != -1;
    }

    // ---- which RECORDS sounds count as songs ----
    // RECORDS also holds note blocks; only streamed sounds (music discs, played by jukeboxes or the backpack
    // jukebox upgrade) are songs. Note blocks are left alone so they stay in tune.
    private static final Map<ResourceLocation, Boolean> IS_SONG = new ConcurrentHashMap<>();
    private static final RandomSource PICK = RandomSource.create(0);

    private static boolean isSong(ResourceLocation name) {
        if (name == null) return false;
        return IS_SONG.computeIfAbsent(name, n -> {
            try {
                WeighedSoundEvents ev = Minecraft.getInstance().getSoundManager().getSoundEvent(n);
                if (ev == null) return false;
                Sound s;
                synchronized (PICK) { s = ev.getSound(PICK); }
                return s != null && s.shouldStream();
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static boolean isSong(SoundInstance inst) {
        if (inst.getSource() != SoundSource.RECORDS) return false;
        Sound s = inst.getSound();
        return s != null ? s.shouldStream() : isSong(inst.getLocation());
    }

    /** Called from the SoundPhysics.processSound HEAD mixin. Returns true if handled. */
    public static boolean redirect(int source, double x, double y, double z, SoundSource category,
                                   ResourceLocation name, float f) {
        if (redirecting || recordSrc != -1) return false; // our own nested call: let Sound Physics run
        if (category == SoundSource.MUSIC) {
            if (x != 0 || y != 0 || z != 0 || !enabled()) return false;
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
                Corruption.afterSoundPhysics(source, true);
            }
            return true;
        }
        if (category == SoundSource.RECORDS && recordsEnabled() && isSong(name)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return false;
            // A song at (0,0,0) is listener-relative (e.g. the backpack jukebox playing from your own backpack):
            // like music, it is heard from your head.
            boolean relative = x == 0 && y == 0 && z == 0;
            double sx = x, sy = y, sz = z;
            if (relative) {
                Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                sx = cam.x; sy = cam.y + 0.05; sz = cam.z;
            }
            RECORD_REVERB.put(source, 0f);
            Corruption.setLastDirect(source, 1f, 1f);
            recordSrc = source;
            try {
                SoundPhysics.processSound(source, sx, sy, sz, category, name, f);
            } finally {
                recordSrc = -1;
                if (relative) AL10.alSource3f(source, AL10.AL_POSITION, 0f, 0f, 0f);
                Corruption.afterSoundPhysics(source, recordCorruption());
            }
            return true;
        }
        return false;
    }

    private static boolean applying;
    /** Strongest reverb send Sound Physics computed for the music at the last evaluation (before our shaping). */
    private static volatile float rawReverb;
    /** Same, per jukebox-song source (sound thread writes, main thread reads). */
    private static final Map<Integer, Float> RECORD_REVERB = new ConcurrentHashMap<>();
    /** Smoothed 0..1 "how cave-like" the surroundings are (from Sound Physics' measured reverb). Main thread writes. */
    private static volatile float caveness;
    /** Smoothed 0..1 "below the detune Y level" factor, main thread. */
    private static float heightFactor;

    // ---- detune / warble (main thread) ----
    private static final java.util.Map<SoundInstance, float[]> PITCH_STATE = new java.util.WeakHashMap<>();
    private static final java.util.Random RNG = new java.util.Random();
    private static boolean pitchBroken;
    private static boolean corruptWasActive;

    private static float caveTarget(float reverb, float threshold) {
        return clamp((reverb - threshold) / 0.25f + 0.5f);
    }

    /** Every client tick: give each music track / jukebox song a random detune and optional warble. */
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
            boolean onlyInCaves = MusicPhysics.ONLY_IN_CAVES.get();
            float target = enabled() && mc.level != null ? caveTarget(rawReverb, th) : 0f;
            // glide ~2.5 s between "outside" and "in a cave" so effects bend in instead of jumping
            float cv = caveness;
            cv += Math.max(-0.02f, Math.min(0.02f, target - cv));
            caveness = cv;
            int belowY = MusicPhysics.DETUNE_BELOW_Y.get();
            if (belowY < 320) {
                float hTarget = mc.player != null ? clamp((float) ((belowY - mc.player.getY()) / 16.0)) : 0f;
                heightFactor += Math.max(-0.02f, Math.min(0.02f, hTarget - heightFactor));
            } else {
                heightFactor = 1f;
            }
            boolean records = recordsEnabled();
            boolean recDetune = records && recordDetune();
            boolean recCorrupt = records && recordCorruption();
            for (var e : new ArrayList<>(map.entrySet())) {
                SoundInstance inst = e.getKey();
                boolean music = inst.getSource() == SoundSource.MUSIC && inst.isRelative();
                boolean song = !music && isSong(inst);
                if (!music && !song) continue;
                ChannelAccess.ChannelHandle h = e.getValue();
                if (h == null || h.isStopped()) continue;
                float[] st = PITCH_STATE.get(inst);
                if (st == null) {
                    // st[0] = roll in [0,1) deciding if detuned, st[1] = magnitude fraction, st[2] = sign, st[3] = warble phase,
                    // st[4] = last applied pitch, st[5] = smoothed caveness (jukebox songs only)
                    st = new float[] {RNG.nextFloat(), 0.3f + 0.7f * RNG.nextFloat(), RNG.nextBoolean() ? 1f : -1f,
                            (float) (RNG.nextFloat() * Math.PI * 2), Float.NaN, 0f};
                    PITCH_STATE.put(inst, st);
                }
                float caveFactor;
                if (music) {
                    caveFactor = onlyInCaves ? cv : 1f;
                } else {
                    // a jukebox is "in a cave" when Sound Physics measured cave-like reverb at the jukebox itself
                    Channel ch = ((ChannelHandleAccessor) h).musicphysics$getChannel();
                    Float rev = ch == null ? null : RECORD_REVERB.get(((ChannelSourceAccessor) ch).musicphysics$getSource());
                    float tgt = records && rev != null ? caveTarget(rev, th) : 0f;
                    st[5] += Math.max(-0.02f, Math.min(0.02f, tgt - st[5]));
                    caveFactor = onlyInCaves ? st[5] : 1f;
                }
                caveFactor *= heightFactor;
                boolean detune = music || recDetune;
                double offset = 0;
                if (detune && st[0] < chance && amount > 0) {
                    double sign = switch (dir) { case SLOWER -> -1; case FASTER -> 1; default -> st[2]; };
                    offset = sign * amount * st[1];
                }
                if (detune && wobble > 0) {
                    // two detuned sines so the drift feels irregular rather than perfectly periodic
                    double w = Math.sin(t * speed * Math.PI * 2 + st[3]) * 0.7
                             + Math.sin(t * speed * 0.37 * Math.PI * 2 + st[3] * 1.7) * 0.3;
                    offset += wobble * w;
                }
                offset *= caveFactor;
                boolean corruptThis = music || recCorrupt;
                if (corruptThis) offset += Corruption.pitchOffset(t);
                float pitch = (float) Math.max(0.5, Math.min(2.0, inst.getPitch() + offset));
                boolean pitchChanged = !(Math.abs(pitch - st[4]) < 1e-4f);
                // vanilla re-sends the pitch of tickable sounds (e.g. the backpack jukebox) every tick, so re-apply ours
                boolean resend = inst instanceof TickableSoundInstance && Math.abs(pitch - inst.getPitch()) > 1e-4f;
                boolean sendPitch = pitchChanged || resend;
                if (!sendPitch && !sendCorrupt) continue; // nothing to do -> don't spam the sound thread
                st[4] = pitch;
                final float p = pitch;
                h.execute(c -> {
                    int src = ((ChannelSourceAccessor) c).musicphysics$getSource();
                    if (sendPitch) AL10.alSourcef(src, AL10.AL_PITCH, p);
                    if (sendCorrupt) Corruption.applyAL(src, corruptThis);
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
        if (applying) return false;
        if (!redirecting) {
            if (recordSrc == source) {
                // jukebox song: keep Sound Physics' real values, just remember them
                RECORD_REVERB.put(source, Math.max(Math.max(g0, g1), Math.max(g2, g3)));
                Corruption.setLastDirect(source, directGain, directHF);
            }
            return false;
        }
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
        Corruption.setLastDirect(source, dg, dhf);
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

    /** Main thread: periodically re-evaluate (or clear) the environment of currently playing music and jukebox songs. */
    static void tick() {
        if (broken) return;
        try {
            boolean en = enabled();
            boolean rec = recordsEnabled();
            if (!en && !wasEnabled && !rec && !wasRecords) return;
            Minecraft mc = Minecraft.getInstance();
            boolean inWorld = mc.player != null && mc.level != null;
            var engine = ((SoundManagerAccessor) mc.getSoundManager()).musicphysics$getEngine();
            Map<SoundInstance, ChannelAccess.ChannelHandle> map = ((SoundEngineAccessor) engine).musicphysics$getChannels();
            for (var e : new ArrayList<>(map.entrySet())) {
                SoundInstance inst = e.getKey();
                ChannelAccess.ChannelHandle h = e.getValue();
                if (h == null || h.isStopped()) continue;
                var loc = inst.getLocation();
                if (inst.getSource() == SoundSource.MUSIC && inst.isRelative()) {
                    if (!en && !wasEnabled) continue;
                    if (en && !inWorld) continue;
                    h.execute(ch -> {
                        int src = ((ChannelSourceAccessor) ch).musicphysics$getSource();
                        if (en) SoundPhysics.processSound(src, 0, 0, 0, SoundSource.MUSIC, loc);
                        else {
                            SoundPhysics.setDefaultEnvironment(src);
                            Corruption.setLastDirect(src, 1f, 1f);
                        }
                    });
                } else if (isSong(inst)) {
                    if (!rec && !wasRecords) continue;
                    if (rec && !inWorld) continue;
                    // relative songs (playing from your own backpack) are evaluated from your head, see redirect()
                    boolean rel = inst.isRelative();
                    double x = rel ? 0 : inst.getX(), y = rel ? 0 : inst.getY(), z = rel ? 0 : inst.getZ();
                    h.execute(ch -> {
                        int src = ((ChannelSourceAccessor) ch).musicphysics$getSource();
                        if (rec) SoundPhysics.processSound(src, x, y, z, SoundSource.RECORDS, loc);
                        else {
                            SoundPhysics.setDefaultEnvironment(src);
                            Corruption.setLastDirect(src, 1f, 1f);
                            Corruption.applyAL(src, false);
                            RECORD_REVERB.remove(src);
                        }
                    });
                }
            }
            wasEnabled = en;
            wasRecords = rec;
        } catch (Throwable t) {
            broken = true;
            org.slf4j.LoggerFactory.getLogger("musicphysics").error("Music Physics updater disabled after error", t);
        }
    }
}
