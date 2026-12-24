# Furnace minecart trains in the unmodified game

Minecraft 26.3, headless game test server, ordinary server ticks. Real rails, real furnace minecart, fuelled by a
right click with coal. Everything here is measured unless it says "reasoning".

The tables were measured with the NeoForge version (NeoForge 26.3.0.119) and are kept here. The game with Fabric moves carts in the same way: the 196
scenes that were recorded there without the mod (`src/gametest/resources/baseline`) came out the same in every bit with Fabric and without the mod.
What was run again with Fabric is listed at the end, under "Measured again with Fabric".

    ./gradlew runGameTestServer                      reproduction tests and controls
    ./gradlew runGameTestServer -Pprobe=false        the same with no change at all to the minecart classes
    ./gradlew runGameTestServer -Pmode=trace         one file per setup in build/minecart, one line per tick
    ./gradlew runGameTestServer -Pmode=sweep         the big grid (also: starts, factors, without)
    ... -Pexperimental=true                          with the minecart experiment on
    python tools/tables.py                           the tables below

"Whole" = at the end no gap between neighbours is over 2 blocks of rail, nobody changed places, nobody left the rails, the train still moves.
Track words: S14 = 14 straight, L / R = curve, U5 / D5 = 5 slopes up / down, O = closed loop; the list is in `Cases.java`.
Setups: 1, 3, 5 carts; empty, with a pig, chest; 0.98 / 1.0 / 1.15 blocks apart; player 1.0 or 2.5 blocks behind; furnace cart placed first or
last; four directions; all left/right. The watching mixins do not change the result (same table with and without them).

## What pulling is

There is no link between carts. Every tick each cart looks for carts whose box touches its own box grown by 0.2 sideways (not up or down).
For such a pair the furnace cart hands its speed vector to the other cart (0.2 x own + furnace speed, plus a push of up to 0.05 apart), two
normal carts share their mean. The handed speed is far over the limit: about 3 blocks per tick for a player 2 blocks behind. A cart then moves
at most 0.4 per tick on each axis, a furnace cart 0.2. On a straight the follower is only held back by bumping into the cart in front.
As soon as nothing touches, nothing pulls.

## A: curves

One empty cart, 1.0 apart, `S14 L S40`, facing east (`curve_L`), position s in blocks of rail, v = stored speed, v along = its part along the rail:

| tick | furnace cart | follower | what happened |
|---|---|---|---|
| 28 | S s=13.90 | S s=12.92 v 3.23 along +3.23 | normal, gap 0.98 |
| 30 | curve s=14.35 | S s=13.27 v 0.00 | bumped, the pair's second push refused (0.71 < 0.8) |
| 31 | curve s=14.64 | S s=13.47 v 3.24 along +2.28 | gets the diagonal speed of the furnace cart |
| 32 | S s=14.86 | S s=13.67 v 3.26 along **-0.035** | nearly all of it is sideways, the 0.05 push makes the rest negative |
| 33 | S s=15.06 | S s=13.27 along **-1.92** | the rail turns the whole 3.26 into speed *backwards* |
| 34+ | goes on | 0.4 per tick backwards | gap over 2, never comes back |

With 3 or more carts there is a second way: the follower does get into the curve, moves 0.4 on both axes (0.57 per tick, the curve is 0.71 long),
flies over the corner and leaves the rails.

## B: slopes

One empty cart, `S14 U3 S40` (`up3`):

| tick | furnace cart | follower | |
|---|---|---|---|
| 31 | s=14.50 y=0.56 | s=13.52 y=0.06 | gap 0.98, held back by bumping |
| 32 | s=14.70 y=0.76 | s=13.92 y=0.06 | 0.70 higher than the follower: the boxes no longer meet, it moves 0.4 instead of 0.2 |
| 33-35 | s=14.90-15.30 | s=14.32-15.12 | drives into the furnace cart (boxes overlap, so nothing stops it) and is pushed on |
| 36 | s=15.50 | s=15.52 | **passes it**; the furnace cart is now last |
| 38+ | 0.2 per tick | 0.4 per tick | gone |

Down (`down3`): at tick 32 the furnace cart is 0.70 lower. The follower had just bumped (speed 0) and no longer gets a push: it stops at the edge.
With 3 or more carts the ones behind push it over the edge, it then runs through the furnace cart as above.

