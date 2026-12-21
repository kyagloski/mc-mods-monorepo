# Music Physics

**NeoForge 1.21.1 · client-only · add-on for [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered) 1.5.x**

Sound Physics Remastered deliberately skips background music because music has no position in the world. This add-on treats the music as if it plays from your head, so it picks up the reverb of your surroundings: caves echo, rooms sound tight, open fields stay dry. In caves it adds distance, extra reverb and tape-style detune, plus a "corrupted" sound deep underground. **On the surface the music sounds normal.**

## Features

### Reverb
| Option | Default | |
|---|---|---|
| Apply Sound Physics to Music | on | Master toggle |
| Effects Only In Caves | on | Distance, Reverb Amount and Minimum Reverb only apply in caves and fade in/out smoothly. On the surface you only get the real reverb Sound Physics measures. |
| Update Interval (ticks) | 30 | How often the music's environment is re-evaluated while a song plays |
| Distance | 1.0 (0 – 3) | Makes the music sound further away: quieter, more muffled, more reverb |
| Reverb Amount | 4.0 (0 – 4) | Multiplier on the reverb Sound Physics measures |
| Minimum Reverb | 0.24 | Reverb the music always has, even outdoors |
| Reverb Size | `CAVERN` | `ROOM`, `HALL`, `CATHEDRAL`, `CAVERN`, `ABYSS` |

### Detune / tape warble
| Option | Default | |
|---|---|---|
| Only In Caves | on | Only detune while Sound Physics measures cave-like reverb (fades in/out) |
| Cave Reverb Threshold | 0.25 | How enclosed a space must be to count as a cave (shared by both "only in caves" options) |
| Detune Below Y Level | 60 | Detune only below this height: fades in here, full 16 blocks lower. Combines with Only In Caves. `320` = no height limit |
| Detune Chance | 0.6 | Chance a song is detuned |
| Detune Amount | 0.1 | Max pitch/speed change (0.1 = 10 %) |
| Detune Direction | `SLOWER` | `SLOWER`, `FASTER`, `BOTH` |
| Tape Warble | 0.01 | Slow pitch drift during the song |
| Warble Speed | 0.25 | Drift speed in cycles per second |

### Deep corruption
Below a Y level and in the Deep Dark, music becomes slowed, warbling, muffled and run through an OpenAL effect.

| Option | Default | |
|---|---|---|
| Enabled | on | |
| Below Y Level | -50 | Fades in over 16 blocks below this level |
| Always In Deep Dark | on | |
| Strength | 0.7 | |
| Effect | `RING_MODULATOR` | `RING_MODULATOR`, `FLANGER`, `ECHO`, `DISTORTION`, `NONE` |
| Slowdown | 0.06 | Pitch/speed drop at full corruption |

### Jukeboxes
Music discs played by jukeboxes and by the Sophisticated Backpacks jukebox upgrade. Sound Physics itself gives them no reverb unless its `update_moving_sounds` option is on.

| Option | Default | |
|---|---|---|
| Apply Sound Physics to Jukeboxes | on | Sound Physics reverb for jukebox songs, re-evaluated every Update Interval. A disc playing from your own backpack is heard from your head, like music |
| Detune / Tape Warble | on | Uses the Detune settings; Only In Caves uses the reverb measured at the jukebox |
| Deep Corruption | on | Corrupts jukebox songs while you are deep underground or in the Deep Dark |

Only streamed sounds in the Records category count as songs, so note blocks are left alone. Distance, Reverb Amount and Minimum Reverb only shape background music; jukeboxes get the real reverb Sound Physics measures.

All options are in the in-game config screen (*Mods → Music Physics → Config*) or `config/musicphysics-client.toml`, and apply live.

## How it works

- A mixin on `SoundPhysics.processSound` re-runs the evaluation for music from the camera position, then resets the listener-relative source back to `(0,0,0)`.
- A mixin on `SoundPhysics.setEnvironment` reshapes the reverb send gains and the direct filter for music only.
- "In a cave" is a smoothed 0–1 value derived from the strongest reverb send Sound Physics computes for the music (before any shaping), compared against Cave Reverb Threshold.
- A client tick handler re-evaluates playing music periodically and drives pitch (detune, warble, corruption dips).
- Corruption uses its own OpenAL EFX effect slot on aux send 3 (the slot Sound Physics uses for its shortest reverb) while active; Sound Physics gets it back on its next evaluation. If the audio device has fewer than 4 aux sends, only the pitch and muffling parts are used.

- Jukebox songs: the `processSound` mixin evaluates them itself and a redirect hides Sound Physics' "Records are skipped unless update_moving_sounds" check during that call. A song at `(0,0,0)` (listener-relative, e.g. your own backpack) is evaluated from the camera like music. Vanilla re-sends the pitch of tickable sounds every tick, so the detuned pitch is re-applied each tick for those.

## Build

```sh
./gradlew :neoforge:music-physics:build
```

## License

MIT
