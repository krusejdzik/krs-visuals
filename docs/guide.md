# KRS Visuals guide

[Polski](przewodnik.md) · **English**

[Back to README](../README.en.md)

## Controls

- **Right Shift** opens the menu; pressing it again closes it. Change the key in *Options → Controls*.
- Click an effect in the list on the left and its settings appear on the right. The circle beside its name turns it on and off without opening it.
- In an effect's settings, you can assign a **keybind** and **restore the default** values.
- **Presets**: three ready ones (Calm, Combat, Cinematic) turn effects on and off without touching their settings, and the entry below them brings back what you had before. You can also save four complete sets of your own.
- **Ctrl+Z** undoes a change made in the panel and **Ctrl+Y** redoes it, without a limit, also after a ready preset.
- **Arrow keys** move along the list of effects and **Enter** turns the selected one on.
- **Screen layout** lets you drag screen elements with the mouse; the wheel changes their size and right click restores their position.
- **K** opens the player, **J** calls the vehicle and **B** calls the companion.
- **U** (hold) opens the emote wheel.
- **C** (hold) zooms while that effect is enabled.
- **Ctrl+F** moves to search and **Esc** closes the panel.
- **The globe in the panel** switches between Polish and English immediately. You can also choose the language in the installer; without a choice, the computer's language decides.

## Effects

