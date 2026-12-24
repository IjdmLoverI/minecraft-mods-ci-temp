package io.github.ijdmloveri.classicpigman;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * Plays another mod that changes the spawning and the targets of mobs, and watches the spawner. The mixins of the
 * tests call it at the places where mods for Fabric can do that. Test only, not in the jar.
 */
public final class OtherMod {
    enum Refuses { NOTHING, RULE, POSITION, MOB, JOINING }

    /** Where it stops pigmen. */
    static Refuses refuses = Refuses.NOTHING;
    /** The target that a mob gets instead of the one it is given, or null for none. */
    static @Nullable BiFunction<Mob, LivingEntity, @Nullable LivingEntity> targets;
    /** Like the chunk loader of a mod that also wants natural spawning there. */
    static @Nullable LevelChunk spawningChunk;
    /** Counts the groups that the spawner tries to make. */
    static int attempts;
    /** Sizes of the natural groups of pigmen. */
    static final List<Integer> NATURAL_GROUPS = new ArrayList<>();
    /** For the census: each mob that spawns naturally, and each one that is checked for room. */
    static Consumer<Mob> naturalSpawn = mob -> {};
    static Consumer<Mob> positionCheck = mob -> {};

    private OtherMod() {}

    public static boolean ruleAllows(EntityType<?> type) {
        return refuses != Refuses.RULE || type != ClassicPigman.ZOMBIE_PIGMAN;
    }

    public static boolean positionAllows(Mob mob) {
        positionCheck.accept(mob);
        return refuses != Refuses.POSITION || !(mob instanceof ZombiePigman);
    }

    public static boolean mobAllows(Mob mob) {
        return refuses != Refuses.MOB || !(mob instanceof ZombiePigman);
    }

    public static @Nullable LivingEntity target(Mob mob, @Nullable LivingEntity target) {
        return targets == null || target == null ? target : targets.apply(mob, target);
    }

    public static void attempt() {
        attempts++;
    }

    public static @Nullable LevelChunk spawningChunk(ServerLevel level) {
        return spawningChunk != null && spawningChunk.getLevel() == level ? spawningChunk : null;
    }

    /** The first mob of a natural group has no group data yet, the others get that of the first. */
    public static void finalizeSpawn(Mob mob, EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
        if (reason != EntitySpawnReason.NATURAL) {
            return;
        }
        naturalSpawn.accept(mob);
        if (mob instanceof ZombiePigman) {
            if (groupData == null) {
                NATURAL_GROUPS.add(1);
            } else if (!NATURAL_GROUPS.isEmpty()) {
                NATURAL_GROUPS.set(NATURAL_GROUPS.size() - 1, NATURAL_GROUPS.getLast() + 1);
            }
        }
    }
}
