# Dog Swapper [![Plugin Installs](http://img.shields.io/endpoint?url=https://api.runelite.net/pluginhub/shields/installs/plugin/dog-swapper&label=Active%20installs)](https://runelite.net/plugin-hub/bedmndsn)

Dog Swapper is a RuneLite plugin that makes **Dig** the left-click
action on dog NPCs, and renames dogs in the menu to Ze Frank
nicknames — one new name every 6 seconds, Humphrey Dumphrey-style.

## Features

- **Left-click swap** — Dig becomes the left-click action on all dog
  NPCs, including the 12 OSRS dog breeds listed below.
- **Ze Frank nicknames** — the display name of Border Collies, Corgis,
  Greyhounds, Huskies, Chihuahuas, and Pugs changes to the next
  Ze Frank mispronunciation of their breed name every 10 game ticks
  (6 seconds). Each dog runs its own clock from when it is first
  seen; hovering only displays the current name. Off by default —
  the swap is the main feature, this is an easter egg.
- **No automation** — the plugin only reorders and renames menu
  entries. It sends no input, makes no network requests, and has no
  third-party dependencies.

Only menu text is changed. The NPC, its examine text, and its actual
name are untouched.

## Installation

Install from the Plugin Hub in RuneLite:

1. Open RuneLite and click the **Configuration** (wrench) icon.
2. Open the **Plugin Hub** tab.
3. Search for **Dog Swapper** and click **Install**.

## Configuration

Settings are under **Settings > Dog Swapper**.

| Setting | Default | Description |
| --- | --- | --- |
| Swap left-click on dogs | On | Makes the target option the left-click action on dog NPCs |
| Target option | `Dig` | The exact in-game menu option to make left-click |
| Ze Frank nicknames | Off | Changes breed nicknames in the menu, one new name every 6 seconds |
| Override custom pet names | On | Replace a custom pet name from Pet Names / Named Pets with the Ze Frank nickname |

## OSRS dog breeds

| Breed | Nicknames |
| --- | --- |
| Border Collie | Broccololli, Borgen Cloggie, Broccoli, Brogandors |
| Corgi | Corgendorgen, Crappidang, Dorgi, Corgen |
| Greyhound | Gaygrondenhonderdonk, Noodlehorse, Grey Grounderdank, Dorg |
| Husky | Huskar-dang, Huskador |
| Chihuahua | Chi Chi Hua |
| Pug | Perg |
| Bernese Mountain Dog | — |
| Labrador | — |
| Samoyed | — |
| Shiba | — |
| Spaniel | — |
| Yorkie | — |

Breeds marked "—" are swap-only: no Ze Frank nickname has been found
for them yet. To add one, add it to the breed's list in `ALIASES` in
`DogSwapperPlugin.java`.

All nicknames are singular, no plurals. They were heard directly from
Ze Frank's audio, verified by Whisper transcription of the reels —
not by captions, which are unreliable for these slurred names.

Generic dogs (`Dog`, `Stray Dog`, `Guard Dog`, `Wild Dog`, `Puppy`)
do **not** get the swap or rename — they have no Dig option at all,
including puppies.

## Conflicts with other plugins

- **Menu Entry Swapper (built-in):** it also reorders menu entries,
  and its event order relative to Dog Swapper is not guaranteed.
  If it has a custom swap for dogs / Dig, the two will fight over
  the left-click slot. Dog Swapper does not disable it. If you use
  Menu Entry Swapper for dogs, turn off Dog Swapper's
  "Swap left-click on dogs" and keep only the rename, or remove
  any dog / Dig rule from Menu Entry Swapper. If Menu Entry
  Swapper ever natively supports swapping a dog's left-click to
  Dig, Dog Swapper will drop its own swap and keep only the
  Ze Frank nicknames.
- **Pet Names / Named Pets (Plugin Hub):** they rename pets in the
  menu to a custom name. Dog Swapper identifies dogs by NPC
  definition, not by menu text, so it still finds renamed dogs,
  and its nickname still applies. The "Override custom pet names"
  setting controls whether the Ze Frank nickname replaces a custom
  pet name in the menu. Turn it off to leave custom pet names alone.
- **Other NPC-renaming plugins:** same as above — breed is resolved
  from the NPC, not from the menu text.

## Nickname sources

The nicknames come from Ze Frank's True Facts dog-breed videos and
from videos using his audio and narration style, primarily on
Instagram ([@zezeiamze](https://www.instagram.com/zezeiamze)).

- Border Collie — https://www.instagram.com/reel/DanSQDQx796/
- Corgi — https://www.instagram.com/reel/DQHS4h0Dv9u/
- Greyhound — https://www.instagram.com/reel/DOoz3sDjJdt/
- Husky — https://www.instagram.com/reel/DPZkyLhjXj2/
- Dachshund — https://www.instagram.com/reel/DCs1K37MmLw/
- German Shepherd — https://www.facebook.com/reel/552617090969356/

Dachshund and German Shepherd are not OSRS breeds, so they are not
active in the plugin. German Shepherd nicknames — Germangerdang,
Sheparperdog — and Dachshund nicknames — Darchengedinges,
Hundendarken — are recorded in a commented block in
`DogSwapperPlugin.java` for reference.

## Development

This project follows the
[RuneLite example plugin](https://github.com/runelite/example-plugin)
layout, as required for Plugin Hub submissions.

Requirements: a JDK (11 or newer; 17 recommended for running the
development client). No IDE is required.

```sh
git clone https://github.com/bedmndsn/dog-swapper.git
cd dog-swapper
./gradlew run
```

The `run` task starts RuneLite in developer mode with the plugin
loaded. Sign in with a Jagex account to test it in-game.

Project layout:

```text
dog-swapper/
├── build.gradle
├── settings.gradle
├── runelite-plugin.properties
├── LICENSE
├── README.md
├── icon.png
└── src/
    ├── main/java/com/bedmndsn/dogswapper/
    │   ├── DogSwapperPlugin.java
    │   └── DogSwapperConfig.java
    └── test/java/com/bedmndsn/dogswapper/
        └── DogSwapperPluginTest.java
```

`build` is set to `standard` in `runelite-plugin.properties`, so the
Hub build replaces `build.gradle` and `settings.gradle` on submission.
No third-party dependencies are used.

## License

BSD 2-Clause License. See [LICENSE](LICENSE).