Second reading, "the furnace cart turns round": not seen. In all 12960 runs of the grid its push was never against the track, it never moved
backwards and its `flipped` never changed.

## Every track, unmodified game (12960 runs, % of runs)

| track | runs | whole | runs whose start holds on the straight | whole | carts left behind | furnace cart lost the front | cart off the rails | push reversed | furnace cart flipped |
|---|---|---|---|---|---|---|---|---|---|
| straight | 432 | 47 | 204 | 100 | 0 | 0 | 0 | 0 | 0 |
| curve_L | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| curve_R | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| uturn_L | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| uturn_R | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| snake_L | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| snake_R | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| oval_L | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| oval_R | 432 | 0 | 204 | 0 | 100 | 0 | 29 | 0 | 0 |
| tight_uturn_L | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| tight_uturn_R | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| diagonal_L | 432 | 40 | 204 | 84 | 16 | 0 | 0 | 0 | 0 |
| diagonal_R | 432 | 40 | 204 | 84 | 16 | 0 | 0 | 0 | 0 |
| up1 | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| up3 | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| up10 | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| down1 | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| down3 | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| down10 | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| hill | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| valley | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| peak | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| curve_up_L | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| curve_up_R | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| up_curve_L | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| up_curve_R | 432 | 0 | 204 | 0 | 100 | 100 | 0 | 0 | 0 |
| curve_down_L | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| curve_down_R | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| down_curve_L | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |
| down_curve_R | 432 | 0 | 204 | 0 | 100 | 29 | 0 | 0 | 0 |

## Straight track by start, unmodified game (% whole after 120 blocks)

| carts | tick order | 0.98 apart | 1.0 apart | 1.15 apart |
|---|---|---|---|---|
| 1 | furnace cart placed first | 100 | 100 | 100 |
| 1 | furnace cart placed last | 100 | 100 | 100 |
| 3 | furnace cart placed first | 100 | 100 | 0 |
| 3 | furnace cart placed last | 17 | 17 | 0 |
| 5 | furnace cart placed first | 0 | 17 | 0 |
| 5 | furnace cart placed last | 0 | 0 | 0 |

## Ways to start, 3 carts, unmodified game (5760 runs, % whole; for pushing only 'whole' matters)

| start | carts face | line | straight | curve_L | curve_R | up3 | down3 |
|---|---|---|---|---|---|---|---|
| furnace cart behind, pushing | east, just placed | E/W | 0 | 0 | 0 | 0 | 0 |
| furnace cart behind, pushing | along the rail | E/W | 0 | 0 | 0 | 0 | 0 |
| fuelled at once | east, just placed | E/W | 22 | 0 | 0 | 0 | 0 |
| fuelled at once | along the rail | E/W | 22 | 0 | 0 | 0 | 0 |
| stand 40 ticks | east, just placed | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | east, just placed | E/W | 61 | 14 | 14 | 7 | 6 |
| stand 40 ticks | along the rail | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | along the rail | E/W | 61 | 14 | 14 | 7 | 6 |
| furnace cart behind, pushing | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| furnace cart behind, pushing | along the rail | N/S | 0 | 0 | 0 | 0 | 0 |
| fuelled at once | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| fuelled at once | along the rail | N/S | 22 | 0 | 0 | 0 | 0 |
| stand 40 ticks | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | east, just placed | N/S | 67 | 0 | 0 | 0 | 0 |
| stand 40 ticks | along the rail | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | along the rail | N/S | 61 | 14 | 14 | 7 | 6 |

## The same with the minecart experiment on (5760 runs, % whole; for pushing only 'whole' matters)

| start | carts face | line | straight | curve_L | curve_R | up3 | down3 |
|---|---|---|---|---|---|---|---|
| fuelled at once | east, just placed | E/W | 0 | 0 | 0 | 0 | 0 |
| fuelled at once | along the rail | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks | east, just placed | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | east, just placed | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks | along the rail | E/W | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | along the rail | E/W | 0 | 0 | 0 | 0 | 0 |
| furnace cart behind, pushing | east, just placed | E/W | 97 | 68 | 68 | 3 | 33 |
| furnace cart behind, pushing | along the rail | E/W | 97 | 68 | 68 | 3 | 33 |
| fuelled at once | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| fuelled at once | along the rail | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | along the rail | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks, last cart shoved | east, just placed | N/S | 0 | 0 | 0 | 0 | 0 |
| stand 40 ticks | along the rail | N/S | 0 | 0 | 0 | 0 | 0 |
| furnace cart behind, pushing | along the rail | N/S | 97 | 68 | 68 | 3 | 33 |
| furnace cart behind, pushing | east, just placed | N/S | 97 | 68 | 68 | 3 | 33 |

