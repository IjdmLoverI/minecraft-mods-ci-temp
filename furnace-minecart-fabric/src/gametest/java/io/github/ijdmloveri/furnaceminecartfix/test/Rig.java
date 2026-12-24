package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Runs trains in ordinary server ticks. Lines are stacked in layers so that few chunks are needed. */
final class Rig {
    private static final int LAYERS = 7;
    private static final int LAYER_HEIGHT = 22;
    private static final int COLUMN = 480;
    private static final Deque<Integer> FREE = new ArrayDeque<>();
    private static int used;
    /** Lines in the world at once, over all tests that run at the same time. */
    private static int busy;
    private static final int MOST = 200;

    private final ServerLevel level;
    private final Deque<Setup> waiting;
    private final int limit;
    private final List<Running> running = new ArrayList<>();
    final List<Train> finished = new ArrayList<>();
    boolean tracing;
    private int idle;

    private static final class Running {
        Train train;
        int slot;
        Set<ChunkPos> chunks;
        int wait;
    }

    Rig(ServerLevel level, List<Setup> setups, int limit) {
        this.level = level;
        this.waiting = new ArrayDeque<>(setups);
        this.limit = limit;
    }

    private static final java.util.Map<ChunkPos, Integer> FORCED = new java.util.HashMap<>();

    boolean done() {
        return waiting.isEmpty() && running.isEmpty();
    }

    /** Called after every server tick. */
    void tick() {
        for (Running r : List.copyOf(running)) {
            if (r.train.tick < 0) {
                if (r.train.track.cells.stream().allMatch(c -> level.isPositionEntityTicking(c.pos()))) {
                    if (!r.train.track.intact(level)) {
                        throw new IllegalStateException("rails changed shape: " + r.train.setup.label());
                    }
                    r.train.spawn();
                }
                continue;
            }
            r.train.sample();
            if (r.train.done) {
                r.train.track.remove(level);
                for (ChunkPos c : r.chunks) {
                    if (FORCED.merge(c, -1, Integer::sum) == 0) {
                        FORCED.remove(c);
                        level.setChunkForced(c.x(), c.z(), false);
                    }
                }
                FREE.addFirst(r.slot);
                busy--;
                running.remove(r);
                finished.add(r.train);
            }
        }
        if (!running.isEmpty() && running.stream().allMatch(r -> r.train.tick < 0)) {
            breathe();
            if (++idle % 250 == 0) {
                Track.Cell c = running.getFirst().train.track.cells.getFirst();
                MinecartGameTests.LOG.info("waiting for chunks, {} lines, first {} loaded={} forced={}", running.size(), c.pos(), level.hasChunkAt(c.pos()), level.getForceLoadedChunks().size());
            }
        }
        for (int i = 0; i < 40 && running.size() < limit && busy < MOST && !waiting.isEmpty(); i++) {
            start(waiting.poll());
        }
    }

    /** The test server does not wait between ticks, chunk loading needs real time. */
    static void breathe() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void start(Setup setup) {
        Running r = new Running();
        busy++;
        r.slot = FREE.isEmpty() ? used++ : FREE.poll();
        int column = r.slot / LAYERS;
        BlockPos origin = new BlockPos(20000 + (column % 16) * COLUMN, 150 + (r.slot % LAYERS) * LAYER_HEIGHT, 20000 + (column / 16) * COLUMN);
        r.train = new Train(setup, level, origin);
        if (tracing) {
            r.train.trace = new StringBuilder();
        }
        r.chunks = new HashSet<>(r.train.track.cells.stream().map(c -> new ChunkPos(c.pos().getX() >> 4, c.pos().getZ() >> 4)).collect(Collectors.toSet()));
        for (ChunkPos c : r.chunks) {
            if (FORCED.merge(c, 1, Integer::sum) == 1) {
                level.setChunkForced(c.x(), c.z(), true);
            }
        }
        r.train.track.build(level);
        if (setup.name().startsWith("deadend")) {
            r.train.track.deadEnd(level);
        }
        running.add(r);
    }
}
