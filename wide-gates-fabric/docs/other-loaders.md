# What is Fabric and what is not

Only these parts of the mod know Fabric:

- `src/main/java/.../doublegates/fabric/DoubleGatesFabric.java`: the entry point. It registers the blocks and items that `DoubleGates` makes, tells the fire block how the gates burn, and puts the items into the creative tab.
- `src/main/resources/fabric.mod.json`

`DoubleGates`, `DoubleGateBlock` and `DoubleGateItem` only use classes of the game. There are no mixins and no access wideners.

A port calls `DoubleGates.createBlocks`, with the constructor of the block or of its own subclass as the factory, when its loader registers blocks and `DoubleGates.createItems` when it registers items, one time each and in this order. Then it needs:

- `Item.BY_BLOCK`: the Fabric class fills it for the new items, as the game does for its own. A loader may do that by itself.
- fire: 5 and 20 (`IGNITE_ODDS`, `BURN_ODDS`) for the sets with `burns()`
- fuel is already in the items, as a component of the game
- building blocks tab: double fence gate and double farm gate after the vanilla gate of their wood. Nothing in the redstone tab.

All generated json files use the formats of the game. None has a field of Fabric. The only files outside the namespaces `double_gates` and `minecraft` are the common tags `data/c/tags/block/fence_gates/wooden.json` and `data/c/tags/item/fence_gates/wooden.json`. The namespace `c` is a convention that Fabric and NeoForge share.

The tests in `src/gametest` compare every gate with the gate of the game. They use Fabric for the test annotation, for one mixin that listens to sounds, and to read the fire values.
