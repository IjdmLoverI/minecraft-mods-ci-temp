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
| a mod forbids the cart to use rails (`setCanUseRail`, only with Forge) | free | `cart_may_not_use_rails` |
| more than 2.5 blocks to the leader, sideways or in height | free | `end_large_gap`, `leader_far_above` |
| the leader took another branch at a switch | free as soon as the gap is over 2.5 | `end_other_branch` |
| the leader comes back towards the cart (refuelled from the front, pushed back) | free | `end_refuelled_from_the_front` |
| the cart in front lost its own leader | free | all of the above |

A blocked train is not an end: the carts wait and go on together when the block is gone (`blocked_and_freed`).

A freed cart keeps the speed it really had. If it still touches the train, vanilla may pull it again and it follows again.

## Saving

The leader's UUID is saved with the cart (as a Forge capability, under `ForgeCaps`, `furnaceminecartfix:follows`). It is needed: after a restart in a curve or on a
slope the carts do not touch in the way vanilla asks for. While the leader is not loaded the cart is an ordinary cart. The same is true
while the leader is in another dimension (`another_dimension_and_back`). A cart without a leader saves an empty tag there.

A saved link can be damaged or edited. Damaged data is dropped with a line in the log. A leader is only accepted if it is not
already behind the cart, so links never form a ring (`ring_in_the_save`, `ring_made_while_it_runs`, `follows_itself`, `damaged_data`).

## Where it hooks into the game

Two mixins, nothing is overwritten or redirected, all names are prefixed.

| Mixin | Hook | Why |
|---|---|---|
| `AbstractMinecartMixin` | `pushOtherMinecart`, before the first `isFurnace()`, cancellable | The first point after vanilla has accepted the pair. Links start here; for two carts of one train the hand-over of speed is skipped. |
| | `pushOtherMinecart`, result of `Math.abs` | How much the cart faces the other one. Set to 1 for a cart that was just placed across its rail, and only if the two become a train. The other four hooks work without it, so it is not one of those that switch the fix off. |
| `OldMinecartBehaviorMixin` | `tick`, head | Is the cart still pulled? Points its speed along the train. |
| | `moveMinecartOnRail`, argument of `move` | Another length of the step for a pulled cart. Direction, slopes, powered rails and collisions stay vanilla. |
| | `moveAlongTrack`, return | Stores the real speed. If another mod moves the cart a second time in the same tick, that move is vanilla. |

Why the first one cancels: a wrapper around the call of `pushOtherMinecart` would be friendlier, but it runs before vanilla has decided about the
pair, so the facing check would have to be copied. Wrapping the hand-over itself means eight separate calls. The other hooks can be combined
with hooks of other mods at the same place.

If another mod replaces one of these places, the game still starts. `Hooks` looks at the finished classes; if one of the four main hooks is not called there, no cart
is ever linked and the log says so once. The same if nothing calls `moveMinecartOnRail` any more (`-Pbreak=along`). If another mod stops a move half way, that cart is let go.

Mods that link carts themselves (reasoning, not tested on Forge): their carts are usually vanilla types, so both mods may act on one cart. While a cart is
linked here, speed given to it by the other mod is only seen as a push: forward it is ignored, backward it can end the link. Position changes
are accepted; over 2.5 blocks from the leader the link ends.

## Differences to the NeoForge version

The rules, the numbers and the two mixins are the same. Both loaders change some minecart code of the game:

| Place | NeoForge | Forge 66.1.13 | Unmodified game | Here |
|---|---|---|---|---|
| `AbstractMinecart.pushOtherMinecart` | not changed | not changed | - | both hooks unchanged |
| `OldMinecartBehavior.tick` | activator rail: any `PoweredRailBlock` that says so | the same, and only if `canUseRail()` | only `minecraft:activator_rail` | hook unchanged, it is at the head; a cart that may not use rails counts as off the rails |
| `moveAlongTrack`, powered rails, shape of the rail | any `PoweredRailBlock`; `getRailDirection` | the same, and `onMinecartPass`, `shouldDoRailFunctions` (always true), `getSlopeAdjustment` (the number of the game) | the blocks of the game, their block state | the return hook unchanged |
| the call of `move` for a cart on a rail | in `moveAlongTrack` | in a new method `moveMinecartOnRail`, the same numbers; only `moveAlongTrack` calls it | in `moveAlongTrack` | the hook for the length of the step is in `moveMinecartOnRail` |
| `comeOffTrack` | not changed | speed limits in the air, the same unless a mod sets them | - | not hooked |
| code that moves a cart | the game's | a mod can put its own in place (`setBehaviorFactory`) | - | such carts are left alone, as on NeoForge |
| shape of a rail in `Link` | `getRailDirection` | the same method | - | unchanged |
| data on a cart | attachment, saved under `neoforge:attachments` | capability, saved under `ForgeCaps` | - | `SavedLink` with the same name and content |
| data of a removed cart | still there | Forge hides the capabilities of a removed cart | - | `SavedLink` is found by a map with weak keys, because the cart behind a broken one needs to know whom that one followed (`end_cart_broken`) |
| MixinExtras | part of the loader | part of the loader (0.5.4) | - | the same annotations |
| players without the mod | nothing to do | `displayTest="IGNORE_ALL_VERSION"` | - | no red cross in the server list |

A world that moves from NeoForge to Forge loses the links. The carts are then linked again as soon as they touch on a straight.
