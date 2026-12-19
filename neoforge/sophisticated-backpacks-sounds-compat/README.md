# Sophisticated Backpacks × Sounds Compat

**NeoForge 1.21.1 · client-only · requires [Sounds](https://modrinth.com/mod/sound) and [Sophisticated Core](https://modrinth.com/mod/sophisticated-core)**

The Sounds mod plays item click / drag sounds by hooking `AbstractContainerMenu.doClick` and `AbstractContainerScreen.mouseDragged`. Sophisticated Core (used by Sophisticated Backpacks and Sophisticated Storage) overrides both methods without calling the originals, so those sounds never play in backpack / storage screens.

This mod hooks Sophisticated Core's own versions and plays the Sounds effects with the same logic Sounds uses:

- item pickup / place click
- shift-click (quick move)
- number-key hotbar swap
- middle-click copy (creative)
- drag-to-distribute

It reads Sounds' own config, so volume and toggles you set in Sounds apply here too. Open/close sounds already worked and are left to Sounds.

No config. If anything throws, the compat layer disables itself and logs an error instead of crashing.

## Build

```sh
./gradlew :neoforge:sophisticated-backpacks-sounds-compat:build
```

## License

MIT
