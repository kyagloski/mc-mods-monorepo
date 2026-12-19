# JEI Button Hider

**NeoForge 1.21.1 · client-only · requires [JEI](https://modrinth.com/mod/jei) 19.x**

Hides JEI's **config**, **bookmark** and **lookup-history** buttons, either while the JEI ingredient overlay is toggled off (the `O` key by default) or all the time.

## Features

- Three modes (config option `hideButtons`):
  | Mode | Behaviour |
  |---|---|
  | `WHEN_OVERLAY_HIDDEN` *(default)* | Buttons disappear while the JEI overlay is toggled off. |
  | `ALWAYS` | Buttons are never shown, **and the search bar widens** to fill the space the config button used. |
  | `NEVER` | Normal JEI behaviour. |
- Hidden buttons are fully inert: no drawing, no tooltips, no mouse clicks. JEI's keyboard toggle keeps working.
- In-game config screen: *Mods → JEI Button Hider → Config* (or `config/jeibuttonhider-client.toml`).

After changing the mode, reopen your inventory so JEI rebuilds its layout.

## How it works

Mixins into JEI's `IconButton` (draw, tooltips, mouse-over, click input) filtered to the three button controllers, plus one into `IngredientListOverlayLayout$Layout.getSearchAndConfigAreas` that gives the config button's 20 px back to the search bar in `ALWAYS` mode.

## Build

From the repository root:

```sh
./gradlew :neoforge:jei-button-hider:build
```

Output: `neoforge/jei-button-hider/build/libs/`

## License

MIT
