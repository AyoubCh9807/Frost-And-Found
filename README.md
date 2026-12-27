<div align="center">

# Snowment

<img src="src/main/resources/banner.png" alt="Snowment banner" width="50%">

**Record a moment in a snow globe and replay it as a ghostly echo.**

[Download](#download) • [About](#about) • [Features](#features) • [Crafting](#crafting) • [Installation](#installation) • [Building](#building-from-source) • [Credits](#credits)

</div>

---

## Download

[Build the mod](#building-from-source), then grab the `.jar` from:

```
build/libs/
```

## About

Snowment is a winter mod about leaving memories behind. Place a Snow Globe, act out a short scene and save it. Later, you or a friend can press Play and watch an echo of you walk through it again, without changing anything in the real world.

![A Snow Globe placed in the world](screenshots/pretty_snow_globe.jpg)

*The Snow Globe: a glass dome on a layered base. Each globe keeps its own memory, saved with your world.*

## Features

### Recording and playback

Press **Record**, wait for the 3-second countdown and you have 10 seconds. Your movement, held items and block changes are all captured. Play it back **once**, on a **loop** or in **ping-pong**, at different speeds, and mirrored if you like.

### The menu

Right-click the globe with an empty hand to open it.

![The Snow Globe menu](screenshots/snow_globe_ui.png)

*Name your memory, set the size of the recording area, and switch between the Playback, Appearance and Safety tabs.*

### Ghost blocks and tints

Blocks you placed during a recording come back as see-through ghosts. Choose a **tint** and **opacity** to set how they look.

![The last frame of a replay with a blue tint](screenshots/snow_globe_last_replay_frame_blue_tint.jpg)

*The final frame of a replay, using the blue tint.*

### Area preview

Use **Preview Area** to see exactly what the globe will capture before you start.

![The recording area preview](screenshots/snow_globe_preview_area_bounds.jpg)

*The outline marks the recording boundaries and takes the tint colour you chose. Anything outside it isn't captured.*

### More

- **Redstone:** power the globe to start a replay
- **Owner lock:** protect your globe's memory and settings from others

## Crafting

![Snow Globe crafting recipe](screenshots/crafting_recipe.png)

*Arrange the ingredients in a crafting table as shown to get one Snow Globe.*

## Installation

1. Install [NeoForge](https://neoforged.net) for Minecraft 26.4.x.
2. Get the Snowment `.jar` from `build/libs/`.
3. Put it in your `mods` folder.
4. Launch the game with the NeoForge profile.

For multiplayer, install it on both the server and every client.

## Requirements

| Requirement | Version |
| --- | --- |
| Minecraft Java | 26.4.x |
| Mod loader | NeoForge |
| Java (for building) | JDK 25 |

## Building from source

From the project folder:

```powershell
.\gradlew.bat build
```

The jar appears in `build/libs`.

## Credits

Made by **Itercio**.
