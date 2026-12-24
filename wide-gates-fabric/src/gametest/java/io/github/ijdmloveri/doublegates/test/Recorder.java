package io.github.ijdmloveri.doublegates.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Filled by ServerLevelMixin. */
public final class Recorder {
    /** A SoundEvent or a GameEvent. */
    public record Heard(Vec3 pos, Object what) {}

    public static final List<Heard> HEARD = new ArrayList<>();
    public static final Set<BlockPos> FORBIDDEN = new HashSet<>();

    private Recorder() {}
}
