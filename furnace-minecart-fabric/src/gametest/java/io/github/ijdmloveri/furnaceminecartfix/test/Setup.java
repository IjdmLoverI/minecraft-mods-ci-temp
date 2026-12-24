package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.Set;
import net.minecraft.core.Direction;

/**
 * One experiment.
 *
 * @param type       e empty rideable, m rideable with a pig, c chest
 * @param spacing    start distance between cart centres
 * @param push       distance of the fuelling player behind the furnace cart, which vanilla turns into push strength
 * @param frontFirst furnace cart was placed (and so ticks) before the others
 * @param settle     ticks between placing the carts and fuelling
 * @param pusher     the furnace cart starts at the back and pushes
 * @param shove      ticks for which a player-like push is given to the last cart after fuelling
 * @param fresh      the carts were just placed and still face east, whatever the track; otherwise they face along it
 * @param switches   test-only changes to the game, empty = the unmodified game
 */
record Setup(String name, String track, Direction dir, int carts, char type, double spacing, double push, boolean frontFirst,
             int settle, boolean pusher, int shove, boolean fresh, Set<String> switches) {
    static Setup of(String name, String track) {
        return new Setup(name, track, Direction.EAST, 3, 'e', 1.0, 2.0, true, 0, false, 0, false, Set.of());
    }

    Setup dir(Direction v) { return new Setup(name, track, v, carts, type, spacing, push, frontFirst, settle, pusher, shove, fresh, switches); }
    Setup carts(int v) { return new Setup(name, track, dir, v, type, spacing, push, frontFirst, settle, pusher, shove, fresh, switches); }
    Setup type(char v) { return new Setup(name, track, dir, carts, v, spacing, push, frontFirst, settle, pusher, shove, fresh, switches); }
    Setup spacing(double v) { return new Setup(name, track, dir, carts, type, v, push, frontFirst, settle, pusher, shove, fresh, switches); }
    Setup push(double v) { return new Setup(name, track, dir, carts, type, spacing, v, frontFirst, settle, pusher, shove, fresh, switches); }
    Setup frontFirst(boolean v) { return new Setup(name, track, dir, carts, type, spacing, push, v, settle, pusher, shove, fresh, switches); }
    Setup settle(int v) { return new Setup(name, track, dir, carts, type, spacing, push, frontFirst, v, pusher, shove, fresh, switches); }
    Setup pusher(boolean v) { return new Setup(name, track, dir, carts, type, spacing, push, frontFirst, settle, v, shove, fresh, switches); }
    Setup shove(int v) { return new Setup(name, track, dir, carts, type, spacing, push, frontFirst, settle, pusher, v, fresh, switches); }
    Setup fresh(boolean v) { return new Setup(name, track, dir, carts, type, spacing, push, frontFirst, settle, pusher, shove, v, switches); }
    Setup with(Set<String> v) { return new Setup(name, track, dir, carts, type, spacing, push, frontFirst, settle, pusher, shove, fresh, v); }

    String label() {
        return name + "," + dir.getName().charAt(0) + "," + carts + "," + type + "," + spacing + "," + push + "," + (frontFirst ? "F" : "B")
                + "," + settle + "," + (pusher ? "pusher" : "puller") + "," + shove + "," + (fresh ? "fresh" : "used") + "," + (switches.isEmpty() ? "vanilla" : String.join("+", new java.util.TreeSet<>(switches)));
    }
}
