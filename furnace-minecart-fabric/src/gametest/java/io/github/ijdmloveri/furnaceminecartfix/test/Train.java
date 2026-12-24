package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A furnace cart and its carts on one track, plus everything that is measured about them. Cart 0 is the furnace cart. */
final class Train {
    static final double APART = 2.0;

    final Setup setup;
    final Track track;
    final ServerLevel level;
    final int n;
    final AbstractMinecart[] carts;
    final double[] s;
    final double[] raw;
    final Track.Cell[] cells;
    StringBuilder trace;

    MinecartFurnace furnace;
    int tick = -1;
    int fuelTick;
    double startS;
    boolean done;
    String end = "";

    // results
    int[] rank;
    double maxGap;
    int breakTick = -1;
    String breakAt = "";
    int firstSwapTick = -1;
    String firstSwap = "";
    int swaps;
    int slopeSwaps;
    int curveSwaps;
    int flatSwaps;
    int furnaceSwaps;
    int pushReversals;
    int furnaceBackwardTicks;
    int furnaceFlips;
    int furnaceTurns;
    int stoppedAfterTick;
    boolean derailed;
    int offRails;
    double largestStep;
    double smallestStep = 9;
    double jerk;
    int backSteps;
    double minGap = 9;
    final double[] lastStep;
    final boolean[] lost;
    final int[] accepted;
    final int[] rejected;
    private final List<String> events = new ArrayList<>();
    private final List<String> pushes = new ArrayList<>();
    private boolean wasFlipped;
    private float lastYaw;

    Train(Setup setup, ServerLevel level, BlockPos origin) {
        this.setup = setup;
        this.level = level;
        this.track = new Track(setup.track(), setup.dir(), origin);
        this.n = setup.carts() + 1;
        this.carts = new AbstractMinecart[n];
        this.s = new double[n];
        this.raw = new double[n];
        this.cells = new Track.Cell[n];
        this.accepted = new int[n + 1];
        this.rejected = new int[n + 1];
        this.lost = new boolean[n];
        this.lastStep = new double[n];
    }

    void spawn() {
        double front = setup.name().startsWith("deadend") ? setup.carts() * setup.spacing() + 0.5 : Math.max(8.5, setup.carts() * setup.spacing() + 1);
        for (int k = 0; k < n; k++) {
            int i = setup.frontFirst() ? k : n - 1 - k;
            double at = setup.pusher() ? (i == 0 ? front - (n - 1) * setup.spacing() : front - (i - 1) * setup.spacing()) : front - i * setup.spacing();
            Vec3 p = track.at(at);
            EntityType<? extends AbstractMinecart> type = i == 0 ? EntityTypes.FURNACE_MINECART : setup.type() == 'c' ? EntityTypes.CHEST_MINECART : EntityTypes.MINECART;
            AbstractMinecart cart = AbstractMinecart.createMinecart(level, p.x, p.y, p.z, type, EntitySpawnReason.DISPENSER, ItemStack.EMPTY, null);
            if (!setup.fresh()) {
                cart.setYRot((float) (Mth.atan2(setup.dir().getStepZ(), setup.dir().getStepX()) * 180 / Math.PI));
                cart.yRotO = cart.getYRot();
            }
            carts[i] = cart;
            s[i] = raw[i] = at;
            Probe.TRAINS.put(cart, this);
            level.addFreshEntity(cart);
            if (i > 0 && setup.type() == 'm') {
                Entity pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
                pig.snapTo(p.x, p.y, p.z, 0, 0);
                pig.setSilent(true);
                level.addFreshEntity(pig);
                if (!pig.startRiding(cart)) {
                    throw new IllegalStateException("the pig did not get in");
                }
            }
        }
        furnace = (MinecartFurnace) carts[0];
        startS = s[0];
        fuelTick = setup.settle();
        tick = 0;
        if (fuelTick == 0) {
            fuel();
        }
        rank = order();
    }

