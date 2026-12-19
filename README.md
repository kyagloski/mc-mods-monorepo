# mc-mods-monorepo

Small Minecraft mods, compatibility patches and shader fixes I use in my own modpack, all in one place.

Every project lives in its own folder, grouped by platform, with its own README.

## Projects

### NeoForge 1.21.1

| Project | Type | What it does |
|---|---|---|
| [JEI Button Hider](neoforge/jei-button-hider) | Mod (client) | Hides JEI's config, bookmark and history buttons while the overlay is toggled off, or always (the search bar widens to fill the gap). |
| [Music Physics](neoforge/music-physics) | Add-on for Sound Physics Remastered (client) | Background music picks up Sound Physics reverb from your surroundings. In caves it adds distance, bigger reverb spaces and tape detune, plus a "corrupted" sound deep underground and in the Deep Dark. Normal on the surface. |
| [Sophisticated Backpacks × Sounds Compat](neoforge/sophisticated-backpacks-sounds-compat) | Compat mod (client) | Makes the Sounds mod's item click, shift-click, swap and drag sounds work inside Sophisticated Backpacks and Storage screens. |
| [From The Fog: NeoForge port](neoforge/from-the-fog-port) | Unofficial port of a CC BY-NC-SA mod | Makes [From The Fog](https://modrinth.com/mod/from-the-fog) 1.9.4 (Herobrine) by Lunar Eclipse Studios run on NeoForge 1.21.1, with a working Config button and its settings menu usable in singleplayer without cheats. |
| [Stack to Nearby Chests: Backpacks patch](neoforge/stack-to-nearby-chests-backpacks) | Patched build of an LGPL mod | Adds Sophisticated Backpacks support to [Stack to Nearby Chests](https://github.com/xiaocihua/stack-to-nearby-chests): placed backpacks count as containers, and a quick-stack button on backpack screens. |

### Shader packs (Iris)

| Project | Type | What it does |
|---|---|---|
| [Voxy AMD + Diagonal Light Fix](shaderpacks/voxy-amd-diagonal-light-fix) | Patch for Complementary Reimagined + Euphoria Patches | Fixes black/NaN Voxy LODs on AMD GPUs and colored blocklight cutting off along block diagonals. Shipped as a patch file, as the shader licenses require. |

## Repository layout

```
.
├── build.gradle / settings.gradle   shared Gradle build (ModDevGradle) for all NeoForge mods
├── neoforge/                        NeoForge 1.21.1 projects, one per folder
│   ├── jei-button-hider/
│   ├── music-physics/
│   ├── sophisticated-backpacks-sounds-compat/
│   ├── stack-to-nearby-chests-backpacks/
│   └── from-the-fog-port/
└── shaderpacks/                     shader patches (no shader code is redistributed)
    └── voxy-amd-diagonal-light-fix/
```

## Building

Requires JDK 21 (Gradle downloads everything else, including NeoForge and the other mods' jars needed at compile time).

```sh
./gradlew build                                   # every mod
./gradlew :neoforge:music-physics:build           # a single mod
```

Jars are written to each project's `build/libs/` and also collected in `build/libs/` at the repository root.

Other mods' APIs are compile-only dependencies pulled from Maven (JEI from BlameJared, everything else from the Modrinth Maven), so nothing third-party is checked in.

## Licenses

- My own mods (JEI Button Hider, Music Physics, Sophisticated Backpacks × Sounds Compat): **MIT**, see [`LICENSE`](LICENSE).
- Stack to Nearby Chests patch: **LGPL-3.0**, same as upstream (see its folder).
- From The Fog port: **CC BY-NC-SA 4.0**, same as upstream (see its folder).
- Shader patch: subject to the Complementary and Euphoria Patches licenses (included in its folder).
