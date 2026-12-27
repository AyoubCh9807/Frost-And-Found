<div align="center">

# Snowment

<img src="src/main/resources/banner.png" alt="Snowment banner" width="50%">

**Record a moment in a snow globe and replay it as a ghostly echo.**

[Download](#download) • [About](#about) • [Features](#features) • [Crafting](#crafting) • [Drops](#mining-and-drops) • [Installation](#installation) • [Building](#building-from-source) • [Credits](#credits)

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

![A recorded memory being replayed](screenshots/replay.gif)

## Features

### Recording and playback

Press **Record**, wait for the 3-second countdown and you have 10 seconds. Your movement, held items and block changes are all captured. Play it back **once**, on a **loop** or in **ping-pong**, at different speeds (0.5x, 1x or 2x), and mirrored if you like. **Off** disables playback, **Stop** ends a recording or replay early, and **Clear** erases the saved memory.

### The menu

Right-click the globe with an empty hand to open it.

![The Snow Globe menu](screenshots/snow_globe_ui.png)

*Name your memory, set the size of the recording area, and switch between the Playback, Appearance and Safety tabs.*

### Ghost blocks and tints

Blocks you placed during a recording come back as see-through ghosts. Choose a **tint** and **opacity** to set how they look. You can also show or hide the player echo, the block changes and the look direction.

![The last frame of a replay with a blue tint](screenshots/snow_globe_last_replay_frame_blue_tint.jpg)

*The final frame of a replay, using the blue tint.*

### Area preview

Use **Preview Area** to see exactly what the globe will capture before you start. The width and height can be set up to 128 blocks.

![The recording area preview](screenshots/snow_globe_preview_area_bounds.jpg)

*The outline marks the recording boundaries and takes the tint colour you chose. Anything outside it isn't captured.*

### More

- **Redstone:** power the globe to start a replay. Removing power stops a loop or ping-pong replay.
- **Owner lock:** only the player who placed the globe can lock it. While locked, only the owner can change its settings or mine it, and nobody can record over or clear the memory until it is unlocked.

## Crafting

![Snow Globe crafting recipe](screenshots/crafting_recipe.png)

*Arrange the ingredients in a crafting table as shown to get one Snow Globe.*

## Mining and drops

| Tool used | Drop |
| --- | --- |
| Stone pickaxe or better | 1 amethyst shard and 1 gold ingot |
| Stone pickaxe or better with Silk Touch | The Snow Globe |
| Anything else | Nothing |

> **Warning:** a Snow Globe loses its recording when it is destroyed, even if you pick it up with Silk Touch.

> **Choose your spot wisely:** the owner lock stops other players from mining your globe, but TNT and other explosions can still destroy it.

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