    private void fuel() {
        Vec3 back = Vec3.atLowerCornerOf(setup.dir().getUnitVec3i()).scale(-setup.push());
        if (setup.name().startsWith("deadend")) {
            // The player stands beside the train, not exactly behind it. The number at the end of the name is the angle.
            double angle = Math.toRadians(Integer.parseInt(setup.name().substring(setup.name().lastIndexOf('@') + 1)));
            back = new Vec3(back.x * Math.cos(angle) + back.z * Math.sin(angle), 0, back.z * Math.cos(angle) - back.x * Math.sin(angle));
        }
        // A real right click with a piece of coal by a player who stands behind the cart.
        FakePlayer player = FakePlayer.get(level);
        player.setPos(furnace.position().add(back));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
        furnace.interact(player, InteractionHand.MAIN_HAND, furnace.position());
        if (!player.getMainHandItem().isEmpty() || Math.abs(furnace.push.horizontalDistance() - setup.push()) > 1e-6) {
            throw new IllegalStateException("not fuelled");
        }
        if (setup.name().equals("fuel_straight")) {
            // A third of a piece of coal, a straight line for a whole one would be 720 blocks long.
            ((io.github.ijdmloveri.furnaceminecartfix.test.mixin.FuelAccessor) furnace).setFuelTicks(1200);
        }
    }

    /** Cart numbers from front to back. */
    int[] order() {
        Integer[] ids = new Integer[n];
        Arrays.setAll(ids, i -> i);
        Arrays.sort(ids, (a, b) -> Double.compare(s[b], s[a]));
        return Arrays.stream(ids).mapToInt(i -> i).toArray();
    }

    void onPush(AbstractMinecart self, AbstractMinecart other, double dot, boolean ok) {
        int a = Arrays.asList(carts).indexOf(self);
        int b = Arrays.asList(carts).indexOf(other);
        int behind = s[a] < s[b] ? a : b;
        if (ok) {
            accepted[behind]++;
        } else {
            rejected[behind]++;
        }
        if (trace != null) {
            pushes.add(String.format(Locale.ROOT, "%d>%d:%.2f%s", a, b, dot, ok ? "" : "!"));
        }
    }

    private Track.Cell cellNow(AbstractMinecart cart) {
        Integer at = track.index.get(cart.getCurrentBlockPosOrRailBelow());
        return at == null ? track.cells.getFirst() : track.cells.get(at);
    }

    /** Rail direction under a cart in the middle of a tick. */
    Vec3 tangent(AbstractMinecart cart) {
        return Track.along(cellNow(cart));
    }

    /** How far b is ahead of a. */
    double ahead(AbstractMinecart a, AbstractMinecart b) {
        double d = track.position(cellNow(b), b.position()) - track.position(cellNow(a), a.position());
        return track.loop ? d - track.length * Math.round(d / track.length) : d;
    }

    /** Called once after every server tick. */
    void sample() {
        if (done || tick < 0) {
            return;
        }
        tick++;
        for (int i = 0; i < n; i++) {
            if (lost[i]) {
                continue;
            }
            Integer at = carts[i].isRemoved() ? null : track.index.get(carts[i].getCurrentBlockPosOrRailBelow());
            if (at == null && i > 0) {
                // Rolled back over the start of the line or jumped off the rails: left behind for good.
                if (s[i] < 1 && !track.loop) {
                    events.add("ROLLED OFF THE START " + i);
                } else {
                    offRails++;
                    events.add("OFF THE RAILS " + i + " " + carts[i].position().subtract(Vec3.atLowerCornerOf(track.cells.getFirst().pos())));
                }
                lost[i] = true;
                s[i] = -1000 * (i + 1);
                cells[i] = track.cells.getFirst();
                Probe.TRAINS.remove(carts[i]);
                carts[i].getPassengers().forEach(Entity::discard);
                carts[i].discard();
                continue;
            }
            if (at == null) {
                derailed = true;
                finish("derailed");
                return;
            }
            Track.Cell c = track.cells.get(at);
            double now = track.position(c, carts[i].position());
            double d = now - raw[i];
            if (track.loop) {
                d -= track.length * Math.round(d / track.length);
            }
            if (i == 0) {
                stoppedAfterTick = Math.abs(d) > 1e-3 ? 0 : stoppedAfterTick + 1;
                if (d < -1e-3 && tick > fuelTick + 2) {
                    furnaceBackwardTicks++;
                }
            }
            if (i > 0 && tick > fuelTick + 20) {
                // What the server sends to the players: how evenly do the pulled carts move?
                largestStep = Math.max(largestStep, d);
                smallestStep = Math.min(smallestStep, d);
                if (d < -1e-4) {
                    backSteps++;
                }
                jerk = Math.max(jerk, Math.abs(d - lastStep[i]));
            }
            lastStep[i] = d;
            s[i] += d;
            raw[i] = now;
            cells[i] = c;
        }
        int[] order = order();
        if (!Arrays.equals(order, rank)) {
            noteSwaps(order);
            rank = order;
        }
        if (tick == fuelTick) {
            fuel();
        }
        if (tick > fuelTick && tick <= fuelTick + setup.shove()) {
            Vec3 v = Vec3.atLowerCornerOf(setup.dir().getUnitVec3i()).scale(0.05);
            carts[order[n - 1]].push(v);
        }
        if (tick > fuelTick) {
            furnaceFacing();
            double worst = 0;
            int where = 0;
            for (int k = 1; k < n; k++) {
                double gap = s[order[k - 1]] - s[order[k]];
                if (tick > fuelTick + 20) {
                    minGap = Math.min(minGap, gap);
                }
                if (gap > worst) {
                    worst = gap;
                    where = k;
                }
            }
            if (worst < 500) {
                maxGap = Math.max(maxGap, worst);
            }
            if (worst > APART && breakTick < 0) {
                breakTick = tick;
                breakAt = cells[order[where - 1]].kind() + "|" + cells[order[where]].kind() + "@" + order[where - 1] + "-" + order[where]
                        + "/f" + cells[order[where]].feature();
                events.add("APART " + breakAt);
            } else if (worst <= APART) {
                breakTick = -1;
            }
        }
        if (trace != null) {
            writeTrace(order);
        }
        if (setup.name().startsWith("fuel_")) {
            if (tick - fuelTick > 3900) {
                finish("time");
            }
            return;
        }
        double lead = s[order[0]];
        if (!track.loop && lead > track.length - 1.6) {
            finish("arrived");
        } else if (track.loop && s[0] - startS > 3 * track.length) {
            finish("3 laps");
        } else if (tick - fuelTick > 2000) {
            finish("time");
        } else if (stoppedAfterTick > 100 && tick > fuelTick + 100) {
            blocker();
            finish("furnace stopped");
        }
    }

