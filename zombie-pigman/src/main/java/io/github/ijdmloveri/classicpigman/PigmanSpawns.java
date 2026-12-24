package io.github.ijdmloveri.classicpigman;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * How pigmen spawn in one biome or structure. Data packs set it with NeoForge data maps, see the README.
 *
 * @param limit     no more pigmen spawn near a player who has this many around
 * @param groupSize the largest group, at most the game's own maximum of 4
 * @param chance    the part of the spawn attempts that is used, 0 to 1
 */
public record PigmanSpawns(int limit, int groupSize, float chance) {
    private static final Codec<PigmanSpawns> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 1000).fieldOf("limit").forGetter(PigmanSpawns::limit),
            Codec.intRange(1, 4).fieldOf("group_size").forGetter(PigmanSpawns::groupSize),
            Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(PigmanSpawns::chance)).apply(i, PigmanSpawns::new));
    private static final Identifier ID = ClassicPigman.id("zombie_pigman_spawns");

    public static final DataMapType<Biome, PigmanSpawns> BIOMES = DataMapType.builder(ID, Registries.BIOME, CODEC).build();
    public static final DataMapType<Structure, PigmanSpawns> STRUCTURES = DataMapType.builder(ID, Registries.STRUCTURE, CODEC).build();

    /**
     * The entry for a place, or null if no pigmen spawn there, also if its limit or chance is 0. A structure goes
     * before the biome around it. As for the game's own fortress mobs, nether bricks anywhere inside the outer bounds
     * of the structure count as part of it.
     */
    static @Nullable PigmanSpawns at(ServerLevel level, BlockPos pos) {
        Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        if (!structures.getDataMap(STRUCTURES).isEmpty()) {
            StructureManager manager = level.structureManager();
            StructureStart start = manager.getStructureWithPieceAt(pos, structure -> structure.getData(STRUCTURES) != null);
            if (!start.isValid() && level.getBlockState(pos.below()).is(Blocks.NETHER_BRICKS)) {
                start = structures.getDataMap(STRUCTURES).keySet().stream()
                        .map(key -> manager.getStructureAt(pos, structures.getValueOrThrow(key)))
                        .filter(StructureStart::isValid).findFirst().orElse(start);
            }
            if (start.isValid()) {
                return usable(structures.wrapAsHolder(start.getStructure()).getData(STRUCTURES));
            }
        }
        return usable(level.getBiome(pos).getData(BIOMES));
    }

    private static @Nullable PigmanSpawns usable(@Nullable PigmanSpawns spawns) {
        return spawns != null && spawns.limit > 0 && spawns.chance > 0.0F ? spawns : null;
    }

    /** The highest limit of all places, 0 if pigmen spawn nowhere. */
    static int highestLimit(RegistryAccess registries) {
        return Math.max(highest(registries.lookupOrThrow(Registries.BIOME).getDataMap(BIOMES).values()),
                highest(registries.lookupOrThrow(Registries.STRUCTURE).getDataMap(STRUCTURES).values()));
    }

    private static int highest(Collection<PigmanSpawns> entries) {
        return entries.stream().mapToInt(PigmanSpawns::limit).max().orElse(0);
    }
}
