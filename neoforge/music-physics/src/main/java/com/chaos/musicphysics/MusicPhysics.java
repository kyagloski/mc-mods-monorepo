package com.chaos.musicphysics;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = MusicPhysics.ID, dist = Dist.CLIENT)
public final class MusicPhysics {
    public static final String ID = "musicphysics";

    static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.IntValue UPDATE_TICKS;
    public static final ModConfigSpec.BooleanValue EFFECTS_ONLY_IN_CAVES;
    public static final ModConfigSpec.DoubleValue DISTANCE;
    public static final ModConfigSpec.DoubleValue REVERB_AMOUNT;
    public static final ModConfigSpec.DoubleValue MIN_REVERB;
    public static final ModConfigSpec.EnumValue<ReverbSize> REVERB_SIZE;

    public static final ModConfigSpec.DoubleValue DETUNE_CHANCE;
    public static final ModConfigSpec.DoubleValue DETUNE_AMOUNT;
    public static final ModConfigSpec.EnumValue<DetuneDirection> DETUNE_DIRECTION;
    public static final ModConfigSpec.DoubleValue WOBBLE_AMOUNT;
    public static final ModConfigSpec.DoubleValue WOBBLE_SPEED;
    public static final ModConfigSpec.BooleanValue ONLY_IN_CAVES;
    public static final ModConfigSpec.DoubleValue CAVE_THRESHOLD;
    public static final ModConfigSpec.IntValue DETUNE_BELOW_Y;

    public static final ModConfigSpec.BooleanValue CORRUPT_ENABLED;
    public static final ModConfigSpec.IntValue CORRUPT_BELOW_Y;
    public static final ModConfigSpec.BooleanValue CORRUPT_DEEP_DARK;
    public static final ModConfigSpec.DoubleValue CORRUPT_STRENGTH;
    public static final ModConfigSpec.EnumValue<Corruption.Effect> CORRUPT_EFFECT;
    public static final ModConfigSpec.DoubleValue CORRUPT_SLOWDOWN;

    public static final ModConfigSpec.BooleanValue JUKEBOX_ENABLED;
    public static final ModConfigSpec.BooleanValue JUKEBOX_DETUNE;
    public static final ModConfigSpec.BooleanValue JUKEBOX_CORRUPTION;

    public enum DetuneDirection { SLOWER, FASTER, BOTH }