    private void blocker() {
        AABB box = furnace.getBoundingBox().inflate(0.6);
        StringBuilder b = new StringBuilder();
        BlockPos.betweenClosedStream(box).forEach(p -> {
            if (!level.getBlockState(p).isAir()) {
                b.append(p.subtract(track.cells.getFirst().pos()).toShortString()).append('=').append(level.getBlockState(p)).append(' ');
            }
        });
        for (Entity e : level.getEntities(furnace, box)) {
            b.append(e.getType().toShortString()).append(java.util.Arrays.asList(carts).indexOf(e)).append(' ');
        }
        MinecartGameTests.LOG.info("STOPPED {} at {} blocks/entities: {}", setup.label(), furnace.position().subtract(Vec3.atLowerCornerOf(track.cells.getFirst().pos())), b);
    }

    private void noteSwaps(int[] order) {
        for (int k = 0; k < n; k++) {
            for (int j = k + 1; j < n; j++) {
                int a = rank[k];
                int b = rank[j];
                if (s[a] < s[b] && !lost[a] && !lost[b]) {
                    swaps++;
                    boolean slope = isSlope(a) || isSlope(b);
                    boolean curve = cells[a].in() != cells[a].out() || cells[b].in() != cells[b].out();
                    if (slope) {
                        slopeSwaps++;
                    } else if (curve) {
                        curveSwaps++;
                    } else {
                        flatSwaps++;
                    }
                    if (a == 0 || b == 0) {
                        furnaceSwaps++;
                    }
                    String what = b + " passes " + a + " " + cells[a].kind() + "|" + cells[b].kind() + String.format(Locale.ROOT, " dy=%.2f", carts[b].getY() - carts[a].getY());
                    events.add("SWAP " + what);
                    if (firstSwapTick < 0) {
                        firstSwapTick = tick;
                        firstSwap = what;
                    }
                }
            }
        }
    }

    private boolean isSlope(int i) {
        return cells[i].kind() == 'U' || cells[i].kind() == 'D';
    }

    private void furnaceFacing() {
        if (furnace.push.horizontalDistance() > 1e-6 && furnace.push.dot(Track.along(cells[0])) < -1e-6) {
            pushReversals++;
        }
        if (tick > fuelTick + 5) {
            if (furnace.isFlipped() != wasFlipped) {
                furnaceFlips++;
                events.add("FLIP");
            }
            if (Math.abs(Mth.wrapDegrees(furnace.getYRot() - lastYaw)) > 120) {
                furnaceTurns++;
                events.add("YAW TURN");
            }
        }
        wasFlipped = furnace.isFlipped();
        lastYaw = furnace.getYRot();
    }