## One cause removed at a time, 1 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| vanilla | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 25 |
| nodot | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 25 |
| reach | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 25 |
| tall | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 50 |
| slow | 100 / 0 | 100 / 0 | 50 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| calm | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 67 | 0 / 0 | 0 / 44 | 0 / 17 |
| along | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 75 |
| along+nodot | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 75 |
| along+calm | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 75 |
| along+calm+nodot | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 0 | 0 / 67 | 0 / 75 |
| calm+slow | 100 / 0 | 100 / 0 | 50 / 0 | 56 / 0 | 100 / 0 | 0 / 0 | 50 / 0 |
| slow+tall | 100 / 0 | 100 / 0 | 50 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| calm+nodot | 100 / 0 | 0 / 0 | 50 / 0 | 0 / 67 | 0 / 0 | 0 / 44 | 0 / 17 |
| along+slow | 100 / 0 | 100 / 0 | 100 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| along+nodot+slow | 100 / 0 | 100 / 0 | 100 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| along+nodot+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+calm+nodot+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |

## One cause removed at a time, 3 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| vanilla | 58 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| nodot | 58 / 0 | 0 / 0 | 4 / 0 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| reach | 100 / 0 | 0 / 0 | 44 / 38 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| tall | 58 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| slow | 58 / 0 | 58 / 0 | 29 / 0 | 53 / 0 | 58 / 0 | 58 / 0 | 40 / 0 |
| calm | 0 / 0 | 0 / 0 | 0 / 8 | 0 / 67 | 0 / 78 | 0 / 72 | 0 / 46 |
| along | 58 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+nodot | 58 / 0 | 0 / 0 | 29 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+calm | 58 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+calm+nodot | 58 / 0 | 0 / 0 | 29 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| calm+slow | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 |
| slow+tall | 58 / 0 | 58 / 0 | 29 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 |
| calm+nodot | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 67 | 0 / 78 | 0 / 72 | 0 / 38 |
| along+slow | 58 / 0 | 58 / 0 | 58 / 0 | 53 / 0 | 58 / 0 | 58 / 0 | 44 / 0 |
| along+nodot+slow | 58 / 0 | 58 / 0 | 58 / 0 | 53 / 0 | 58 / 0 | 58 / 0 | 44 / 0 |
| along+nodot+slow+tall | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 |
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+calm+nodot+slow+tall | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 | 58 / 0 |

## One cause removed at a time, 5 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| vanilla | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| nodot | 8 / 0 | 0 / 0 | 0 / 0 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| reach | 25 / 0 | 0 / 0 | 25 / 38 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| tall | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| slow | 8 / 0 | 8 / 0 | 4 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 6 / 0 |
| calm | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 67 | 0 / 56 | 0 / 67 | 0 / 42 |
| along | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+nodot | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+calm | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+calm+nodot | 8 / 0 | 0 / 0 | 0 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| calm+slow | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 |
| slow+tall | 8 / 0 | 8 / 0 | 4 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 |
| calm+nodot | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 67 | 0 / 56 | 0 / 67 | 0 / 29 |
| along+slow | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 6 / 0 |
| along+nodot+slow | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 6 / 0 |
| along+nodot+slow+tall | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 |
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 92 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+calm+nodot+slow+tall | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 | 8 / 0 |

## All causes removed, and all but one, 1 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+nodot+reach+tall | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+nodot+reach+slow | 100 / 0 | 100 / 0 | 100 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| along+nodot+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 50 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+reach+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| reach+slow+tall | 100 / 0 | 100 / 0 | 50 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| reach+slow | 100 / 0 | 100 / 0 | 50 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |

## All causes removed, and all but one, 3 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+nodot+reach+tall | 100 / 0 | 0 / 0 | 50 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+nodot+reach+slow | 100 / 0 | 100 / 0 | 100 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| along+nodot+slow+tall | 33 / 0 | 33 / 0 | 33 / 0 | 33 / 0 | 33 / 0 | 33 / 0 | 33 / 0 |
| nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 50 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+reach+slow+tall | 100 / 0 | 46 / 0 | 96 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 69 / 0 |
| reach+slow+tall | 100 / 0 | 29 / 0 | 50 / 0 | 100 / 0 | 100 / 0 | 100 / 0 | 56 / 0 |
| reach+slow | 100 / 0 | 29 / 0 | 50 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 46 / 0 |