    public enum ReverbSize {
        ROOM(1.0f, 0.6f, 0.15f, 0.0f),
        HALL(0.4f, 1.0f, 0.7f, 0.2f),
        CATHEDRAL(0.2f, 0.5f, 1.0f, 0.8f),
        CAVERN(0.15f, 0.4f, 0.9f, 1.2f),
        ABYSS(0.05f, 0.25f, 0.8f, 1.6f);
        public final float[] weights;
        ReverbSize(float... w) { weights = w; }
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Apply Sound Physics Remastered reverb/echo to background music",
                        "(music is treated as if it plays from your head, so it picks up the reverb of your surroundings)")
                .define("affectMusic", true);
        UPDATE_TICKS = b.comment("How often (in ticks, 20 = 1 second) the music's reverb is re-evaluated while a song plays")
                .defineInRange("updateIntervalTicks", 30, 5, 1200);
        EFFECTS_ONLY_IN_CAVES = b.comment("Distance, Reverb Amount and Minimum Reverb only apply in caves (fade in/out smoothly);",
                        "on the surface the music sounds normal apart from the real reverb Sound Physics measures.",
                        "Cave detection uses 'caveReverbThreshold' in the detune section")
                .define("effectsOnlyInCaves", true);
        DISTANCE = b.comment("How far away the music sounds. 0 = right next to you, 1 = very distant, 3 = barely-there echo from far away",
                        "(quieter, more muffled direct sound and a bit more reverb)")
                .defineInRange("distance", 1.0, 0.0, 3.0);
        REVERB_AMOUNT = b.comment("Multiplier for the reverb Sound Physics calculates from your surroundings. 1 = normal")
                .defineInRange("reverbAmount", 4.0, 0.0, 4.0);
        MIN_REVERB = b.comment("Reverb the music always has, even outdoors where Sound Physics would add none. 0 = off")
                .defineInRange("minimumReverb", 0.24, 0.0, 1.0);
        REVERB_SIZE = b.comment("Character of the minimum reverb: ROOM = short, HALL = medium, CATHEDRAL = long tail,",
                        "CAVERN = longer and boomier, ABYSS = almost all long tail, very little early echo")
                .defineEnum("reverbSize", ReverbSize.CAVERN);
        b.push("detune");
        ONLY_IN_CAVES = b.comment("Only detune/warble while Sound Physics is applying cave-like reverb (fades in/out smoothly).",
                        "Uses the reverb Sound Physics measures from your surroundings, not the Minimum Reverb / Reverb Amount settings.",
                        "Needs 'Apply Sound Physics to Music' to be on")
                .define("onlyInCaves", true);
        CAVE_THRESHOLD = b.comment("How much measured reverb counts as 'in a cave' (used by 'onlyInCaves' and 'effectsOnlyInCaves').",
                        "Lower = triggers in smaller/less enclosed spaces")
                .defineInRange("caveReverbThreshold", 0.25, 0.0, 1.0);
        DETUNE_BELOW_Y = b.comment("Detune / warble only below this Y level: starts fading in here and is full 16 blocks lower.",
                        "Works together with 'onlyInCaves' (both must apply). 320 = no height limit")
                .defineInRange("detuneBelowY", 60, -64, 320);
        DETUNE_CHANCE = b.comment("Chance (0-1) that a song plays detuned. Pitch and speed change together, like a tape or record",
                        "0 = never, 1 = every song")
                .defineInRange("detuneChance", 0.6, 0.0, 1.0);
        DETUNE_AMOUNT = b.comment("Maximum pitch/speed change for a detuned song. 0.04 = up to 4% (about 2/3 of a semitone)")
                .defineInRange("detuneAmount", 0.1, 0.0, 0.2);
        DETUNE_DIRECTION = b.comment("SLOWER = detuned songs play lower/slower, FASTER = higher/faster, BOTH = either")
                .defineEnum("detuneDirection", DetuneDirection.SLOWER);
        WOBBLE_AMOUNT = b.comment("Tape warble: pitch slowly drifts up and down while the song plays. 0 = off, 0.01 = subtle, 0.03 = warped")
                .defineInRange("wobbleAmount", 0.01, 0.0, 0.1);
        WOBBLE_SPEED = b.comment("How fast the warble drifts, in cycles per second")
                .defineInRange("wobbleSpeed", 0.25, 0.02, 3.0);
        b.pop();
        b.push("corruption");
        CORRUPT_ENABLED = b.comment("Make music sound corrupted deep underground and in the Deep Dark (fades in/out smoothly)")
                .define("enabled", true);
        CORRUPT_BELOW_Y = b.comment("Corruption starts fading in below this Y level and is full 16 blocks lower (world bottom is -64)")
                .defineInRange("belowY", -50, -64, 320);
        CORRUPT_DEEP_DARK = b.comment("Always fully corrupted inside the Deep Dark biome, regardless of Y level")
                .define("inDeepDark", true);
        CORRUPT_STRENGTH = b.comment("Overall strength of the corruption. 0 = none, 1 = maximum")
                .defineInRange("strength", 0.7, 0.0, 1.0);
        CORRUPT_EFFECT = b.comment("Sound effect layered onto the music:",
                        "RING_MODULATOR = metallic, broken-radio growl; FLANGER = warping, swirling; ECHO = ghostly repeats;",
                        "DISTORTION = crunchy and blown-out; NONE = only the slowdown / warble / muffling")
                .defineEnum("effect", Corruption.Effect.RING_MODULATOR);
        CORRUPT_SLOWDOWN = b.comment("How much slower and lower the music plays at full corruption. 0.06 = 6% (about a semitone)")
                .defineInRange("slowdown", 0.06, 0.0, 0.3);
        b.pop();
        b.push("jukebox");
        JUKEBOX_ENABLED = b.comment("Apply Sound Physics reverb to music discs played by jukeboxes and the Sophisticated Backpacks",
                        "jukebox upgrade, re-evaluated every 'updateIntervalTicks'. Sound Physics itself skips them unless its",
                        "'update_moving_sounds' option is on. A disc playing from your own backpack is heard from your head, like music.",
                        "Note blocks are not affected")
                .define("affectJukeboxes", true);
        JUKEBOX_DETUNE = b.comment("Also apply detune / tape warble to jukebox songs (same settings as music;",
                        "'onlyInCaves' uses the reverb measured at the jukebox)")
                .define("applyDetune", true);
        JUKEBOX_CORRUPTION = b.comment("Also apply the deep corruption to jukebox songs while you are deep underground or in the Deep Dark")
                .define("applyCorruption", true);
        b.pop();
        SPEC = b.build();
    }

    public MusicPhysics(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.register(this);
    }

    private int ticks;

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        MusicUpdater.tickPitch();
        if (++ticks < MusicUpdater.interval()) return;
        ticks = 0;
        MusicUpdater.tick();
    }
}