    /** Why neighbours a (front) and b (behind) are in contact or not. */
    private String contact(int a, int b) {
        AABB x = carts[a].getBoundingBox();
        AABB y = carts[b].getBoundingBox();
        boolean height = x.minY < y.maxY && y.minY < x.maxY;
        boolean flat = x.inflate(0.2F, 100, 0.2F).intersects(y);
        return flat ? height ? x.intersects(y) ? "overlap" : "ok" : "height" : height ? "far" : "far+height";
    }

    private void writeTrace(int[] order) {
        trace.append(tick).append('\t');
        for (int i : order) {
            trace.append(i == 0 ? "F" : i);
        }
        for (int k = 0; k < n; k++) {
            int i = order[k];
            Vec3 dm = carts[i].getDeltaMovement();
            trace.append(String.format(Locale.ROOT, "\t%s %c s=%.3f y=%.2f v=%.3f/%.3f yaw=%.0f%s", i == 0 ? "F" : "" + i, cells[i].kind(), s[i],
                    carts[i].getY() - track.cells.getFirst().pos().getY(), dm.horizontalDistance(), dm.dot(Track.along(cells[i])), carts[i].getYRot(), carts[i].isFlipped() ? "f" : ""));
            if (k > 0) {
                trace.append(String.format(Locale.ROOT, " gap=%.3f %s", s[order[k - 1]] - s[i], contact(order[k - 1], i)));
            }
        }
        trace.append(String.format(Locale.ROOT, "\tpush=%.2f,%.2f\t%s\t%s\n", furnace.push.x, furnace.push.z, String.join(" ", pushes), String.join("; ", events)));
        pushes.clear();
        events.clear();
    }

    private void finish(String why) {
        end = why;
        done = true;
        for (AbstractMinecart cart : carts) {
            Probe.TRAINS.remove(cart);
            cart.getPassengers().forEach(Entity::discard);
            cart.discard();
        }
    }

    /** True if somebody was left behind and stayed behind. */
    boolean apart() {
        return breakTick >= 0;
    }

    int furnacePlace() {
        for (int k = 0; k < n; k++) {
            if (rank[k] == 0) {
                return k;
            }
        }
        return -1;
    }

    boolean orderKept() {
        return swaps == 0;
    }

    /** The whole train arrived in one piece and on the rails. */
    boolean whole() {
        return !apart() && offRails == 0 && !derailed && !end.equals("furnace stopped");
    }

    /** Read from the saved data, the field is private. */
    int fuelUsed() {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);
        furnace.saveWithoutId(out);
        return 3600 - out.buildResult().getShortOr("Fuel", (short) 0);
    }

    /** Carts still in one piece with the furnace cart. */
    int together() {
        int place = furnacePlace();
        int count = 0;
        for (int k = place; k > 0 && s[rank[k - 1]] - s[rank[k]] <= APART; k--) {
            count++;
        }
        for (int k = place; k < n - 1 && s[rank[k]] - s[rank[k + 1]] <= APART; k++) {
            count++;
        }
        return count;
    }

    static final String HEADER = "track,dir,carts,type,spacing,push,tickorder,settle,role,shove,yaw,mode,end,ticks,distance,apart,breaktick,breakat,maxgap,together,"
            + "swaps,slopeswaps,curveswaps,flatswaps,furnaceswaps,furnaceplace,firstswaptick,firstswap,pushreversedticks,backwardticks,flips,yawturns,accepted1,rejected1,offrails,largeststep,smalleststep,largestchange,backsteps,mingap";

    String csv() {
        return setup.label() + String.format(Locale.ROOT, ",%s,%d,%.1f,%b,%d,%s,%.2f,%d,%d,%d,%d,%d,%d,%d,%d,%s,%d,%d,%d,%d,%d,%d,%d,%.3f,%.3f,%.3f,%d,%.3f", end, tick - fuelTick, s[0] - startS,
                apart(), breakTick, breakAt, maxGap, together(), swaps, slopeSwaps, curveSwaps, flatSwaps, furnaceSwaps, furnacePlace(), firstSwapTick, firstSwap,
                pushReversals, furnaceBackwardTicks, furnaceFlips, furnaceTurns, accepted[1], rejected[1], offRails,
                largestStep, smallestStep, jerk, backSteps, minGap);
    }

    String summary() {
        return setup.label() + " -> " + end + " after " + (tick - fuelTick) + " ticks, furnace moved " + String.format(Locale.ROOT, "%.1f", s[0] - startS)
                + ", together " + together() + "/" + (n - 1) + ", furnace place " + furnacePlace() + ", swaps " + swaps + " (" + firstSwap + "), apart at " + breakTick + " " + breakAt + (offRails > 0 ? ", off the rails " + offRails : "");
    }
}