## All causes removed, and all but one, 5 cart(s) (% whole / % furnace cart lost the front)

| mode | straight | curves | tight U, diagonal | up | down | hills | curve + slope |
|---|---|---|---|---|---|---|---|
| along+nodot+reach+slow+tall | 100 / 0 | 100 / 0 | 92 / 0 | 97 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+nodot+reach+tall | 50 / 0 | 0 / 0 | 25 / 50 | 0 / 100 | 0 / 100 | 0 / 100 | 0 / 100 |
| along+nodot+reach+slow | 100 / 0 | 100 / 0 | 92 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 75 / 0 |
| along+nodot+slow+tall | 25 / 0 | 25 / 0 | 23 / 0 | 25 / 0 | 25 / 0 | 25 / 0 | 25 / 0 |
| nodot+reach+slow+tall | 100 / 0 | 92 / 0 | 50 / 0 | 97 / 0 | 100 / 0 | 100 / 0 | 100 / 0 |
| along+reach+slow+tall | 100 / 0 | 90 / 0 | 92 / 0 | 97 / 0 | 100 / 0 | 100 / 0 | 88 / 0 |
| reach+slow+tall | 100 / 0 | 69 / 0 | 50 / 0 | 97 / 0 | 100 / 0 | 100 / 0 | 81 / 0 |
| reach+slow | 100 / 0 | 69 / 0 | 50 / 0 | 89 / 0 | 100 / 0 | 100 / 0 | 60 / 0 |

Modes (test-only switches): `slow` = carts of the train go at most as fast as the furnace cart; `tall` = the contact box also grows 0.8 up and down;
`reach` = it grows 0.8 sideways instead of 0.2; `along` = speed is handed over along the rail, not as a vector; `nodot` = no facing check;
`calm` = stored speed of a cart is cut to 0.4. Grid of `factors`: east, 1.0 apart. Grid of `without`: east and north, 1.0 and 1.15 apart.

# With the mod

The same tests, unchanged, now pass. `./gradlew runGameTestServer -Pvanilla` runs them without the mixins of the mod and shows the old failures.

    ./gradlew runGameTestServer -Pmode=compare       setups without a pulled cart against the recording of the unmodified game
    ./gradlew runGameTestServer -Pmode=stories       what happens to a train, see rules.md
    ./gradlew runGameTestServer -Pmode=shoves        pushes against a pulled cart (compare with -Pvanilla)
    ./gradlew runGameTestServer -Pmode=fuel          distance on a piece of coal
    ./gradlew runGameTestServer -Pmode=load -Ponly=crowd    tick time (also trains, long)
    ./gradlew runGameTestServer -Pbreak=step         the same tests while "another mod" has replaced a place we hook into
    ./gradlew runGameTestServer -Pbreak=twice        a train while "another mod" moves every cart twice in a tick
    ./gradlew runGameTestServer -Pmode=starts        ways to start a train
    ./gradlew runGameTestServer -Pmode=deadend       trains from a dead end
    python tools/compare.py vanilla_folder fixed_folder     the tables below, tools/starts.py for the ways to start

## Unchanged setups

196 setups without a pulled cart (35776 ticks) are the same as in the unmodified game in every bit of position, speed and rotation: furnace cart
alone, also with a weak push and with the fuel running out; every kind of cart alone; trains without a furnace cart; a pushing furnace cart, also in
hairpin turns; a furnace cart without fuel that is hit or leads; a cart on a siding and on the next line; two lines side by side and crossing; head-on;
carts, furnace carts and rails of another mod. With the minecart experiment on, 207 setups are the same, there also with a furnace cart in front.

In 5 of them, all with 3 to 6 carts pushed through hairpins, only the time until a certain tick is compared: there the unmodified game throws a pushed cart
behind the furnace cart or turns the furnace cart round. From then on a cart is behind it, and the mod pulls it.

## Trains

