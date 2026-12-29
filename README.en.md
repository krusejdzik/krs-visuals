<div align="center">

<img src="assets/icon.svg" width="96" height="96" alt="">

# KRS Visuals

**Wings, vehicles, living skies and combat effects in Minecraft. The game server knows nothing about them.**

[![Release](https://img.shields.io/github/v/release/krusejdzik/krs-visuals?label=release&color=8b5cf6)](https://github.com/krusejdzik/krs-visuals/releases/latest)
[![CI](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml)
[![CodeQL](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml)
[![License](https://img.shields.io/github/license/krusejdzik/krs-visuals?label=license)](LICENSE)

[Polski](README.md) · **English**

[Download on Discord](https://dc.krusejd.pl) · [Website](https://krusejd.pl) · [Guide](docs/guide.md) · [Changelog](CHANGELOG.md)

<img src="docs/img/start.jpg" alt="Start screen: the character on an island under an aurora">

</div>

A **Fabric** mod for **Minecraft 1.21.11**. Purely cosmetic: it does not fight, move your character or send its own packets to the server. All the code is here, and GitHub builds the downloadable files from it, not a private computer.

## What it does

The panel has **60 effects** in four categories. They are all listed below, with the names used in the game.

<details>
<summary><strong>Player — 15 effects</strong></summary>

| Effect | What it does |
|---|---|
| **Jump circles** | Draws one or two rings of light when you jump and land, with an optional energy wall and a radius of 0.5 to 4 blocks. |
| **Trails** | Leaves one of 13 trails behind you: light lines, sparks, fire, lightning, crystals, clouds and more. |
| **Hats** | Provides 14 block models and 10 laser hats. |
| **Wings** | Has 22 built-in model pairs and 10 laser pairs, 2 flap animations and support for your own wings from PNG files. |
| **Halo** | Shows one of 10 laser halos or one of 8 block models above your head. |
| **Aura** | Surrounds the character with one of 10 laser auras or one of 8 models, including petals, ores, music notes and souls. |
| **Cape** | Replaces the cape with one of 13 animated designs, using your own colors or the theme colors. |
| **Custom skin** | Loads 64×64 and 64×32 PNG skins, has 3 arm options and supports friends' skins from a folder and Ely.by. |
| **Emotes** | Opens a wheel with 32 emotes in four categories of eight and your own page of eight favorites. |
| **Your body** | Shows your torso, legs and armor in first person, also in boats and on horses, with an eye distance setting of 0.15 to 0.50 blocks. |
| **Enchantment glint** | Changes the glint color and strength and provides 3 patterns: as in the game, soft silk and tiny stars. |
| **Companion** | Gives you one of 16 pets with tricks and sleep behavior; in first person it can appear when called, when you stand still or always. |
| **Footprints** | Leaves natural or glowing prints on 5 ground types: sand, earth, grass, clay and snow. |
| **Vehicle** | Has 12 selectable vehicles plus a jet ski, hang glider and jet pack, 6 paint jobs and 3–13 tricks depending on the model. |
| **Players' effects** | Players with KRS Visuals see each other's wings, hats, halos, auras, capes, companions, vehicles, emotes and fatalities. On from the start, one switch turns it off; nothing is sent to the game server ([what is sent](SECURITY.md#efekty-graczy)). |

</details>

<details>
<summary><strong>Hits — 11 effects</strong></summary>

| Effect | What it does |
|---|---|
| **Target marker** | Marks the creature you hit or look at with one of 13 laser markers or one of 5 models above it. |
| **Hit effect** | Shows one of 9 laser effects or one of 6 models where your hit lands, with a stronger version for critical hits. |
| **Hit color** | Changes the hit flash color and offers 5 styles: steady, fading, white flash, pulse and rainbow. |
| **Defeat effect** | After you defeat a player, plays one of 7 laser effects or one of 4 models, such as dissolving into pixels, a soul or a gravestone. |
| **Fatality** | Has 24 short scenes at the defeated player's position, random or selected, for your own kills or all kills within 64 blocks. |
| **Sword trail** | Draws one of 8 trails behind the blade and works with weapons alone or tools too, in first and third person. |
| **Crystals** | Gives end crystals a new look: 9 laser and 10 blocky models, with size, spin, floating, small crystals around and light on the ground. The explosion has 11 versions of its own; only the picture changes. |
| **Totems** | Shows the totem with your skin or any player's skin after you type their name, 8 blocky models and 6 of light. After use, its own particles fly and one of 8 effects plays, such as a soul, a golden shell, a ring of totems and a phoenix; you also see them on other players. |
| **Totem counter** | Shows how many totems you carry beside the hotbar, and a clear warning on screen after the last one. |
| **Shield color** | Your shield turns red while an axe has blocked it and flashes green when it works again; the colors are yours to choose, and it works on a shield with a banner. |
| **Clear view** | Less smoke and dust from explosions, a smaller totem flying over the screen (or at the bottom, in the corner or hidden), a shield held lower and no swirls from your own potions. |

</details>

<details>
<summary><strong>World — 14 effects</strong></summary>

| Effect | What it does |
|---|---|
| **Glow motes** | Adds 10 to 300 particles in 4 kinds: glow, fireflies, snow or petals. |
| **Block outline** | Replaces the targeted block's outline with 3 looks: a glowing outline, fill or both, moving smoothly between blocks. |
| **Place animation** | Animates the placed block's model in 14 ways, including fading, assembling, scanning and a jelly wave. |
| **Living sky** | Has 8 animated night skies and 8 day skies with smooth transitions; Regular keeps the game's daytime sky. |
| **Living grass** | Moves grass, flowers and crops in the wind, differently in each weather, and adds blades on grass blocks. |
| **Rain** | Draws realistic drops, puddles with reflections and ripples, with 3 quality modes: Automatic, Full and Light. |
| **Snow** | Adds individual flakes in the wind and a white layer that grows on the ground, stairs and leaves for about 40 seconds, then melts over about 90 seconds. |
| **Fog** | Colors and thickens the game's fog and adds ground mist 1 to 8 blocks high, never making the vanilla fog thinner. |
| **Gray world** | Removes color beyond an adjustable area of 2 to 48 blocks around you, with a soft or glowing edge. |
| **Full brightness** | Smoothly raises brightness beyond the game's slider, with gamma from 1 to 16. |
| **3D lyrics** | Draws words from blocks with 2 motion modes, 6 placement options and 5 letter styles, timing syllables and spelled words to the beat. |
| **Ambience** | Sets your local time of day from 0 to 24000 and optionally clear weather, only for you. |
| **Music pulse** | Has 5 independent toggles for pulsing the sky, aura and halo, wings, companion and ground rings with the bass. |
| **Live edit** | Combines 6 dance styles with music-driven camera, lighting and picture effects, with at most 2 flashes per second and a return to normal play when you move. |

</details>

<details>
<summary><strong>Screen — 20 effects</strong></summary>

| Effect | What it does |
|---|---|
| **Theme** | Combines 3 panel and effect color styles with 4 panel layouts, side selection, background blur and the live character preview. |
| **Swing animation** | Replaces the hand swing with one of 16 animations, with separate movement for an item and an empty hand. |
| **Game menu** | Replaces 4 screens: title, servers, worlds and options; adds 8 menu skies, transitions and a joining animation. |
| **Crosshair** | Has 14 shapes, 24 ready patterns, a 15×15 grid, 24 slots for your own and codes for sharing crosshairs. |
| **Zoom** | Holds a magnification of 1.5× to 10×, lets the wheel increase it up to 50× and can slow the mouse. |
| **Hotbar** | Draws 9 slots in one of 5 looks, with a sliding selection, slot numbers and a larger selected item. |
| **Inventory windows** | Backpack, chests, furnaces, anvil, trading and every other window with items in 9 looks, or matching the hotbar, with a sliding highlight, smooth opening and an optional blurred world. |
| **Keystrokes** | Shows 7 held inputs: WASD, Space and both mouse buttons, in one of 4 screen corners. |
| **Info panel** | Has 5 optional rows: FPS, ping, clock, coordinates and movement speed. |
| **Now playing** | Shows the cover, title, artist and progress of the song your computer is playing, with 3 buttons: back, pause and next. |
| **Compass** | Shows the 4 cardinal directions on a sliding strip with 15° ticks and an optional degree readout. |
| **Armor status** | Shows 4 armor pieces and the held item, their durability and short enchantment names, vertically or horizontally. |
| **Potion timers** | Shows active effects and their remaining time, with a red warning below 10 seconds. |
| **Low fire** | Lowers the flames on the screen to a chosen height of 20 to 100 percent without removing them completely. |
| **Motion blur** | Blurs the picture according to camera movement with adjustable strength from 0.1 to 1, independently of the frame rate. |
| **Hand position** | Provides 7 sliders: translation and rotation on three axes plus scale for the first-person hand. |
| **Visible arm** | In first person, shows the arm that holds your sword, totem and other items and moves with every swing animation. |
| **Chat position** | Moves and scales the chat anywhere on the screen; links and tooltips keep working. |
| **Skip packs** | Declines server resource packs without asking. A required pack is loaded, but your textures stay on top. |
| **Live mode** | For streams: hides your coordinates, shows another text in place of your nick and covers passwords typed in the chat. Only on your screen. |

</details>

### Beyond the effect list

| Feature | What it offers |
|---|---|
| **Panel and preview** | List on the left, settings on the right and, between them, a live character that shows the open effect and every setting change. |
| **Presets and screen layout** | Three ready presets of effects, four of your own, undo for every change, plus an editor for dragging and scaling screen elements. |
| **Music player** | Plays your own MP3, M4A, AAC, FLAC, WAV and WMA files, reads their tags and covers, and also controls music from YouTube Music or Spotify without signing in. |
| **Crosshair editor** | Combines ready patterns, your saved crosshairs and grid drawing; Copy code and Paste transfer a design between players. |
| **Your own files** | The skin window accepts dragged files and downloads a skin by username, while wings from `config/krsvisuals-skrzydla/` appear at the end of the model list. |
| **Menus and joining** | A title screen with your character, server and world cards, every game option and a joining flight that ends with the world opening in a circle, without making joining take longer. |

<img src="docs/img/skrzydla.jpg" alt="Three of the many pairs of wings">

| | |
|---|---|
| <img src="docs/img/kolo.jpg" alt="The emote wheel"> | <img src="docs/img/emotki.jpg" alt="Eighteen of the thirty-two emotes"> |
| <img src="docs/img/niebo-noc.jpg" alt="A sky with a black hole"> | <img src="docs/img/niebo-dzien.jpg" alt="A daytime sky with a rainbow"> |
| <img src="docs/img/garaz.jpg" alt="A car driving out of the garage"> | <img src="docs/img/triki.jpg" alt="A car trick"> |
| <img src="docs/img/snieg.jpg" alt="Snow on the ground and trees"> | <img src="docs/img/deszcz.jpg" alt="Rain and puddles"> |
| <img src="docs/img/szary-swiat.jpg" alt="A gray world with color around the player"> | <img src="docs/img/panel.jpg" alt="The settings panel with the character preview"> |
| <img src="docs/img/pasek.jpg" alt="The five hotbar looks"> | <img src="docs/img/cialo.jpg" alt="Your first-person body on a horse and in a boat"> |

<img src="docs/img/edit.jpg" alt="Live edit: character dancing, camera and lights following the music">

<img src="docs/img/fatality.jpg" alt="Three fatality scenes">

<details>
<summary><strong>More pictures</strong></summary>

<img src="docs/img/czapki.jpg" alt="Block hats and hats of light">

<img src="docs/img/aureole.jpg" alt="Halos">

<img src="docs/img/towarzysze.jpg" alt="Companions">

<img src="docs/img/slady.jpg" alt="Footprints on sand, snow and earth">

<img src="docs/img/lot.jpg" alt="Jet ski, hang glider and jet pack">

<img src="docs/img/miecz.jpg" alt="Sword trails">

<img src="docs/img/trafienia.jpg" alt="Hit effects">

| | |
|---|---|
| <img src="docs/img/aury.jpg" alt="Eight auras"> | <img src="docs/img/peleryny.jpg" alt="Four capes"> |
| <img src="docs/img/smugi.jpg" alt="Trails behind a running character"> | <img src="docs/img/pojazdy.jpg" alt="Eight vehicles"> |
| <img src="docs/img/cele.jpg" alt="Target markers"> | <img src="docs/img/stawianie.jpg" alt="Block placing animations"> |
| <img src="docs/img/mgla.jpg" alt="Ground mist"> | <img src="docs/img/tekst.jpg" alt="Lyrics made of blocks in the sky"> |
| <img src="docs/img/odtwarzacz.jpg" alt="The music player"> | <img src="docs/img/celowniki.jpg" alt="Choosing a crosshair"> |
| <img src="docs/img/serwery.jpg" alt="The server list"> | <img src="docs/img/laczenie.jpg" alt="The animation of joining a server"> |

</details>

## Default keys

| Key | Action |
|---|---|
| **Right Shift** | Opens and closes the KRS Visuals panel. |
| **K** | Opens the music player. |
| **B** | Calls or sends away the companion. |
| **J** | Gets on or off the vehicle. |
| **U** | Opens the emote wheel; hold, point and release. |
| **C** | Holds zoom while that effect is enabled. |
| **Ctrl+F** | Moves to search in the panel. |
| **Esc** | Closes the panel or screen layout editor. |

Change the global shortcuts in *Options → Controls* and the zoom key in that effect's settings.

## Languages

The panel, effects and mod menus work in Polish and American English. Choose the language in the installer or with the globe button in the panel; the change is immediate. Without a choice, the mod uses Polish on a Polish-language computer and English otherwise.

## Installation

You need a purchased copy of Minecraft: Java Edition. Download the files on [Discord](https://dc.krusejd.pl), in the `pobierz-moda` channel (visible after you accept the rules).

| You play through | Download | Next step |
|---|---|---|
| **the regular Minecraft Launcher** (Windows) | `KRS-Visuals.exe` | Click **Install**. KRS Visuals appears in the list next to the Play button. |
| **the regular Minecraft Launcher** (Mac) | `KRS-Visuals-Mac.zip` | Unpack it and open “KRS Visuals”. Your Mac will block a program without a paid Apple signature: *System Settings → Privacy & Security → Open Anyway*. |
| the regular Minecraft Launcher, without the installer | `KRS-Visuals-X.Y.Z-wersja.zip` | Extract it to `.minecraft/versions`, then follow `README.txt`. |
| **Modrinth App**, Prism Launcher | `KRS-Visuals-X.Y.Z.mrpack` | Open the file. |
| your own mod set | `krs-visuals-X.Y.Z.jar` | Put it in `mods` together with [Fabric API](https://modrinth.com/mod/fabric-api). You need [Fabric Loader](https://fabricmc.net/use/installer/) 0.17.3 or newer for 1.21.11. |

The first four include Fabric API, performance mods ([Sodium](https://modrinth.com/mod/sodium), [Lithium](https://modrinth.com/mod/lithium), [FerriteCore](https://modrinth.com/mod/ferrite-core), [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast)) and the voice chat mod [Simple Voice Chat](https://modrinth.com/mod/simple-voice-chat) (by henkelmax), while the launcher downloads Fabric and the game itself. The installer does not have a paid signature, so Windows may show “Unknown publisher”: *More info → Run anyway*. [What it does exactly](SECURITY.md#instalator).

In the game, press **Right Shift**. The [guide](docs/guide.md) describes the rest.

### Updates

After the game starts, the mod checks for a newer version and shows it on the start screen together with the list of changes. If you installed it with `KRS-Visuals.exe` or the ZIP, it downloads the new version in the background and installs it when you close the game. In the Modrinth App, or with a single file in `mods`, you click "Update" and the rest happens by itself. Your settings stay. Change this in *Screen → Theme → Updates*.

**Voice chat** works on servers that have Simple Voice Chat and in worlds opened to LAN. Press **V** to choose your microphone. You can switch it off in the installer, or delete `mods/voicechat.jar` from the ready-made folder.

**Memory:** if your computer has at least 12 GB, the installer gives the game 4 GB. Change it in the launcher: *Installations → KRS Visuals → More options → JVM arguments*.

**Even smoother** with many mobs and chests: [EntityCulling](https://modrinth.com/mod/entityculling). The `.mrpack` downloads it from Modrinth. For the installer or ZIP version, add it to the `mods` folder yourself, because its author does not allow including the file.

The mod works with Sodium. Music features work on Windows and macOS; the dance and the effects that follow the bass work only on Windows. If something does not work, please [report it](https://github.com/krusejdzik/krs-visuals/issues).

New features before a release are in the [nightly](https://github.com/krusejdzik/krs-visuals/releases/tag/nightly) version. It is built automatically and may contain bugs.

## Why you can trust it

- **The code is open.** Every release is built from a tagged commit on GitHub's servers and has a signed provenance attestation.
- **You can check the file yourself.** The [release](https://github.com/krusejdzik/krs-visuals/releases/latest) includes a SHA-256 checksum (a file from Discord must have the same one), and `gh attestation verify krs-visuals-X.Y.Z.jar --repo krusejdzik/krs-visuals` confirms that nobody replaced the file.
- **No telemetry or ads.** The mod does not read passwords, tokens or account files.
- **Updates are signed.** The mod installs a new version only when it is signed with the author's key, which is not on GitHub. [How it works](SECURITY.md#aktualizacje) (in Polish).
- **It connects to the internet for only four things**: a new version of the mod, song lyrics, skins and players' effects, which let other players with the mod see what you wear. You can turn each of them off. [Full list of addresses](SECURITY.md#internet).
- **A test enforces these promises.** A new address in the code or sending packets stops the build.

Download only from our [Discord](https://dc.krusejd.pl) or from this repository.

### Can I get banned?

The mod gives no combat advantage, and it sends no packets of its own to the server. The rules of the server decide what is allowed, though, so check them. The two features to ask about most often are **Full brightness** and **Zoom**, both off by default.

## Building

You need JDK 21 or newer.

```sh
git clone https://github.com/krusejdzik/krs-visuals.git
cd krs-visuals
./gradlew build
```

The mod file is `build/libs/krs-visuals-X.Y.Z.jar`. How to work with the code: [CONTRIBUTING.md](CONTRIBUTING.md). How releases are made: [docs/wydawanie.md](docs/wydawanie.md). Version data for websites: [docs/api.md](docs/api.md).

## License

[Apache 2.0](LICENSE). The Poppins font: SIL OFL 1.1 ([NOTICE](NOTICE)).

This is not an official Minecraft product. It is not approved by or associated with Mojang or Microsoft.
