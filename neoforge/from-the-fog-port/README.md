# From The Fog: NeoForge 1.21.1 port

**NeoForge 1.21.1 · unofficial port of [From The Fog](https://modrinth.com/mod/from-the-fog) 1.9.4 by [Lunar Eclipse Studios](https://lunareclipse.studio) (CC BY-NC-SA 4.0)**

From The Fog brings Herobrine into the game. Its official 1.21–1.21.1 release (v1.9.4) only supports Forge and Fabric; official NeoForge builds start at 1.21.2. This project makes that 1.21.1 release load on NeoForge.

This is **not** an original mod and is **not supported by Lunar Eclipse Studios**. Please don't report problems with this port to them; use this repository's issues instead. All credit for From The Fog goes to its authors.

## What the port changes

The mod is a data pack plus a resource pack. All of its content is unchanged. The port adds:

| File | What it does |
|---|---|
| `META-INF/neoforge.mods.toml` | NeoForge mod metadata (the original jar only has Forge's `mods.toml`). |
| `com/chaos/ftfport/FtfPort.java` | Lets the singleplayer or LAN host use the pack's own settings menu without cheats. Only the pack's config functions (`fromthefog:admin/config`, `fromthefog:admin/default_config`, `watching:config/...`) get this; on servers they still need op, as in the original. |
| `com/chaos/ftfport/FtfPortClient.java` | Makes the **Config** button in the Mods list open the From The Fog settings menu in chat. On the title screen it explains that settings are per world. |

## Configuring

- In a world: *Mods → From The Fog → Config*, or type `/function fromthefog:admin/config`.
- The settings are stored per world.

## Build

The official jar is downloaded from Modrinth during the build and merged with the files above; none of the pack content is stored in this repository.

```sh
./gradlew :neoforge:from-the-fog-port:build
```

Output: `From-The-Fog-1.21.1-1.9.4-neoforge.2.jar`. Use it **instead of** any other From The Fog jar.

## Known issues (upstream)

- The log shows `Failed to load function watching:check` on startup. That file in the original pack contains only `check lol`; nothing uses it, so it's harmless.

## License

[CC BY-NC-SA 4.0](LICENSE.md), the same as From The Fog. This folder (including the port code) is shared under the same license: credit Lunar Eclipse Studios, no commercial use, and adaptations must use the same license.