17280 runs each. Starts that hold on the straight in the unmodified game: 204 of 576, with the mod 304, lost by the mod 0. Of the starts that hold on the straight with the mod, 9120 of 9120 runs over all tracks stay whole.
In the table: the starts that hold in the unmodified game, % of runs.

| track | whole before | whole after | furnace cart lost the front before | after | off the rails before | after |
|---|---|---|---|---|---|---|
| curve_L | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| curve_R | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| curve_down_L | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| curve_down_R | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| curve_up_L | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| curve_up_R | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| diagonal_L | 84.3 | 100.0 | 0.0 | 0.0 | 0.0 | 0.0 |
| diagonal_R | 84.3 | 100.0 | 0.0 | 0.0 | 0.0 | 0.0 |
| down1 | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| down10 | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| down3 | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| down_curve_L | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| down_curve_R | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| hill | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| oval_L | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| oval_R | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| peak | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| snake_L | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| snake_R | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| straight | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 | 0.0 |
| tight_uturn_L | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| tight_uturn_R | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |
| up1 | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| up10 | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| up3 | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| up_curve_L | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| up_curve_R | 0.0 | 100.0 | 100.0 | 0.0 | 0.0 | 0.0 |
| uturn_L | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| uturn_R | 0.0 | 100.0 | 0.0 | 0.0 | 29.4 | 0.0 |
| valley | 0.0 | 100.0 | 29.4 | 0.0 | 0.0 | 0.0 |

## Start on a flat straight

Not part of the request, but changed: % of trains whole after 120 blocks. In vanilla the speed handed over gets smaller from cart to cart, so the
fourth and later carts are left behind. A linked cart gets the full step. Carts too far apart (1.15) are still not picked up behind the first one.

| carts | placed first | spacing | before | after |
|---|---|---|---|---|
| 1 | furnace cart | 0.98 | 100.0 | 100.0 |
| 1 | furnace cart | 1.0 | 100.0 | 100.0 |
| 1 | furnace cart | 1.15 | 100.0 | 100.0 |
| 1 | last cart | 0.98 | 100.0 | 100.0 |
| 1 | last cart | 1.0 | 100.0 | 100.0 |
| 1 | last cart | 1.15 | 100.0 | 100.0 |
| 3 | furnace cart | 0.98 | 100.0 | 100.0 |
| 3 | furnace cart | 1.0 | 100.0 | 100.0 |
| 3 | furnace cart | 1.15 | 0.0 | 0.0 |
| 3 | last cart | 0.98 | 16.7 | 33.3 |
| 3 | last cart | 1.0 | 16.7 | 33.3 |
| 3 | last cart | 1.15 | 0.0 | 0.0 |
| 5 | furnace cart | 0.98 | 0.0 | 100.0 |
| 5 | furnace cart | 1.0 | 16.7 | 100.0 |
| 5 | furnace cart | 1.15 | 0.0 | 0.0 |
| 5 | last cart | 0.98 | 0.0 | 0.0 |
| 5 | last cart | 1.0 | 0.0 | 0.0 |
| 5 | last cart | 1.15 | 0.0 | 0.0 |
| 8 | furnace cart | 0.98 | 0.0 | 100.0 |
| 8 | furnace cart | 1.0 | 0.0 | 100.0 |
| 8 | furnace cart | 1.15 | 0.0 | 0.0 |
| 8 | last cart | 0.98 | 0.0 | 0.0 |
| 8 | last cart | 1.0 | 0.0 | 0.0 |
| 8 | last cart | 1.15 | 0.0 | 0.0 |

## Ways to start

3 carts, 0.98 to 1.3 apart, all directions, furnace cart placed first or last, carts turned along the rail or just placed. Whole trains before /
after:

| start | straight | curve_L | curve_R | up3 | down3 |
|---|---|---|---|---|---|
| fuelled at once | 48 / 108 of 288 | 0 / 108 of 288 | 0 / 108 of 288 | 0 / 108 of 288 | 0 / 108 of 288 |
| stood 40 ticks | 0 / 42 of 288 | 0 / 42 of 288 | 0 / 42 of 288 | 0 / 42 of 288 | 0 / 42 of 288 |
| stood 40 ticks, last cart nudged | 180 / 204 of 288 | 30 / 198 of 288 | 30 / 198 of 288 | 15 / 204 of 288 | 12 / 204 of 288 |

