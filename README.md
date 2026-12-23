<p align="center">
  <img src="branding/banner.png" alt="Fuse Items — merge tools, keep both" width="100%">
</p>

[![Modrinth](https://img.shields.io/modrinth/dt/fuse-items?logo=modrinth&label=Modrinth)](https://modrinth.com/mod/fuse-items)

Download on Modrinth: https://modrinth.com/mod/fuse-items

# Fuse Items

Fuse any two items into one versatile tool at the Fusion Table—and split them back whenever you need.

## Features

- Fuse any two eligible items (including tools, weapons, armor, food, and blocks) into one item; only one item from each input stack is consumed, and both source items are retained.
- Combine mining rules, attack attributes, and enchantments; fused items display both source item models without pair-specific art.
- Use both parts: the fused item selects an available use action, and sneak-right-click swaps the active part. If only one part can be held to use (a sword and a bow, for example), that part is always the one used.
- Shoot fused bows and crossbows with your own arrows, throw fused tridents and pick them up whole, and block with fused shields.
- Throwing a fused snowball, ender pearl or similar throwable drops the fused item where it lands instead of using it up.
- Share durability while fused; splitting returns both parts with a small durability penalty.
- Combine matching armor attributes. Armor paired with a feather grants slow falling; armor paired with a torch grants night vision.
- Tune the default XP cost, attack-damage cap, and item restrictions in `config/fuseitems.properties`.

## Install

Install Minecraft **26.4**, **Fabric Loader 0.20.1 or newer**, **Fabric API**, and **Java 25 or newer**. Place `fuseitems-1.0.4.jar` in your Minecraft `mods` folder and launch the Fabric profile.

## How to use

![How to use Fuse Items](branding/how-to-use.png)

Craft a Fusion Table with four planks and two iron ingots:

```text
PIP
P P
 I
```

`P` is any plank and `I` is an iron ingot. In a pinch, give yourself a table with the vanilla command `/give @s fuseitems:fusion_table`. There are no custom commands. Empty stacks, books, shulker boxes, and fused items are not accepted as fusion inputs; a fused item is split at the table instead.

1. Right-click the table while holding the first item.
2. Right-click it again while holding the second item. The fused item goes into your inventory; fusion costs 3 XP levels by default (creative players pay no XP).
3. Use the fused item as usual. Sneak-right-click to swap the active part.
4. Right-click the table while holding a fused item to split it back into its two parts.

Right-click the table with an empty hand to retrieve a first item that is waiting to be fused. By default any items can be fused; set `allowAnyItems=false` in `config/fuseitems.properties` to require a damageable item or an item with a use action. `xpCost` sets the fusion cost, while `damageCap` limits the combined attack-damage bonus.

## Screenshots

| Tooltip | Inventory |
| --- | --- |
| ![Fused item tooltip listing both parts](branding/screenshots/fused-item-tooltip.png) | ![Fused items in the inventory](branding/screenshots/fused-items-inventory.png) |
| **First person** | **Drawing the bow** |
| ![Fused item held in first person](branding/screenshots/fused-item-first-person.png) | ![Drawing a fused bow](branding/screenshots/fused-item-bow-drawing.png) |

## Build from source

Use Java 25 or newer:

```sh
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

The mod jar is `build/libs/fuseitems-1.0.4.jar`. GameTests cover table fusion and splitting for sword-plus-bow and pickaxe-plus-axe. `./gradlew runClientGameTest` starts the game and uses fused bows, crossbows, tridents, shields and other held items with the real use key; it also rewrites the screenshots above.

## More mods by me

- **[Chikem Mod](https://modrinth.com/mod/chikem-mod)**: ride chickens with special powers. [Source](https://github.com/Prarambha369/chikemMod)
- **[Realistic Body](https://modrinth.com/mod/realistic-body)**: your body changes with what you eat and how you get hurt. [Source](https://github.com/Prarambha369/realistic-body)

## Changelog

- **1.0.4**: Throwing a fused snowball or ender pearl drops the fused item where it lands instead of using it up.
- **1.0.3**: Fused bows and crossbows now shoot, fused shields block instead of jumping to the off hand, and fused brushes brush. A loaded fused crossbow keeps its arrow when swapped or split.
- **1.0.2**: Fusing two tools no longer drops attack speed to zero; the fused item keeps the faster part's attack speed.
- **1.0.1**: Fix crash when carrying a fused item; fused items now show both halves and list their parts.

## License

MIT. See [LICENSE](LICENSE).
