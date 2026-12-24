package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;

/** The tracks and the setups that run on them. */
final class Cases {
    static final Map<String, String> TRACKS = new LinkedHashMap<>();

    static {
        TRACKS.put("straight", "S130");
        for (String t : List.of("L", "R")) {
            String o = t.equals("L") ? "R" : "L";
            TRACKS.put("curve_" + t, "S14 " + t + " S40");
            TRACKS.put("uturn_" + t, "S14 " + t + " S4 " + t + " S40");
            TRACKS.put("tight_uturn_" + t, "S14 " + t + " " + t + " S40");
            TRACKS.put("snake_" + t, "S14 " + t + " S6 " + o + " S6 " + o + " S6 " + t + " S6 " + t + " S6 " + o + " S40");
            TRACKS.put("diagonal_" + t, "S14 " + (t + " " + o + " ").repeat(5) + "S40");
            TRACKS.put("oval_" + t, "S30 " + t + " S8 " + t + " S30 " + t + " S8 " + t + " O");
            TRACKS.put("curve_up_" + t, "S14 " + t + " U5 S40");
            TRACKS.put("up_curve_" + t, "S14 U5 " + t + " S40");
            TRACKS.put("curve_down_" + t, "S14 " + t + " D5 S40");
            TRACKS.put("down_curve_" + t, "S14 D5 " + t + " S40");
        }
        TRACKS.put("up1", "S14 U1 S40");
        TRACKS.put("up3", "S14 U3 S40");
        TRACKS.put("up10", "S14 U10 S40");
        TRACKS.put("down1", "S14 D1 S40");
        TRACKS.put("down3", "S14 D3 S40");
        TRACKS.put("down10", "S14 D10 S40");
        TRACKS.put("hill", "S14 U5 S6 D5 S40");
        TRACKS.put("valley", "S14 D5 S6 U5 S40");
        TRACKS.put("peak", "S14 U5 D5 S40");
    }

    /** -Pswitches=slow,tall,... shows that the tests can pass; empty for the real runs. */
    private static final Set<String> SWITCHES = System.getProperty("fmf.switches", "").isEmpty() ? Set.of() : Set.of(System.getProperty("fmf.switches").split(","));

    private static final List<Direction> SIDES = List.of(Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH);

    static final List<MinecartGameTests.Case> TESTS = List.of(
            // Controls: these pass in the unmodified game.
            together("control_straight_120_blocks", "straight"),
            lone("control_lone_furnace_cart_speed", "straight"),
            lone("control_lone_furnace_cart_curves", "oval_L", "snake_R", "diagonal_L"),
            lone("control_lone_furnace_cart_slopes", "hill", "valley", "peak", "curve_up_L", "down_curve_R"),
            new MinecartGameTests.Case("train_goes_as_far_as_in_vanilla", 100000, t -> MinecartGameTests.check(t, List.of(fuel(0), fuel(1), fuel(3)),
                    // Measured in the unmodified game, see docs/reproduction.md. Pulling costs a train six blocks of rolling out.
                    r -> Math.abs(r.s[0] - r.startS - (r.setup.carts() == 0 ? 250.7 : r.setup.carts() == 1 ? 244.7 : 244.3)) < 0.5, "other distance on a third of a piece of coal")),
            // Problem A.
            together("train_stays_together_curve", "curve_L", "curve_R"),
            together("train_stays_together_s_track", "snake_L", "snake_R", "diagonal_L", "diagonal_R"),
            together("train_stays_together_uturn", "uturn_L", "uturn_R", "tight_uturn_L", "tight_uturn_R"),
            together("train_stays_together_oval", "oval_L", "oval_R"),
            // Problem B.
            front("furnace_cart_stays_in_front_up", "up1", "up3", "up10"),
            front("furnace_cart_stays_in_front_down", "down1", "down3", "down10"),
            front("furnace_cart_stays_in_front_hills", "hill", "valley", "peak"),
            // Both.
            together("train_stays_together_slopes", "up1", "up3", "up10", "down1", "down3", "down10", "hill", "valley", "peak"),
            together("train_stays_together_curve_and_slope", "curve_up_L", "curve_up_R", "up_curve_L", "up_curve_R",
                    "curve_down_L", "curve_down_R", "down_curve_L", "down_curve_R"),
            // Both, the way players build it: a dead end, one to four carts that were just placed, all four directions.
            new MinecartGameTests.Case("train_from_a_dead_end", 100000, t -> MinecartGameTests.check(t, deadEnd(new int[] {0}, new int[] {0, 40}),
                    r -> r.whole() && r.orderKept(), "the train came apart")));

    private static Setup fuel(int carts) {
        return Setup.of("fuel_straight", "S270").carts(carts).type('c').push(1);
    }