No start is lost by the mod. On an open line a train that stands drifts apart, then the furnace cart leaves alone, before and after. The 42 that hold are
carts that were just placed on a north-south line: they face across it and do not push each other apart. Nudging the last cart (0.05 blocks per
tick) connects them. Of the 354 starts that hold on the straight with the mod, 12 of 1416 runs on the other tracks are not whole: there the
nudged last cart, always pushed in the first direction, had not reached the train before the curve.

## From a dead end

The way players build it (`-Pmode=deadend`): the last cart stands against a block at the end of the track, 1 to 4 carts that were just placed touch,
the furnace cart in front. Hills of 2 and 3 slopes, a half turn to either side with 3 rails between its curves, and both on one line. Four directions, fuelled at
once, after 2 or after 10 seconds, player behind the train or beside it, furnace cart placed first or last.

| | whole, unmodified game | whole, with the mod |
|---|---|---|
| 1728 runs | 0 | 1728 |

## Distance on fuel

Blocks, before / after. A push of 0.05 (the player almost inside the cart) is too weak to pull in vanilla: the first cart is lost after 36
ticks and the furnace cart drives off alone. With the mod it keeps its carts and gets about a third less far. In curves and on hills the vanilla numbers
are those of a furnace cart that has lost its train.

| track | player stands | furnace cart alone | 1 cart | 3 | 5 | 8 |
|---|---|---|---|---|---|---|
| straight, a third of a piece of coal | 0.05 behind | 242.5 / 242.5 | 241.9 / 163.6 | 241.2 / 163.2 | 240.2 / 163.0 | 238.6 / 162.9 |
| straight, a third of a piece of coal | 1.0 behind | 250.7 / 250.7 | 244.7 / 244.8 | 244.3 / 244.4 | 244.3 / 244.3 | 244.3 / 244.1 |
| straight, a third of a piece of coal | 2.5 behind | 250.7 / 250.7 | 244.7 / 244.8 | 244.3 / 244.4 | 244.1 / 244.3 | 244.1 / 244.1 |
| oval, one piece | 0.05 behind | 720.6 / 720.6 | 717.1 / 487.6 | 708.6 / 487.2 | 702.3 / 487.0 | 690.5 / 487.0 |
| oval, one piece | 1.0 behind | 734.8 / 734.8 | 731.7 / 728.9 | 493.0 / 728.5 | 374.8 / 728.4 | 727.7 / 728.4 |
| oval, one piece | 2.5 behind | 734.8 / 734.8 | 731.2 / 728.9 | 734.6 / 728.5 | 732.0 / 728.4 | 728.3 / 728.4 |
| oval with hills, one piece | 0.05 behind | 710.0 / 710.0 | 698.1 / 484.7 | 690.6 / 484.6 | 678.3 / 484.1 | 667.8 / 484.0 |
| oval with hills, one piece | 1.0 behind | 730.5 / 730.5 | 731.2 / 728.4 | 616.4 / 728.1 | 728.4 / 727.9 | 731.6 / 727.9 |
| oval with hills, one piece | 2.5 behind | 730.5 / 730.5 | 731.2 / 728.4 | 616.4 / 728.1 | 69.5 / 727.9 | 394.6 / 727.9 |

## Pushes

126 pushes were run: a pulled cart (1st, 2nd or 3rd of 3) got 0.25 to 4 blocks per tick once, or 0.05 to 0.5 in every tick for two seconds, with the player
0.3, 1 or 2 blocks behind the furnace cart when it was fuelled.

- Normal pull (1 or 2 blocks, 84 pushes): in 73 the same number of carts stays with the train as in vanilla. The others are pushes no player can give
  (2.5 and more at once, or 0.5 in every tick): the middle cart is torn off where vanilla catches it, and the last cart takes no other cart with it
  where vanilla loses two.
- Weak pull (0.3 blocks, 42 pushes): only 19 match. In all of the other 23 the mod keeps more carts, because vanilla loses one with such a
  weak pull even without a push.

## Evenness

Blocks of rail per tick for the pulled carts, worst run, before / after.

