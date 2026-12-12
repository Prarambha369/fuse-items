# Fuse Items

Fuse Items is an original Fabric mod for Minecraft 26.4. Use the Fusion Table to
combine any two item stacks into one persistent fused item, or put a fused item
back on the table to split it (with a durability penalty).

## Run

Use Java 25 or newer and run:

```sh
./gradlew runClient
```

The mod jar is created at `build/libs/fuseitems-1.0.0.jar`.

## Fusion Table

Craft a Fusion Table with four planks and two iron ingots in the center column.
Right-click it while holding an item to insert the first part;
right-click again with a second item to receive the fused item. Right-click the
table while holding a fused item to split it. Fusing costs 3 XP levels by
default; creative players are exempt.

The mod writes `config/fuseitems.properties` on first launch. `damageCap` limits
the fused item's bonus attack damage, `xpCost` sets the fusion cost, and
`allowAnyItems` toggles the chaos mode (enabled by default).

Fused items retain both complete item stacks as data and expose the second
part's use action. Sneak-right-click swaps the active part. Durability is shared
while fused; splitting gives both parts a small damage penalty.

Mining rules, attack modifiers, and enchantments from both parts are combined;
attack-damage bonuses are capped by the config. Matching armor pieces combine
their armor attributes. Armor fused with a feather grants slow falling, and
armor fused with a torch grants night vision while worn. These special pairs
are listed in `data/fuseitems/special_pairs.json`.

Fused items dynamically overlay the two source item models in the inventory and
in hand, so each combination does not need its own texture. The table uses
right-click insertion rather than a separate GUI.

## Build and tests

```sh
./gradlew build
./gradlew runGameTest
```

The game test exercises table insertion, fusion, combined use/tool behavior, and
splitting for sword+bow and pickaxe+axe.
