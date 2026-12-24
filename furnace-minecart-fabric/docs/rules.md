# When a cart follows the cart in front of it

The mod adds one thing: a cart that is being pulled remembers its leader. While it does, it moves along its own rail to 1 block behind the
leader (at most as fast as the game lets this cart move: 0.4 blocks per tick, 0.2 in water), and the carts of one train do not push each other. All other movement is vanilla code.
The distance is counted along the rail, because in a tight turn the leader comes back right next to the cart. Each tick the cart makes the same
step as its leader plus half of what is missing to 1 block; with all of it, every small jerk ran through the whole train.

## It starts

only inside vanilla's own cart-to-cart push, after vanilla has accepted the pair (boxes at most 0.2 apart, facing check passed), and only if

- on a straight rail the facing check also passes for a cart that is turned across its rail and touches the other one along it. That is a cart that was
  just placed: it faces east until it has moved. The other cart has to be on a straight rail of the
  same line too (`just_placed_on_a_branch`). Without this rule carts that were just placed on a north-south line and not nudged were always left
  behind (`train_from_a_dead_end`);
- the leader is the normal furnace minecart with fuel, or a cart that already follows one;
- the other cart is in the entity type tag `furnaceminecartfix:pulled` (all other vanilla carts), and does not follow anybody yet;
- it stands behind the leader on the same track: on the same rail, or on one of the three rails that lead back from the leader, against its
  direction of travel. A cart on a siding, on the line next to it, or pushed in front of the furnace cart is not behind, however near it is; for the one
  exception, a switch, see the limits in the README
  (`cart_on_a_siding_*`, `cart_on_the_next_line_*`, `pushed_on_a_*`);
- they are at least 0.7 blocks apart, sideways plus height. Nearer ones are just driving through each other, which vanilla allows in tight curves;
- nobody follows this leader yet (`two_carts_behind_one`);
- both are on one of the four vanilla rails;
- both carts move with the normal vanilla code: not with the minecart experiment and not with code of another mod.

## It ends

| What happens | Then | Test |
|---|---|---|
| the furnace cart is out of fuel and down to its real speed (0.2) | vanilla; the train slows down as in vanilla | `end_fuel_out_straight`, `_curve`, `_up`, `_down` |
| the furnace cart is broken | all carts are free | `end_furnace_cart_broken` |
| a cart in the middle is broken | the next one closes up to the cart in front, as in vanilla | `end_cart_broken` |
| a cart is hit or pushed back harder than the train pulls | it gets the rest of the push and rolls away | `end_cart_hit_away`, `last_of_eight_hit`, `-Pmode=shoves` |
| weak pushes, a player walking against a cart | the train wins, as in vanilla | `last_of_eight_nudged`, `-Pmode=shoves` |
| the cart or its leader is off the rails or on a rail of another mod | free | `end_rail_broken`, `hole_in_the_track`, `piston`, `foreign_rail_ends_it` |
| more than 2.5 blocks to the leader, sideways or in height | free | `end_large_gap`, `leader_far_above` |
| the leader took another branch at a switch | free as soon as the gap is over 2.5 | `end_other_branch` |
| the leader comes back towards the cart (refuelled from the front, pushed back) | free | `end_refuelled_from_the_front` |
| the cart in front lost its own leader | free | all of the above |

A blocked train is not an end: the carts wait and go on together when the block is gone (`blocked_and_freed`).

A freed cart keeps the speed it really had. If it still touches the train, vanilla may pull it again and it follows again.

## Saving

The leader's UUID is saved with the cart (Fabric API attachment `furnaceminecartfix:follows`, not sent to clients). It is needed: after a restart in a curve or on a
slope the carts do not touch in the way vanilla asks for. While the leader is not loaded the cart is an ordinary cart. The same is true
while the leader is in another dimension (`another_dimension_and_back`).

A saved link can be damaged or edited. Damaged data is dropped by Fabric API with a line in the log. A leader is only accepted if it is not
already behind the cart, so links never form a ring (`ring_in_the_save`, `ring_made_while_it_runs`, `follows_itself`, `damaged_data`).

## Where it hooks into the game

Two mixins, nothing is overwritten or redirected, all names are prefixed.

| Mixin | Hook | Why |
|---|---|---|
| `AbstractMinecartMixin` | `pushOtherMinecart`, before the first `isFurnace()`, cancellable | The first point after vanilla has accepted the pair. Links start here; for two carts of one train the hand-over of speed is skipped. |
| | `pushOtherMinecart`, result of `Math.abs` | How much the cart faces the other one. Set to 1 for a cart that was just placed across its rail, and only if the two become a train. The other four hooks work without it, so it is not one of those that switch the fix off. |
| `OldMinecartBehaviorMixin` | `tick`, head | Is the cart still pulled? Points its speed along the train. |
| | `moveAlongTrack`, argument of `move` | Another length of the step for a pulled cart. Direction, slopes, powered rails and collisions stay vanilla. |
| | `moveAlongTrack`, return | Stores the real speed. If another mod moves the cart a second time in the same tick, that move is vanilla. |

Why the first one cancels: a wrapper around the call of `pushOtherMinecart` would be friendlier, but it runs before vanilla has decided about the
pair, so the facing check would have to be copied. Wrapping the hand-over itself means eight separate calls. The other hooks can be combined
with hooks of other mods at the same place.

If another mod replaces one of these places, the game still starts. `Hooks` looks at the finished classes; if one of the four main hooks is not called there, no cart
is ever linked and the log says so once. If another mod stops a move half way, that cart is let go.

Mods that link carts themselves (reasoning, not tested on Fabric): their carts are usually vanilla types, so both mods may act on one cart. While a cart is
linked here, speed given to it by the other mod is only seen as a push: forward it is ignored, backward it can end the link. Position changes
are accepted; over 2.5 blocks from the leader the link ends.

## Differences to the NeoForge version

The rules, the numbers and the two mixins are the same. NeoForge changes some minecart code of the game, Fabric does not. The compiled classes of both were compared at every place that
is hooked or called here:

| Place | NeoForge | Game with Fabric | Here |
|---|---|---|---|
| `AbstractMinecart.pushOtherMinecart` | - | the same instructions, one jump turned round | both hooks unchanged |
| `OldMinecartBehavior.tick` | activator rail: any `PoweredRailBlock` that says so | only `minecraft:activator_rail` | hook unchanged, it is at the head |
| `OldMinecartBehavior.moveAlongTrack` | powered rail: any `PoweredRailBlock`; shape from `getRailDirection` | only `minecraft:powered_rail`; shape from the block state | hooks unchanged, there is one call of `move` in both |
| shape of a rail | `BaseRailBlock.getRailDirection(state, level, pos, cart)` | does not exist | `state.getValue(rail.getShapeProperty())`, the same for the four normal rails |
| `MinecartFurnace.push`, `exits`, `getBehavior`, `getCurrentBlockPosOrRailBelow`, `isFurnace` | public | public | no accessor or access widener needed |
| data on a cart | attachment, registered in a registry | attachment of Fabric API | the same name and content; it is saved under `fabric:attachments` instead of `neoforge:attachments` |
| cart goes to another dimension | the new cart reads the saved data | Fabric API also hands over the live object of the old cart | a small event handler replaces it by a fresh link with the same leader |

A world that moves from NeoForge to Fabric loses the links. The carts are then linked again as soon as they touch on a straight.