| track | runs before / after | largest step | largest change between two ticks | backward steps | gap |
|---|---|---|---|---|---|
| curve_L | 0 / 304 | - / 0.400 | - / 0.256 | - / 0 | - / 0.917-1.39 |
| curve_R | 0 / 304 | - / 0.400 | - / 0.256 | - / 0 | - / 0.917-1.39 |
| curve_down_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.903-1.70 |
| curve_down_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.903-1.70 |
| curve_up_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.859-1.70 |
| curve_up_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.859-1.70 |
| diagonal_L | 172 / 304 | 0.533 / 0.400 | 0.400 / 0.383 | 2 / 0 | 0.000-1.72 / 0.817-1.76 |
| diagonal_R | 172 / 304 | 0.533 / 0.400 | 0.400 / 0.383 | 2 / 0 | 0.000-1.72 / 0.817-1.76 |
| down1 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| down10 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| down3 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| down_curve_L | 0 / 304 | - / 0.400 | - / 0.258 | - / 0 | - / 0.768-1.38 |
| down_curve_R | 0 / 304 | - / 0.400 | - / 0.258 | - / 0 | - / 0.768-1.38 |
| hill | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| oval_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.891-1.75 |
| oval_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.891-1.75 |
| peak | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| snake_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.824-1.75 |
| snake_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.824-1.75 |
| straight | 204 / 304 | 0.274 / 0.200 | 0.134 / 0.000 | 0 / 0 | 0.980-1.31 / 1.000-1.30 |
| tight_uturn_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.529-1.74 |
| tight_uturn_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.529-1.74 |
| up1 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| up10 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| up3 | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |
| up_curve_L | 0 / 304 | - / 0.400 | - / 0.256 | - / 0 | - / 0.917-1.39 |
| up_curve_R | 0 / 304 | - / 0.400 | - / 0.256 | - / 0 | - / 0.917-1.39 |
| uturn_L | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.903-1.52 |
| uturn_R | 0 / 304 | - / 0.400 | - / 0.400 | - / 0 | - / 0.903-1.52 |
| valley | 0 / 304 | - / 0.200 | - / 0.000 | - / 0 | - / 1.000-1.30 |

## Tick time

Whole server tick with 400 carts, three or two runs each, before / after: crowd without a furnace cart 2.0, 2.6 / 2.4, 2.3 ms; 100 trains 4.3, 4.1, 5.8 / 3.9, 3.6, 3.5 ms;
one train of 299 carts 1.9, 1.8 / 1.7, 1.9 ms (in vanilla it falls apart). The differences are noise.

## What a player sees

Measured with the NeoForge version. `tools/client/run.sh` is ported, but was not run with Fabric yet.

A real client on a hidden screen (`tools/client/run.sh`, about 22 frames per second, software rendering) joined a real server with the built jar. The
client did not have the mod. Furnace cart, minecart, chest and hopper cart through a curve and over a hill with 5 slopes up and down:

| | backward frames | gap in the curve | gap on the hill |
|---|---|---|---|
| server with the mod, client without | 0 | 0.87-1.18 | 1.00 |
| server without the mod, client with it | 3 | up to 37, one cart off the rails | up to 59, the furnace cart is overtaken |

A client that follows the vanilla protocol and announces no mod channels also gets into the game on a server with Fabric API and this mod (measured
with Fabric).

## Save and restart

Measured with Fabric (`tools/server/check.sh`): the server launcher from fabricmc.net with only the built jar and the Fabric API jar in `mods`. The
server was stopped with one train in the curve and one on the slope and started again: 60 ticks later both trains are whole, all gaps 1.0.
Started once more without the mod, the world opens with all 8 carts.

## Measured again with Fabric

Fabric Loader 0.20.1, Fabric API 0.170.0+26.3.

| Run | Result |
|---|---|
| `-Pvanilla -Pmode=compare` | the 196 recorded scenes (35776 ticks) are the same as with NeoForge; 5 of them are only compared up to the tick given in `Baseline.java` |
| `-Pmode=compare` | the same 196 scenes with the mod: 0 different |
| the tests | all pass; with `-Pvanilla` 10 of them fail, as they should |
| `-Pmode=stories` | all pass. `another_dimension_and_back` is new and was run on its own |
| `-Pmode=shoves` | the same number of carts stays with the train as in the NeoForge version, in all 126 |
| `-Pbreak=step`, `-Pbreak=contact` | one line in the log, then the same 10 tests fail as without the mod |
| `-Pbreak=twice` | passes |
| `tools/server/check.sh` | see "Save and restart" |

Not run with Fabric: the big grids (`sweep`, `starts`, `factors`, `without`), `fuel`, `load`, `trace` and everything with the minecart experiment on.