| Category | Effects |
|---|---|
| Player | Jump circles, Hats and Wings (each in a blocky Model version and a Laser version made of light), Trails in thirteen styles, Halo and Aura (each Laser or blocky Minecraft), Cape, Custom skin, Companion (sixteen pets with their own tricks), Footprints (different on sand, earth, grass, clay and snow; none on hard ground), Emotes, Enchantment glint, Your body, Vehicle |
| Hits | Target marker, Hit effect and Defeat effect (each laser or model, with bubbles also in Hit effect), Hit color, Sword trail (eight styles), Fatality (twenty-four short scenes at a defeated player's position, including six fighting-game scenes: Hellfire, Spinning blade, Dragon bite, Two shadows, Spike pit, Bone breaker, and the four largest: Giant fist, Meat grinder, Kraken, Guillotine), Crystals, Totems, Shields (eight carved, six of light), Shield color, Clear view |
| World | [Living light](#living-light), Gray world with color around the player, Living sky (eight night skies: galaxy, aurora, nebula, black hole, planets, constellations, cosmic storm and glowing silk, plus eight day skies), Living grass, Living water, Rain, Snow, Fog, Block outline, Place animation (fourteen smooth animations of the block itself), Full brightness, Ambience, Glow motes (glow, fireflies, snow and petals), Music pulse, Live edit, 3D lyrics |
| Screen | Crosshair, Hotbar, [Hotbar lock](#hotbar-lock), Totem counter, Inventory windows, Hand position, Visible arm, Swing animation, Chat position, Skip packs, Zoom, Keystrokes, Info panel, Now playing, Compass, Armor status with enchantments, Potion timers, Low fire, Theme, Motion blur, Game menu |

Everything is drawn only on your computer. Other players with this mod see your effects thanks to "Players' effects", which is on from the start. Fatality plays for anyone who has the mod and this effect enabled, because their own game sees the same death; in Random mode, it is usually the same scene.

The mod shows nothing the game normally hides and does not play for you. Full brightness lights dark places beyond the game's slider, and Zoom uses the mouse wheel and slows turning while its key is held, like a spyglass. Hotbar lock stops attempts to take items out of selected slots. The server rules decide which mods are allowed.

## Character preview

When you open the KRS Visuals panel, your character stands beside it on a piece of land under the selected sky. It also works from the title screen, without entering a world.

- The character wears everything you have enabled and shows the open effect even while it is still off: it runs and jumps with a trail, attacks an opponent for hit effects, defeats it for fatality and shows your hand for swing animations.
- Slider and color changes are visible immediately.
- Dragging turns the character, the wheel zooms and double-clicking returns to the start.
- Weather, fog and other world effects are shown in the real game. Full brightness, 3D lyrics, Ambience and Live edit are not visible without a world.
- The view switch at the top of the panel (an eye icon in a smaller window), or Theme → Live preview, turns the island off: you see yourself from outside in your own world. The scene is silent and sends nothing.

## Performance

Press **Right Shift** and open **Settings → Theme → Performance**. Layouts with categories put Theme under **Screen**.

- **Automatic** measures frame times in the world and takes the frame limit and VSync into account. Sustained slowdowns reduce detail. After a longer period of smooth rendering, KRS tries full detail again.
- **Light** draws fewer distant grass blades, renders daytime clouds and rain rings at a lower resolution, and takes fewer samples for water reflections and motion blur.
- **Full** preserves maximum detail. Living light, Rain and Living water have separate Quality controls. An explicit Full or Light choice takes priority. Select Automatic to follow the global setting.

The main menu tracks its own frame times. Light mode renders its sky at up to 720 pixels in height. Text and buttons keep their normal resolution. The sky quality setting in Game menu still applies.

KRS leaves your render and simulation distances, FPS limit and game mechanics unchanged. Compare the same spot in the same weather and let chunks finish loading first.

## FPS statistics

Open **Right Shift → Settings → FPS statistics**. Other layouts use **Screen → Theme → FPS statistics → Open**. The check is off by default. **Privacy policy** opens the full text included with the mod, even offline. Review the notice, choose **Measure locally**, return to play and allow at least 65 seconds. Return to this page to see the result or choose **Stop and clear**. Changing worlds, the selected range or the limit status restarts the sample.

The result gives an FPS range and a p99 frame time range. Lower p99 values indicate smoother slow frames. VSync or a cap may hide spare capacity. **Copy sample** writes the ranges to your system clipboard. This build cannot submit to a KRS service. [Sample contents and deletion](../PRIVACY.en.md).

## Living light

Press **Right Shift → World → Living light**. The effect is off by default in both the full and Classic builds. The built-in presets also turn it off and keep your settings.

Look at the corner of a building in the morning. The wall facing the sun takes on a warm tint while the shaded side stays cool. Rain softens the contrast. A golden glow surrounds the setting sun. If you also enable Living sky, it keeps its own colors. Living water works independently.

Use **Strength** to adjust the effect for your texture pack. It defaults to **0.70**. The game skips the effect at zero strength, underwater, in the Nether and in the End.

With **Quality → Full**, tufts of grass, trees and animals cast longer shadows when the sun is low. Shadows take on a blue tint on snow and leave the texture of the grass visible in a meadow. Look at a fence in the morning to see a strip of light between the shadows of the rails.

Fly past a tree and look down. Its shadow stays on the grass even when the canopy leaves the frame. As the sun moves, subtle shading at the edges softens each step of the shadow.

Walk around a horse in a meadow. Its shadow follows the direction of the light and the horse's pose. Watch the outline of its neck and muzzle change as it lowers its head to graze.

The game calculates terrain shadows from nearby blocks it has already loaded. Shadows fade in the distance. After you teleport, they return as the new surroundings load.

An animal's or player's shadow fades when the character moves off screen or disappears behind an obstacle. In first person, the hand alone casts no shadow. Boats, minecarts and dropped items keep the game's standard shadows.

**Light** skips the shadow calculations and keeps the lighting colors. The default, **Automatic**, follows the setting in Theme.

## Living water

In the full build, open **Right Shift → World → Living water**. Try the default settings at a riverbank and dive below the surface.

| Setting | What to look for |
| --- | --- |
| Wave size and Reflections | Surface movement and reflections of the sky and shore. Rain and movement disturb the surface. |
| Water clarity and Bending of light | How far you can see and how the view shifts under waves and behind waterfalls. |
| Splashes | Foam and droplets form where a waterfall meets a pool. Turn this off to keep just the flow over the ledges. |
| Water of the biome | Reefs are easier to see in warm oceans. Brown sediment reduces visibility in swamps, including underwater. Turn this off to skip the extra biome variation. |
| Quality | Light reduces the work spent on reflections and underwater rays. Automatic follows Theme. |

Toggle light on the bottom, rays, bubbles, splashes and rain rings individually. Fishing keeps the original particles. Minecraft still calculates water levels, currents, boat movement, air and swimming. After turning off the effect, give the game a moment to rebuild its water surfaces.

If the game slows down mainly near water, select **Quality → Light** in Living water. Compare the same view and leave your other effects unchanged. [See the cost of Living water in six scenes, in Polish](wydajnosc.md#koszt-samej-żywej-wody).

## Panel layout

Screen → Theme → Panel layout: Two panels (default), Side, Columns or Window. In Two panels, the icon beside the search hides the list, and in a very small window the list and the settings take turns. Theme → GUI blur turns off the blur under the panels. Drag columns by their heading; right-clicking a heading restores its position.

## Emotes

Hold **U**, point with the mouse and release the key. After a short press, the wheel stays open: click an emote or press a number from 1 to 8. The mouse wheel changes the page: My emotes, Gestures, Joy, Emotions and Fun. The gear in the middle opens the choice of eight favorites.

- The camera shows the character during an emote and then returns. Movement, an attack or a jump interrupts it; waving, nodding and other hand gestures also work while walking.
- Sit, Lie down, Sleep, Meditate, Push-ups, Jumping jacks, Zombie, Disco and Sad continue until you move.
- To the server you stand still all the time. You see the emote, and with Players' effects on, so do others with KRS Visuals.

## Hotbar lock

Open **Right Shift → Screen → Hotbar lock**, turn it on and select any one to nine slots, such as **1, 4 and 9**. Slots are numbered from the left. Gold padlocks appear on the hotbar and in inventory windows. You can fill an empty slot. If you select no slots, nothing is protected.

You can still select and use an item. **Q** and **Ctrl+Q** cannot drop it from your hand or while you hover over its slot after pressing **E**. The lock also covers mouse clicks, Shift, double-clicks, number key swaps and **F**. It works in chests and with rebound controls.

If a recipe or trade could pull in a locked ingredient, fill the inputs by hand from unlocked slots. In Creative mode, the lock also prevents clearing the whole inventory and loading a saved hotbar over protected items.

Pick Block cannot replace a protected item. After using it, wait for the server to confirm the selection before pressing **Q**, **F** or Pick Block again. If the server does not respond, select a different slot. Blocked actions will never run later.

To move an item, turn off its slot switch. Turning the whole feature off preserves your selection. Both builds ship with the lock off. Your choices are independent of hotbar styles and visual presets. The lock applies to a position on the hotbar. Item consumption, death and server changes still follow the game's rules.

## Hotbar, glint and body

- **Hotbar** (Screen): Glass, Separate slots, Neon, Minimal or Pixel. The selection slides between slots. Change its position and size in Screen layout.
- **Inventory windows** (Screen): backpack, chests, furnaces, anvil, trading and the other windows with items. By default they match your hotbar; you can also pick one of nine looks, among them Frost, Slate, Night sky and Old map. Only the picture changes: slots, clicks and shortcuts stay the same. Windows drawn by a server or a resource pack are left as they were made.
- **Visible arm** (Screen): in first person you see the arm that holds the item. Turn it on separately for weapons and tools, the totem, other items and the off hand. It has its own movement for every swing animation, and a bow is held with both hands like an archer does; when off, the view is the same as in the game.
- **Chat position** (Screen): turn it on, then drag the chat in Screen layout; the wheel changes its size and right click restores its place.
- **Players' effects** (Player): you see what other players with KRS Visuals have put on, and they see it on you: wings, hats, halos, auras, capes, companions, sword trails, jump rings, vehicles, emotes and fatalities, in their own colours and settings. Works on servers. An emote usually arrives after 1–3 seconds, a change of outfit after a few, in a crowd after up to half a minute. The trail behind you, hit colours, footprints, lyrics, Live edit, the garage, engine sound and your own skins stay with you. When a big crowd slows the game down, the mod simplifies the farthest players by itself; the nearest eight are always shown in full. You see another player's fatality even when yours is off. Wing pictures from your own folder are visible only to you. To only watch, turn off "Show mine to others".
- **Skip packs** (Screen): the game does not download server textures or ask about them. The server gets the true answer that the pack was declined. If the server requires it, accept the game's question: the pack really is loaded, but the game's textures and yours stay on top. The server's own items and signs still show. Your own choice for a server on the list comes first.
- **Live mode** (Settings): turn it on before a stream. Your coordinates disappear (F3, info panel, command hints), and your nick becomes "NickProtect" wherever the game writes text. Set another text with the button next to "Instead of my nick". A password in `/login`, `/register`, `/changepassword` and similar commands is shown as dots, and if the server repeats it in an answer, that message is covered too. The server gets exactly what you type, and other players still see your real nick. The mod cannot cover coordinates written by the server itself, or your nick in pictures and in windows of other mods.

![The looks of inventory windows](img/okna.jpg)

- **Enchantment glint** (Player): color, strength and pattern on armor, weapons and in the inventory. Turning it off restores the game's look.
- **Your body** (Player): looking down shows your torso, legs and armor, also in a boat and on a horse. If it gets in the way, increase Distance behind the eyes.

![The five hotbar looks](img/pasek.jpg)

![Your first-person body on a horse and in a boat](img/cialo.jpg)

## Crosshair

**Crosshair** (Screen) has 14 shapes, size, rotation, thickness, a dot, an outline, Inverted color, Different color on target, Hit mark and Weapon charge as a Bar or Ring.

Ready crosshairs and drawing opens a window with 24 patterns, your saved crosshairs (up to 24 in `config/krsvisuals-celowniki.json`) and a 15×15 drawing grid. Left click draws, right click erases and the mirror repeats the stroke on the other side. Use Copy code and Paste to share designs with others.

## Custom skin

**Custom skin** (Player) accepts a 64×64 PNG, including the older 64×32 format, and works without a premium account. Files are stored in `config/krsvisuals-skiny`; drag them onto the window or use Download a skin by name to try Ely.by first and then the official source. The server and players without the mod see the ordinary skin.

- A friend with the mod sees your skin when they enable Custom skin and have its file named after your username in their folder, for example `Nick.png`.
- The other way is a free Ely.by account with the same username and Skins from Ely.by enabled for your friend. That option is off by default; when enabled, it sends only the usernames of players with an ordinary skin to Ely.by.

## Companion

**Companion** (Player) offers 16 pets. In first person, it flies in when you press **B**, which you can change in Controls. When it shows also offers When you stand and Always. In third person, it always flies beside your shoulder, and Tricks sets whether it performs them Often, Rarely or Never.

## Vehicle

Enable **Vehicle** in Player and choose one of twelve: Electric scooter, Motorcycle, Car, Drift coupe, Quad, Drift trike, BMX, Skateboard, Electric wheel, Hoverboard, Light bike or Snowboard. **J** hides and calls it: a garage rises from the ground and the vehicle drives out (Garage). It stops in front of the character, who gets in: walking around a car and opening its door, jumping into a convertible, stepping over a seat or jumping onto a board. Only you see the vehicle: you walk and jump at normal speed, and the mod sends nothing to the server.

| Vehicle | Tap Space | Hold Space |
|---|---|---|
| Electric scooter | eleven tricks, including a deck spin, superman, frontflip and backflip, flair and a vehicle spin beneath the character | the same on every jump |
| Motorcycle | eleven tricks, including flips, a double flip, nac-nac, heel clicker, tail whip and flair | a wheelie, or a burnout while stationary |
| Car and Drift coupe | barrel roll, spinning barrel roll, loop, frontflip and spins | drifting, or donuts while stationary |

Every other vehicle also has tricks on Space, and the last three tricks are not repeated.

- **Look:** paint, rims, light underneath, lights and engine volume, which only you hear.
- **Tracks:** wheel prints remain on sand, earth, grass and snow, with burned rubber on hard ground. Wheel tracks (seconds) sets how long they last; 0 turns them off.
- **Held items:** a sword, shield or block stays visible while riding (Held items), and wings fold while getting in.
- **Terrain:** the vehicle becomes a jet ski on water, can become a snowboard on snow and becomes a hang glider or jet pack during elytra flight.
- **Other effects:** aura, wings, halo and companion move away from the vehicle so they do not overlap it.
- **Fights:** when a fight with another player starts, the character hops off and the vehicle rolls aside and disappears, so everybody sees where the player really stands. The same goes for other players. The vehicle is back 8 seconds after the last blow.
- **Live edit:** when it starts during a ride, the character first jumps off and the vehicle drives away by itself.

## Sky and weather

- **Living sky** has eight versions at night (Mode) and eight during the day (Day sky). At dusk and dawn, one changes into the other over about a minute and a half, starting on the side opposite the sun. Regular keeps the game's daytime sky, and When set to Always shows the night sky throughout the day.
- [Living water](#living-water) adds waves, reflections, refraction and biome-dependent visibility.
- **Living grass** moves the plants around you and adds blades on grass blocks. They behave differently in each weather, including our own rain and snow. "Range" and "Blade density" affect performance the most; on a slower computer blades grow only closer to you. This is only a picture: blocks do not change.
- **Snow** replaces the game's snow with individual flakes in the wind. A white layer grows on the ground, roofs, stairs and leaves over about 40 seconds and then melts over about 90 seconds. This is only a picture: blocks do not change. When set to Always turns any weather into snow on your screen.
- **Rain** has a Quality setting: Automatic chooses the lighter calculation when the game runs slowly, while Full and Light fix it in place.

## Music

- **Now playing** (Screen): cover, title and progress of a song from YouTube Music, Spotify and other players that the system sees. No sign-in. Works on Windows and macOS; the mod recognises the system by itself. On a Mac the cover is often missing, and the dance and effects do not hear the bass.
- **Music player** (**K** or Music player in the panel): plays your own MP3 files, plus m4a, aac, flac, wav and wma. Drag files or a whole folder onto the window, click Add or put them in `config/krsvisuals-mp3/`; the mod copies them and leaves the originals. It reads the title, artist and cover from the file or, if absent, from the name `Artist - Title.mp3`. Space pauses and ←/→ seeks by 5 seconds. Music continues after you close the window, and the card, 3D lyrics and Live edit work with it in the same way. You can put your own `.lrc` lyrics beside the song. Windows only; only you hear the sound.
- **Sources in the player window:** My files, YouTube Music or Spotify. After a switch, music continues in the new source and the previous one stops. The mod does not ask you to sign in: it controls what is already playing in the app or browser. Windows cannot say which site is playing in a browser, so the mod treats browser Spotify and YouTube Music the same way.
- **Card buttons:** open chat (T) and click back, pause or next. The system handles the command and nothing goes to the server.
- **3D lyrics** (World): words as letters made from blocks, in step with the music. Each syllable hits separately, and spelled words such as CK or M A T A appear letter by letter on the beat (Words on the beat). Lyrics are fetched from YouTube Music first and then from lrclib.net. The title and artist are sent there only while this effect is enabled. If lyrics are late or early, use Time offset. If they cannot be found, the game says so. You can then add your own `Artist - Title.lrc` file in `config/krsvisuals-teksty/`. Text place offers Smart, which looks for free space and wraps and shrinks text in cramped places, plus On walls and ground, In the sky, Straight ahead, Stays in place and At the side. The last one places small text on walls and the ground beside the view, on the left or right, or in the air when there is nothing there; never on the crosshair. Text motion offers Kinetic for groups of words at the singing pace and Calm for whole lines.
- **Word timing:** for some known songs, the mod gets the exact time of every word from the open lyrics-api.boidu.dev service. It sends the title, artist and song length when known. For other songs, word times within a line are calculated.
- **Music pulse** (World): the sky, aura, halo, wings, companion and ground rings pulse with the bass. The mod measures bass in the computer's sound without the game audio; it records and saves nothing.
- **Live edit** (World): a hands-off mode. The character dances, the camera cuts and speeds up with the music, and light moves over the ground, walls and sky. When you move, turn or get hit, the normal view returns; after a quiet moment, the edit continues. The mod follows melody, tempo and drums: a sad song gets slow moves, a gliding camera and light breathing with the notes, while dance music cuts to the beat. Dance style can fix this as Emotional, Hip-hop, Hard rap, Street story or King of pop. Your character really stays in place: only you see the movement. The effect contains flashes; set Flashes to 0 to turn them off.

## Game menu

**Game menu** (Screen, on by default) changes the title screen, server list and options. The background is one of eight skies from Living sky, in your colors.

On the title screen, your character stands on an island with the enabled effects: click it, drag to turn it and use the wheel to zoom (Start screen figure: Island, Simple or None). Arrange servers by dragging or sort them by players and ping. Worlds have their own list with playtime and size. Turn off transitions between screens in Menu transitions.

- Title screen: Continue returns to the last server or world, arrow keys and Enter also work, clicking the character changes the skin and Sky: … at the bottom switches the sky. Menu sky can also follow the world or be random.
- Servers: players, latency and version; the field at the top searches the list or accepts an address, and F5 refreshes it.
- Options: the most important ones come first and every section is on the left. No game option is removed; less common ones are under More options.
- **Joining animation** shows a flight through the menu sky and the world opening in a circle. It follows the game's progress and never makes joining longer.
- Each part can be turned off separately. The last game is saved in `config/krsvisuals-menu.properties`.

## Custom wings

Put a PNG image in `config/krsvisuals-skrzydla/` and restart the game. It appears at the end of the model wing list under the file name.

The image shows one wing (preferably 32×32, at most 64×64, with a transparent background): root at the bottom, tip at the top and front edge on the right. The other wing is its mirror image.

## Updates

When there is a new version, a card appears in the corner of the start screen; click it to see the list of changes. The same is in the mod's panel, above the list of effects. *Screen → Theme → Updates*:

- **In the background** – the mod downloads the new version by itself and installs it when you close the game. This applies to installations from `KRS-Visuals.exe` or the ZIP; in the Modrinth App, or with a single file in `mods`, you click "Update".
- **Only tell me** – you always decide about the download.
- **Off** – the mod asks for nothing.

The previous version stays in `config/krsvisuals-aktualizacja/poprzednia.kopia`: to go back to it, turn updates off, close the game and copy it over the file of the mod, under that file's name.

## Voice chat in the pack

The pack turns the local voice server off on first launch if Simple Voice Chat has no settings yet. To use it in a world you host on LAN, close the game, set `run_local_server=true` in `config/voicechat/voicechat-client.properties`, then launch again. Your existing settings stay in place. Press **V** on supported multiplayer servers. The standalone KRS jar does not include voice chat.

## Configuration

Settings are saved in `config/krsvisuals.json` in the game folder. The file contains each module's state (enabled, key, visibility and settings) and the GUI window layout. Presets are in `config/krsvisuals-zestawy/`. Saving happens when the game closes and loading at startup. Edit files manually only while the game is closed, because it overwrites them on exit.

The selected language is separate in `config/krsvisuals-jezyk.txt`, so loading a preset does not change it.

Visual presets preserve your update, performance, privacy and server pack preferences. Presets cannot turn on Ely.by lookups. A prompt appears before starting music features or enabling custom skins while you have Ely.by lookups turned on. Choose “Load without them” to apply the other changes only. Key bindings for these features stay local.

If an existing file has a missing or invalid update or sharing preference, that feature stays off. If the main settings file is malformed, the first save keeps the original bytes in `config/krsvisuals-*.broken`. For unreadable files and files over 2 MiB, saving is suspended to protect the original. Back it up and repair it before the next launch.
