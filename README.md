# ChaosHelper 1.2.3-RC

Fabric client mod for Minecraft **1.21 / 1.21.1 / 1.21.4 / 1.21.8 / 1.21.11**.

## What's new in 1.2.3-RC

- **GUI scaling everywhere** — two edge arrows (right-center = width, top-center =
  height, ~7px inside the wall) resize the ClickGUI / AutoBan / ActionLog panels
  proportionally; Ctrl+wheel scales uniformly. HUD widgets resize the same way:
  hover an element in chat and drag the edge arrows, or hold Ctrl and scroll.
- **HUD hover chrome** — hovering a HUD element in chat shows an accent outline,
  corner resize handles and a hint under the watermark
  ("Зажми ПКМ чтоб передвинуть, или СКМ чтобы скрыть").
- **HUD element scale** — every HUD widget can be uniformly scaled (0.4x–3x),
  position + scale persist in config.
- **BanFriend free-form reasons** — `! nick <причина>` from a `*wl2` player now
  issues `/mute` + `/ban` for 3 hours with the given reason (previously ignored).
- **AutoDetect ban format** — bans are sent as `/ban <user> 3часа 2.2`
  (was `3дня` with formatting codes in the reason).
- **Heads/HUD textures fix** — missing skin textures are no longer cached into the
  atlas, so player heads render correctly.
- Removed mentions of personalities from module descriptions.
- Version bumped to `1.2.3-RC` everywhere.

## Controls (HUD, chat open)

| Input | Action |
|---|---|
| Hover | highlight + edge resize arrows + hint |
| LMB | primary action / drag-move / edge-arrow resize |
| RMB | drag-move |
| MMB | hide/show element |
| Ctrl+wheel | resize hovered element |

## Build

```bash
cd chaos-helper-src-<version>
./gradlew build
# jar: build/libs/chaos-helper-1.2.3-RC-<version>.jar
```

Ready jars are in `release-1.2.3-RC/`.

## Local commands (in chat)

`*help` `*reset` `*banmods` `*debug` `*delay` `*timeout` `*check` `*bl` `*wl` `*wl2`

## Авторы

- @NecrowexDie
- @strawberryok5
- @net1x1377
- @NyabiEXT
- @devin
- @codex
- @gemini
