package io.github.ijdmloveri.doublegates.test;

import static io.github.ijdmloveri.doublegates.test.Rig.MIDDLE;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.ijdmloveri.doublegates.DoubleGateBlock;
import io.github.ijdmloveri.doublegates.DoubleGates;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** All 26 gates against the gate of the game that they are made from, and against their files. */
public final class DataTests {
    private interface Check {
        void of(DoubleGates.Set set, DoubleGateBlock gate, boolean farm);
    }

    private static void all(Check check) {
        for (DoubleGates.Set set : DoubleGates.sets()) {
            check.of(set, set.fence(), false);
            check.of(set, set.farm(), true);
        }
    }

    private static Identifier id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    // ---- recipes ----

    private static void crafts(Rig rig, int width, List<ItemStack> items, Block gate) {
        CraftingInput input = CraftingInput.of(width, items.size() / width, items);
        List<RecipeHolder<?>> found = new ArrayList<>();
        for (RecipeHolder<?> holder : rig.level.getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof CraftingRecipe recipe && recipe.matches(input, rig.level)) {
                found.add(holder);
            }
        }
        if (gate == null) {
            rig.ok(found.isEmpty(), items + " makes " + found);
            return;
        }
        rig.ok(found.size() == 1, items + " fits " + found.size() + " recipes: " + found);
        rig.ok(found.getFirst().id().identifier().equals(id(gate)), items + " makes " + found.getFirst().id());
        ItemStack result = ((CraftingRecipe) found.getFirst().value()).assemble(input);
        rig.ok(result.is(gate.asItem()) && result.getCount() == 1, items + " makes " + result);
    }

    @GameTest(maxTicks = 100, padding = 6)
    public void recipes(GameTestHelper t) {
        Rig rig = new Rig(t);
        ItemStack no = ItemStack.EMPTY;
        ItemStack s = new ItemStack(Items.STICK);
        for (DoubleGates.Set set : DoubleGates.sets()) {
            ItemStack p = planks(set);
            ItemStack q = planks(DoubleGates.sets().get((DoubleGates.sets().indexOf(set) + 1) % 13));
            crafts(rig, 3, List.of(s, s, s, s, p, s, s, p, s), set.fence());
            crafts(rig, 3, List.of(s, p, s, s, p, s, s, p, s), set.farm());
            crafts(rig, 3, List.of(s, p, s, s, p, s, no, no, no), set.vanilla());
            crafts(rig, 3, List.of(s, p, s, s, p, s, s, s, s), null);
            crafts(rig, 3, List.of(s, p, s, s, q, s, s, p, s), null);
            crafts(rig, 3, List.of(s, s, s, s, p, s, s, q, s), null);
        }
        t.succeed();
    }

    private static ItemStack planks(DoubleGates.Set set) {
        return new ItemStack(BuiltInRegistries.ITEM.getValueOrThrow(ResourceKey.create(Registries.ITEM, Identifier.withDefaultNamespace(set.wood() + "_planks"))));
    }

    /** The recipe book learns both when the player gets the planks, and files them where the vanilla gate is. */
    @GameTest(maxTicks = 100, padding = 6)
    public void recipe_book(GameTestHelper t) {
        Rig rig = new Rig(t);
        ServerPlayer player = rig.player(GameType.SURVIVAL);
        var recipes = rig.level.getServer().getRecipeManager();
        all((set, gate, farm) -> {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, id(gate));
            AdvancementHolder advancement = rig.level.getServer().getAdvancements().get(id(gate).withPrefix("recipes/redstone/"));
            rig.ok(advancement != null, "no advancement for " + gate);
            rig.ok(!player.getRecipeBook().contains(key), "known too early: " + gate);
            ShapedRecipe ours = (ShapedRecipe) recipes.byKey(key).orElseThrow().value();
            ShapedRecipe vanilla = (ShapedRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, id(set.vanilla()))).orElseThrow().value();
            rig.ok(ours.category() == vanilla.category(), "category of " + gate + ": " + ours.category());
            rig.ok(ours.group().equals(farm ? "double_farm_gate" : "wooden_double_fence_gate"), "group of " + gate + ": " + ours.group());
        });
        all((set, gate, farm) -> {
            player.getInventory().setItem(3, planks(set));
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), planks(set));
            rig.ok(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, id(gate))), "not learned: " + gate);
        });
        t.succeed();
    }

    // ---- compared with the vanilla gate ----

    @GameTest(maxTicks = 100, padding = 6)
    public void same_tags(GameTestHelper t) {
        Rig rig = new Rig(t);
        all((set, gate, farm) -> {
            Set<?> blocks = tags(set.vanilla().defaultBlockState().tags());
            Set<?> ours = tags(gate.defaultBlockState().tags());
            rig.ok(blocks.size() >= 4 && blocks.equals(ours), gate + ": block tags " + ours + ", vanilla " + blocks);
            Set<?> items = tags(new ItemStack(set.vanilla()).tags());
            Set<?> ourItems = tags(new ItemStack(gate).tags());
            rig.ok(!items.isEmpty() && items.equals(ourItems), gate + ": item tags " + ourItems + ", vanilla " + items);
        });
        t.succeed();
    }

    /** -Ddouble_gates.skipCommonTags=true for Forge, where the common tags leave out two woods. */
    private static Set<TagKey<?>> tags(Stream<? extends TagKey<?>> tags) {
        return tags.filter(tag -> !Boolean.getBoolean("double_gates.skipCommonTags") || !tag.location().getNamespace().equals("c")).collect(Collectors.toSet());
    }

    /** Every state of a half against the same state of the vanilla gate. */
    @GameTest(maxTicks = 100, padding = 6)
    public void same_properties_and_shapes(GameTestHelper t) {
        Rig rig = new Rig(t);
        BlockPos pos = t.absolutePos(MIDDLE);
        all((set, gate, farm) -> {
            for (BlockState ours : gate.getStateDefinition().getPossibleStates()) {
                DoubleGateBlock.OpenState open = ours.getValue(DoubleGateBlock.OPEN_STATE);
                // "open" can be wrong in an old world. What counts is open_state.
                BlockState vanilla = set.vanilla().withPropertiesOf(ours).setValue(FenceGateBlock.OPEN, open != DoubleGateBlock.OpenState.CLOSED);
                Object[][] pairs = {
                    {"shape", ours.getShape(rig.level, pos).toAabbs(), outline(ours, vanilla.setValue(FenceGateBlock.IN_WALL, false).getShape(rig.level, pos).toAabbs())},
                    {"collision", ours.getCollisionShape(rig.level, pos, CollisionContext.empty()).toAabbs(), vanilla.getCollisionShape(rig.level, pos, CollisionContext.empty()).toAabbs()},
                    {"support", ours.getBlockSupportShape(rig.level, pos).toAabbs(), vanilla.getBlockSupportShape(rig.level, pos).toAabbs()},
                    {"walking", ours.isPathfindable(PathComputationType.LAND), vanilla.isPathfindable(PathComputationType.LAND)},
                    {"swimming", ours.isPathfindable(PathComputationType.WATER), vanilla.isPathfindable(PathComputationType.WATER)},
                    {"flying", ours.isPathfindable(PathComputationType.AIR), vanilla.isPathfindable(PathComputationType.AIR)},
                    {"hardness", ours.getDestroySpeed(rig.level, pos), vanilla.getDestroySpeed(rig.level, pos)},
                    {"resistance", ours.getBlock().getExplosionResistance(), vanilla.getBlock().getExplosionResistance()},
                    {"map colour", ours.getMapColor(rig.level, pos), vanilla.getMapColor(rig.level, pos)},
                    {"sound", ours.getSoundType(), WoodType.values().filter(type -> type.name().equals(set.wood())).findFirst().orElseThrow().soundType()},
                    {"instrument", ours.instrument(), vanilla.instrument()},
                    {"lit by lava", ours.ignitedByLava(), vanilla.ignitedByLava()},
                    {"solid", ours.isSolid(), vanilla.isSolid()},
                    {"water", ours.canBeReplaced(Fluids.WATER), vanilla.canBeReplaced(Fluids.WATER)},
                    {"tool", ours.requiresCorrectToolForDrops(), vanilla.requiresCorrectToolForDrops()},
                    {"light", ours.getLightDampening(), vanilla.getLightDampening()},
                    {"fire", FlammableBlockRegistry.getDefaultInstance().get(gate), FlammableBlockRegistry.getDefaultInstance().get(set.vanilla())},
                };
                for (Object[] pair : pairs) {
                    rig.ok(pair[1].equals(pair[2]), ours + ": " + pair[0] + " is " + pair[1] + ", vanilla " + pair[2]);
                }
            }
            Item ours = gate.asItem();
            Item vanilla = set.vanilla().asItem();
            ours.components().keySet().forEach(type -> {
                if (type != DataComponents.ITEM_NAME && type != DataComponents.ITEM_MODEL) {
                    rig.ok(java.util.Objects.equals(ours.components().get(type), vanilla.components().get(type)), gate + ": item component " + type);
                }
            });
            rig.ok(ours.components().keySet().equals(vanilla.components().keySet()), gate + ": item components " + ours.components().keySet());
            boolean burns = !Set.of("crimson", "warped").contains(set.wood());
            rig.ok((FlammableBlockRegistry.getDefaultInstance().get(gate).getBurnOdds() > 0) == burns, gate + ": burns");
        });
        // The two that are easy to get wrong together with vanilla: a wall of 1.5 blocks when closed, nothing when open.
        BlockState state = Rig.OAK.defaultBlockState();
        rig.ok(state.getCollisionShape(rig.level, pos).max(Direction.Axis.Y) == 1.5, "not 1.5 high");
        rig.ok(state.setValue(DoubleGateBlock.OPEN_STATE, DoubleGateBlock.OpenState.INWARDS).getCollisionShape(rig.level, pos).isEmpty(), "not free when open");
        t.succeed();
    }

    /** Closed: the one of the vanilla gate. Open: from there to the edge of the block on the side where the leaves point. */
    private static List<AABB> outline(BlockState state, List<AABB> closed) {
        Direction facing = state.getValue(FenceGateBlock.FACING);
        Direction leaves = switch (state.getValue(DoubleGateBlock.OPEN_STATE)) {
            case CLOSED -> null;
            case OUTWARDS -> facing;
            case INWARDS -> facing.getOpposite();
        };
        return leaves == null ? closed : List.of(switch (leaves) {
            case NORTH -> new AABB(0, 0, 0, 1, 1, 0.625);
            case SOUTH -> new AABB(0, 0, 0.375, 1, 1, 1);
            case WEST -> new AABB(0, 0, 0, 0.625, 1, 1);
            default -> new AABB(0.375, 0, 0, 1, 1, 1);
        });
    }

    /** Vanilla gate, double fence gate, double farm gate, only in the building blocks. */
    @GameTest(maxTicks = 100, padding = 6)
    public void creative_tabs(GameTestHelper t) {
        Rig rig = new Rig(t);
        CreativeModeTabs.tryRebuildTabContents(rig.level.enabledFeatures(), false, rig.level.registryAccess());
        List<Item> building = items(CreativeModeTabs.BUILDING_BLOCKS);
        List<Item> redstone = items(CreativeModeTabs.REDSTONE_BLOCKS);
        for (DoubleGates.Set set : DoubleGates.sets()) {
            List<Item> expected = List.of(set.vanilla().asItem(), set.fence().asItem(), set.farm().asItem());
            int at = building.indexOf(expected.getFirst());
            rig.ok(at >= 0 && building.subList(at, at + 3).equals(expected), "order in the tab: " + set.wood());
            rig.ok(building.stream().filter(expected::contains).count() == 3, "twice in the tab: " + set.wood());
            rig.ok(redstone.stream().noneMatch(expected.subList(1, 3)::contains), "in the redstone tab: " + set.wood());
        }
        t.succeed();
    }

    private static List<Item> items(ResourceKey<CreativeModeTab> key) {
        return BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key).getDisplayItems().stream().map(ItemStack::getItem).toList();
    }

    // ---- files ----

    private static JsonObject json(Rig rig, String path) {
        try (InputStream in = DoubleGates.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                rig.t.fail("missing: " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String path(String id, String folder, String ending) {
        Identifier name = Identifier.parse(id);
        return "assets/" + name.getNamespace() + "/" + folder + "/" + name.getPath() + ending;
    }

    private static boolean resource(String path) {
        return DoubleGates.class.getClassLoader().getResource(path) != null;
    }

    /** The server of some loaders has no pictures of the game. The models are the same files as in the Fabric version, whose tests see them. */
    private static final boolean GAME_TEXTURES = resource("assets/minecraft/textures/block/stone.png");

    /** Follows the parents, collects the textures, and looks whether every face has one that exists. */
    private static void model(Rig rig, String id, boolean lowered) {
        Map<String, String> textures = new java.util.HashMap<>();
        JsonElement elements = null;
        for (String next = id; next != null; ) {
            JsonObject model = json(rig, path(next, "models", ".json"));
            if (model.has("textures")) {
                model.getAsJsonObject("textures").entrySet().forEach(e -> textures.putIfAbsent(e.getKey(), e.getValue().getAsString()));
            }
            if (elements == null) {
                elements = model.get("elements");
            }
            next = model.has("parent") ? model.get("parent").getAsString() : null;
        }
        rig.ok(elements != null, "no elements: " + id);
        Set<String> used = new HashSet<>(Set.of("#particle"));
        double top = -99;
        for (JsonElement element : elements.getAsJsonArray()) {
            top = Math.max(top, element.getAsJsonObject().getAsJsonArray("to").get(1).getAsDouble());
            element.getAsJsonObject().getAsJsonObject("faces").entrySet().forEach(f -> used.add(f.getValue().getAsJsonObject().get("texture").getAsString()));
        }
        rig.ok(top == (lowered ? 13 : 16), id + " is " + top + " high");
        for (String texture : used) {
            for (int i = 0; texture != null && texture.startsWith("#") && i < 5; i++) {
                texture = textures.get(texture.substring(1));
            }
            rig.ok(texture != null && !texture.startsWith("#"), id + " has a face without a texture");
            rig.ok(!GAME_TEXTURES || resource(path(texture, "textures", ".png")), "missing texture " + texture + " in " + id);
            rig.ok(texture.startsWith("minecraft:"), "not a texture of the game: " + texture);
        }
    }

    @GameTest(maxTicks = 200, padding = 6)
    public void models_textures_and_names(GameTestHelper t) {
        Rig rig = new Rig(t);
        JsonObject names = json(rig, "assets/double_gates/lang/en_us.json");
        JsonObject vanillaNames = json(rig, "assets/minecraft/lang/en_us.json");
        all((set, gate, farm) -> {
            String name = id(gate).getPath();
            JsonObject variants = json(rig, "assets/double_gates/blockstates/" + name + ".json").getAsJsonObject("variants");
            Set<String> used = new HashSet<>();
            for (BlockState state : gate.getStateDefinition().getPossibleStates()) {
                List<String> fitting = variants.keySet().stream().filter(key -> fits(state, key)).toList();
                rig.ok(fitting.size() == 1, state + " has " + fitting.size() + " variants");
                String model = variants.getAsJsonObject(fitting.getFirst()).get("model").getAsString();
                boolean lowered = !farm && state.getValue(FenceGateBlock.IN_WALL);
                DoubleGateBlock.OpenState open = state.getValue(DoubleGateBlock.OPEN_STATE);
                String expected = "double_gates:block/" + name + (lowered ? "_wall_" : "_") + state.getValue(DoubleGateBlock.PART).getSerializedName()
                        + (open == DoubleGateBlock.OpenState.CLOSED ? "" : "_" + open.getSerializedName());
                rig.ok(model.equals(expected), state + " looks like " + model);
                model(rig, model, lowered);
                used.addAll(fitting);
            }
            rig.ok(used.size() == variants.size(), name + " has variants for no state");
            model(rig, json(rig, "assets/double_gates/items/" + name + ".json").getAsJsonObject("model").get("model").getAsString(), false);
            String vanilla = vanillaNames.get(set.vanilla().getDescriptionId()).getAsString();
            String expected = vanilla.replace("Fence Gate", farm ? "Double Farm Gate" : "Double Fence Gate");
            rig.ok(names.has(gate.getDescriptionId()) && names.get(gate.getDescriptionId()).getAsString().equals(expected) && !expected.equals(vanilla),
                    "name of " + gate + ": " + names.get(gate.getDescriptionId()) + " instead of " + expected);
            rig.ok(gate.asItem().getDescriptionId().equals(gate.getDescriptionId()), "the item has another name");
        });
        rig.ok(names.size() == 26, "names: " + names.size());
        t.succeed();
    }

    private static boolean fits(BlockState state, String variant) {
        for (String part : variant.split(",")) {
            String[] pair = part.split("=");
            var property = state.getBlock().getStateDefinition().getProperty(pair[0]);
            if (property == null || !name(state, property).equals(pair[1])) {
                return false;
            }
        }
        return true;
    }

    private static <T extends Comparable<T>> String name(BlockState state, net.minecraft.world.level.block.state.properties.Property<T> property) {
        return property.getName(state.getValue(property));
    }
}