    /** 1 and 3 carts of each kind in all four directions, the furnace cart placed first, one cart per rail block. */
    private static List<Setup> normal(String... tracks) {
        List<Setup> all = new ArrayList<>();
        for (String t : tracks) {
            for (Direction dir : SIDES) {
                for (int carts : new int[] {1, 3}) {
                    for (char type : new char[] {'e', 'm', 'c'}) {
                        all.add(on(t).dir(dir).carts(carts).type(type).with(SWITCHES));
                    }
                }
            }
        }
        return all;
    }

    private static MinecartGameTests.Case together(String name, String... tracks) {
        return new MinecartGameTests.Case(name, 100000, t -> MinecartGameTests.check(t, normal(tracks), r -> r.whole() && r.orderKept(), "train not in one piece"));
    }

    private static MinecartGameTests.Case front(String name, String... tracks) {
        return new MinecartGameTests.Case(name, 100000, t -> MinecartGameTests.check(t, normal(tracks), r -> r.furnacePlace() == 0 && r.furnaceSwaps == 0, "furnace cart lost the front"));
    }

    private static MinecartGameTests.Case lone(String name, String... tracks) {
        List<Setup> all = new ArrayList<>();
        for (String t : tracks) {
            for (Direction dir : SIDES) {
                all.add(on(t).dir(dir).carts(0));
            }
        }
        return new MinecartGameTests.Case(name, 100000, t -> MinecartGameTests.check(t, all,
                r -> !r.derailed && Math.abs((r.s[0] - r.startS) / (r.tick - r.fuelTick) - 0.2) < 0.01 && r.fuelUsed() == r.tick - r.fuelTick, "lone furnace cart is not at 0.2 blocks per tick and 1 fuel per tick"));
    }

    private Cases() {}

    static Setup on(String track) {
        return Setup.of(track, TRACKS.get(track));
    }

    static List<Setup> traces() {
        List<Setup> all = new ArrayList<>();
        for (String t : TRACKS.keySet()) {
            all.add(on(t));
            all.add(on(t).carts(8).push(2.5).type('m'));
            all.add(on(t).carts(8).push(1).type('e'));
        }
        for (String t : List.of("curve_L", "curve_R", "diagonal_L", "up1", "up3", "down1", "down3")) {
            all.add(on(t).carts(1));
            all.add(on(t).carts(1).type('c').push(1.0));
        }
        if (!Boolean.getBoolean("fmf.experimental")) {
            for (String mode : List.of("along", "along nodot", "slow", "slow tall reach along nodot")) {
                for (String t : List.of("curve_L", "up3", "down3")) {
                    all.add(on(t).carts(1).with(Set.of(mode.split(" "))));
                    all.add(on(t).with(Set.of(mode.split(" "))));
                }
            }
        }
        all.add(on("straight").settle(40).shove(200).spacing(1.2));
        all.add(on("curve_L").settle(40).shove(200).spacing(1.2));
        all.add(on("curve_L").settle(40).shove(200).spacing(1.1));
        all.add(on("straight").carts(5));
        all.add(on("straight").dir(Direction.NORTH));
        all.add(on("straight").type('c'));
        all.add(on("straight").type('m'));
        all.add(on("straight").settle(60));
        all.add(on("straight").frontFirst(false));
        all.add(on("straight").frontFirst(false).carts(1).push(1.0));
        all.add(on("straight").dir(Direction.NORTH).fresh(true));
        all.add(on("curve_L").dir(Direction.NORTH));
        return all;
    }

    /** The whole grid in a small version, once for every switch and for all of them together. */
    private static List<Setup> factors() {
        List<Setup> all = new ArrayList<>();
        for (String mode : List.of("", "nodot", "reach", "tall", "slow", "calm", "along", "along nodot", "along calm", "along nodot calm", "slow calm",
                "slow tall", "nodot calm", "along slow", "along nodot slow", "along nodot slow tall", "along nodot slow tall reach", "along nodot slow calm tall")) {
            Set<String> switches = mode.isEmpty() ? Set.of() : Set.of(mode.split(" "));
            for (String t : TRACKS.keySet()) {
                for (int carts : new int[] {1, 3, 5}) {
                    for (char type : new char[] {'e', 'm', 'c'}) {
                        for (double push : new double[] {1.0, 2.5}) {
                            for (boolean first : new boolean[] {true, false}) {
                                all.add(on(t).carts(carts).type(type).push(push).frontFirst(first).with(switches));
                            }
                        }
                    }
                }
            }
        }
        return all;
    }

