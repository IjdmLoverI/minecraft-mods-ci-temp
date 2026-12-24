# Furnace Minecart Fix

For Minecraft Java 26.3 with Fabric. It fixes two bugs of furnace minecarts that pull other carts:

- carts came off the train in curves and turns;
- on slopes the furnace minecart lost its place at the front and the other carts drove through it.

With the mod a train that holds together on a straight track also stays whole and in order in curves and on slopes. Nothing else is added:
no items, no commands, no settings.

## Install

It needs two files in `mods`: this mod and [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3.

Prism Launcher:

1. Open the instance (Minecraft 26.3), Edit > Version. If there is no Fabric Loader in the list: Install Loader > Fabric, version 0.20.1 or newer.
2. Edit > Mods > Add file, choose the Fabric API jar (`fabric-api-0.170.0+26.3.jar` or newer for 26.3). Skip this if it is already there.
3. Add file again, choose `furnaceminecartfix-fabric-26.3-1.0.0.jar`.

On a server with Fabric Loader put both jars into the `mods` folder of the server. The mod only works on the server side, so players can join without
it. In single player it goes into your own instance.

## How a train starts

1. Put the carts on the track so that they touch, one per rail, with the furnace minecart in front. A block behind the last cart, at the end of the
   track, keeps them together, also if they stand there for a while.
2. Right click the furnace minecart with coal or charcoal, standing behind it or beside the train.

Tested with 1 to 4 carts behind the furnace minecart, in all four directions, over a short hill and through a half turn: every train stayed whole.

On an open track without a block behind the last cart, as in the normal game:

- Fuel it right away. Carts that stand push each other a little apart, and then the furnace minecart leaves without them.
- Place the furnace minecart first. If it was placed last, a train of 3 or more carts can lose the last ones right at the start.
- Carts that do not touch may be left behind.

## What stays as it was

- speed and fuel use of the furnace minecart (one exception below);
- every cart and train without a furnace minecart at the front;
- a furnace minecart alone, one that pushes carts, and carts in front of one;
- hits and pushes: a strong enough push still knocks a cart off the train.

Three things are different, because a pulled cart now really follows:

- Carts that were just placed on a north-south track are pulled right away, as on an east-west track, and on an open track they start even more
  reliably. In the normal game a cart faces east until it has moved, so there the furnace minecart leaves without them.
- A train of 5 or 8 touching carts with the furnace minecart placed first now survives the start on a flat straight track. The normal game loses the
  last carts there.
- If you stand almost inside the furnace minecart when you fuel it (0.05 blocks from its middle), the pull is very weak. The normal game loses the carts
  and the furnace minecart drives on alone. Now it keeps them and gets about a third less far. From 1 block away there is no difference.

## Other mods

Only the normal minecarts, the normal furnace minecart and the four normal rails are touched. Left alone, so they behave as without this mod:

- carts and furnace carts of other mods (a data pack can add carts to the entity type tag `furnaceminecartfix:pulled`);
- rails of other mods: the pulling fix ends where they begin;
- carts whose movement another mod has replaced.

The fix uses five places in the code of the game. If another mod replaces that code so that one of the four main ones is missing, the fix switches
itself off with one line in the log, and furnace minecarts are as in the normal game. It does not notice other changes.

It was tested with Fabric Loader 0.20.1 and Fabric API 0.170.0+26.3, without other mods.

In general a cart that is linked by another mod and also pulled by a furnace minecart is moved by both mods. If that looks wrong, use only one of
them for that train.

## Limits

- The experimental "Minecart Improvements" feature works differently and is not touched. Furnace minecarts do not pull there at all.
- A furnace minecart that pushes carts through hairpin turns right after each other: the normal game sometimes throws a cart behind it or turns the
  furnace minecart round. From then on the cart is behind it and is pulled.
- A furnace minecart that drives through the curve of a switch from the side where that curve has no rail can take along a cart that is parked on the
  first rail of the branch. In the normal game that cart stays there or is only knocked onto the main track.
- TNT minecarts may still explode when they bump into the cart in front in a curve. In the normal game they explode as soon as a furnace
  minecart pulls them.
- If you remove the mod, the world opens normally and the bugs are back. The log then has one harmless line per pulled cart and one
  about a missing data pack.

When a cart follows and when it is let go is written down in `docs/rules.md`, the measurements are in `docs/reproduction.md`.

## Build

JDK 25 or newer, then `./gradlew build`. The jar is in `build/libs`. `./gradlew runGameTestServer` runs the tests without opening a window.

MIT license.
