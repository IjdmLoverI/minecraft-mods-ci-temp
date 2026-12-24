package io.github.ijdmloveri.classicpigman;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.slf4j.Logger;

/**
 * All spawn entries of the data packs. The files are those of the NeoForge version, NeoForge data maps, read here the
 * same way: {@code data/classicpigman/data_maps/worldgen/{biome,structure}/zombie_pigman_spawns.json}.
 */
record PigmanSpawnData(Map<ResourceKey<Biome>, PigmanSpawns> biomes, Map<ResourceKey<Structure>, PigmanSpawns> structures) {
    static final Identifier ID = ClassicPigman.id("zombie_pigman_spawns");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final PigmanSpawnData NOTHING = new PigmanSpawnData(Map.of(), Map.of());
    /**
     * The entries belong to the loaded data packs of a server, which are the key here. So /reload replaces them, a failed
     * /reload does not, and they go with the server.
     */
    private static final Map<ReloadableServerResources, PigmanSpawnData> LOADED = Collections.synchronizedMap(new WeakHashMap<>());
    private static final String CONDITIONS = "neoforge:conditions";

    static PigmanSpawnData of(ServerLevel level) {
        return LOADED.getOrDefault(level.getServer().getServerResources().managers(), NOTHING);
    }

    /** The highest limit of all places, 0 if pigmen spawn nowhere. */
    int highestLimit() {
        return Math.max(highest(this.biomes), highest(this.structures));
    }

    private static int highest(Map<?, PigmanSpawns> entries) {
        return entries.values().stream().mapToInt(PigmanSpawns::limit).max().orElse(0);
    }

    /** One file: first replace, then the values in their order, then remove. */
    private record File(boolean replace, Map<ExtraCodecs.TagOrElementLocation, PigmanSpawns> values, List<ExtraCodecs.TagOrElementLocation> remove) {
        /** The value itself, or the long form {"value": ...}. */
        private static final Codec<PigmanSpawns> ENTRY =
                Codec.either(PigmanSpawns.CODEC.fieldOf("value").codec(), PigmanSpawns.CODEC).xmap(Either::unwrap, Either::right);
        private static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("replace", false).forGetter(File::replace),
                ExtraCodecs.strictUnboundedMap(ExtraCodecs.TAG_OR_ELEMENT_ID, ENTRY).fieldOf("values").forGetter(File::values),
                ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("remove", List.of()).forGetter(File::remove)).apply(i, File::new));
    }

    /** A file and the name of its pack, for the log. */
    record Source(String pack, JsonElement json) {}

    /** The entries of all packs, from the lowest to the highest. A file with a mistake is left out. */
    static <T> Map<ResourceKey<T>, PigmanSpawns> merge(HolderLookup.Provider registries, ResourceKey<Registry<T>> registry, List<Source> sources) {
        HolderLookup.RegistryLookup<T> lookup = registries.lookupOrThrow(registry);
        Map<ResourceKey<T>, PigmanSpawns> result = new HashMap<>();
        for (Source source : sources) {
            File file;
            try {
                file = File.CODEC.parse(JsonOps.INSTANCE, withoutConditions(source)).getOrThrow();
            } catch (RuntimeException e) {
                LOGGER.error("Could not read the spawn data of zombie pigmen for {} in pack {}", registry.identifier(), source.pack, e);
                continue;
            }
            if (file.replace) {
                result.clear();
            }
            file.values.forEach((id, spawns) -> {
                List<ResourceKey<T>> keys = resolve(lookup, registry, id);
                if (keys.isEmpty() && !id.tag()) {
                    LOGGER.error("Spawn data of zombie pigmen in pack {}: there is no {} {}", source.pack, registry.identifier(), id.id());
                }
                keys.forEach(key -> result.put(key, spawns));
            });
            file.remove.forEach(id -> resolve(lookup, registry, id).forEach(result::remove));
        }
        return Map.copyOf(result);
    }

    private static <T> List<ResourceKey<T>> resolve(HolderLookup.RegistryLookup<T> lookup, ResourceKey<Registry<T>> registry, ExtraCodecs.TagOrElementLocation id) {
        if (id.tag()) {
            return lookup.get(TagKey.create(registry, id.id())).stream()
                    .flatMap(HolderSet::stream).flatMap(holder -> holder.unwrapKey().stream()).toList();
        }
        return lookup.get(ResourceKey.create(registry, id.id())).map(Holder.Reference::key).stream().toList();
    }

    /** NeoForge's conditions cannot be checked here. Such an entry is left out, better no pigmen than unwanted ones. */
    private static JsonElement withoutConditions(Source source) {
        if (!(source.json instanceof JsonObject file) || !(file.get("values") instanceof JsonObject values)) {
            return source.json;
        }
        JsonObject kept = new JsonObject();
        values.entrySet().forEach(entry -> {
            if (entry.getValue() instanceof JsonObject value && value.has(CONDITIONS)) {
                LOGGER.warn("Spawn data of zombie pigmen in pack {}: {} is left out, {} only works on NeoForge", source.pack, entry.getKey(), CONDITIONS);
            } else {
                kept.add(entry.getKey(), entry.getValue());
            }
        });
        JsonObject result = file.deepCopy();
        result.add("values", kept);
        return result;
    }

    /** Forge makes a new one for each time the data packs are loaded. */
    static final class Loader extends SimplePreparableReloadListener<PigmanSpawnData> {
        private final ReloadableServerResources resources;
        private final HolderLookup.Provider registries;

        /** The registries must have the tags that are being loaded. */
        Loader(ReloadableServerResources resources, HolderLookup.Provider registries) {
            this.resources = resources;
            this.registries = registries;
        }

        @Override
        protected PigmanSpawnData prepare(ResourceManager files, ProfilerFiller profiler) {
            return new PigmanSpawnData(this.load(files, Registries.BIOME), this.load(files, Registries.STRUCTURE));
        }

        @Override
        protected void apply(PigmanSpawnData data, ResourceManager files, ProfilerFiller profiler) {
            LOADED.put(this.resources, data);
        }

        private <T> Map<ResourceKey<T>, PigmanSpawns> load(ResourceManager files, ResourceKey<Registry<T>> registry) {
            Identifier file = ID.withPath(name -> "data_maps/" + registry.identifier().getPath() + "/" + name + ".json");
            return merge(this.registries, registry, files.getResourceStack(file).stream().map(Loader::read).toList());
        }

        private static Source read(Resource resource) {
            try (Reader reader = resource.openAsReader()) {
                return new Source(resource.sourcePackId(), JsonParser.parseReader(reader));
            } catch (IOException | RuntimeException e) {
                LOGGER.error("Could not read a spawn data file of zombie pigmen in pack {}", resource.sourcePackId(), e);
                return new Source(resource.sourcePackId(), JsonParser.parseString("{\"values\": {}}"));
            }
        }
    }
}