    /** All switches together, and all but one, on more starts than {@link #factors}. */
    private static List<Setup> without() {
        List<Setup> all = new ArrayList<>();
        for (String mode : List.of("slow tall reach along nodot", "tall reach along nodot", "slow reach along nodot", "slow tall along nodot", "slow tall reach nodot",
                "slow tall reach along", "slow tall reach", "slow reach")) {
            for (String t : TRACKS.keySet()) {
                for (Direction dir : List.of(Direction.EAST, Direction.NORTH)) {
                    for (int carts : new int[] {1, 3, 5}) {
                        for (char type : new char[] {'e', 'm', 'c'}) {
                            for (double spacing : new double[] {1.0, 1.15}) {
                                for (boolean first : new boolean[] {true, false}) {
                                    all.add(on(t).dir(dir).carts(carts).type(type).spacing(spacing).frontFirst(first).with(Set.of(mode.split(" "))));
                                }
                            }
                        }
                    }
                }
            }
        }
        return all;
    }

    /** How the carts were put down matters even on a straight line. */
    private static List<Setup> starts() {
        List<Setup> all = new ArrayList<>();
        for (String t : List.of("straight", "curve_L", "curve_R", "up3", "down3")) {
            for (Direction dir : List.of(Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH)) {
                for (char type : new char[] {'e', 'm', 'c'}) {
                    for (double spacing : new double[] {0.98, 1.0, 1.1, 1.17, 1.2, 1.3}) {
                        for (boolean first : new boolean[] {true, false}) {
                            for (boolean fresh : new boolean[] {true, false}) {
                                Setup s = on(t).dir(dir).type(type).spacing(spacing).frontFirst(first).fresh(fresh);
                                all.add(s);
                                all.add(s.settle(40));
                                all.add(s.settle(40).shove(200));
                                all.add(s.pusher(true));
                            }
                        }
                    }
                }
            }
        }
        return all;
    }

    /** How far does one piece of coal go? */
    private static List<Setup> fuel() {
        List<Setup> all = new ArrayList<>();
        for (String[] t : new String[][] {{"fuel_straight", "S270"}, {"fuel_curves", TRACKS.get("oval_L")}, {"fuel_hills", "S14 U3 S6 D3 S10 L S8 L S36 L S8 L O"}}) {
            for (int carts : new int[] {0, 1, 3, 5, 8}) {
                for (double push : new double[] {0.03, 0.05, 1, 2.5}) {
                    all.add(Setup.of(t[0], t[1]).carts(carts).type('c').push(push));
                }
            }
        }
        return all;
    }

    /**
     * Trains that are built against a block at the end of the line and leave at once: over a short hill, through a half turn, both.
     * The carts were just placed, the player stands behind the train or beside it.
     */
    private static List<Setup> deadEnd(int[] angles, int[] waits) {
        Map<String, String> tracks = new LinkedHashMap<>();
        tracks.put("deadend_hill2", "S9 U2 S1 D2 S30");
        tracks.put("deadend_hill3", "S9 U3 S1 D3 S30");
        tracks.put("deadend_halfturnL", "S25 L S3 L S30");
        tracks.put("deadend_halfturnR", "S25 R S3 R S30");
        tracks.put("deadend_bothL", "S9 U2 S1 D2 S20 L S3 L S30");
        tracks.put("deadend_bothR", "S9 U2 S1 D2 S20 R S3 R S30");
        List<Setup> all = new ArrayList<>();
        tracks.forEach((name, track) -> {
            for (Direction dir : SIDES) {
                for (int carts = 1; carts <= 4; carts++) {
                    for (int angle : angles) {
                        for (int settle : waits) {
                            for (boolean first : new boolean[] {true, false}) {
                                all.add(new Setup(name + "@" + angle, track, dir, carts, 'e', 1.0, 2.0, first, settle, false, 0, true, Set.of()));
                            }
                        }
                    }
                }
            }
        });
        return all;
    }

    static List<Setup> sweep(String mode) {
        if (mode.equals("factors")) {
            return factors();
        }
        if (mode.equals("without")) {
            return without();
        }
        if (mode.equals("starts")) {
            return starts();
        }
        if (mode.equals("fuel")) {
            return fuel();
        }
        if (mode.equals("deadend")) {
            return deadEnd(new int[] {0, 45, -70}, new int[] {0, 40, 200});
        }
        List<Setup> all = new ArrayList<>();
        for (String t : TRACKS.keySet()) {
            for (Direction dir : List.of(Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH)) {
                for (int carts : new int[] {1, 3, 5, 8}) {
                    for (char type : new char[] {'e', 'm', 'c'}) {
                        for (double spacing : new double[] {0.98, 1.0, 1.15}) {
                            for (double push : new double[] {1.0, 2.5}) {
                                for (boolean first : new boolean[] {true, false}) {
                                    all.add(on(t).dir(dir).carts(carts).type(type).spacing(spacing).push(push).frontFirst(first));
                                }
                            }
                        }
                    }
                }
            }
        }
        return all;
    }
}
