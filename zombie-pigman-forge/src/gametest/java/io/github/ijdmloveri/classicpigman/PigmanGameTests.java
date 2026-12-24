package io.github.ijdmloveri.classicpigman;

import com.google.common.collect.HashMultiset;
import com.google.common.collect.Lists;
import com.google.common.collect.Multiset;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.RegisterEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Runs on a server without a window: ./gradlew runGameTestServer */
@EventBusSubscriber(modid = ClassicPigman.ID)
public final class PigmanGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Only a safety net, the test server runs about a thousand ticks per second. */
    private static final int MAX_TICKS = 40000;

    /** Tests that need a lot of room or time run alone. Reach is how far the test goes in the direction of x. */
    private record Case(String name, ResourceKey<Level> level, boolean alone, int reach, Consumer<GameTestHelper> body) {
        Case(String name, Consumer<GameTestHelper> body) {
            this(name, Level.NETHER, false, 8, body);
        }

        static Case alone(String name, Consumer<GameTestHelper> body) {
            return wide(name, 8, body);
        }

        static Case wide(String name, int reach, Consumer<GameTestHelper> body) {
            return new Case(name, Level.NETHER, true, reach, body);
        }
    }

    private static final List<Case> CASES = List.of(
            new Case("stats_and_sword", PigmanGameTests::statsAndSword),
            new Case("speed_calm_and_angry", PigmanGameTests::speedCalmAndAngry),
            new Case("weapon_damage_per_difficulty", PigmanGameTests::weaponDamagePerDifficulty),
            new Case("neutral_until_hit", PigmanGameTests::neutralUntilHit),
            new Case("hit_angers_only_pigmen", PigmanGameTests::hitAngersOnlyPigmen),
            new Case("zombified_piglins_do_not_anger_pigmen", PigmanGameTests::piglinsDoNotAngerPigmen),
            new Case("hit_zombie_does_not_anger_pigmen", PigmanGameTests::hitZombieDoesNotAngerPigmen),
            new Case("creative_player_is_ignored", PigmanGameTests::creativePlayerIsIgnored),
            new Case("hit_without_line_of_sight", PigmanGameTests::hitWithoutLineOfSight),
            new Case("one_hit_kill_calls_nobody", PigmanGameTests::oneHitKillCallsNobody),
            new Case("other_players_are_attacked_too", PigmanGameTests::otherPlayersAreAttackedToo),
            new Case("death_is_not_forgiven", PigmanGameTests::deathIsNotForgiven),
            new Case("mob_attacker", PigmanGameTests::mobAttacker),
            new Case("anger_time", PigmanGameTests::angerTime),
            new Case("anger_renews_in_sight", PigmanGameTests::angerRenewsInSight),
            new Case("anger_ends_out_of_sight", PigmanGameTests::angerEndsOutOfSight),
            new Case("anger_is_saved", PigmanGameTests::angerIsSaved),
            new Case("foreign_target", PigmanGameTests::foreignTarget),
            Case.alone("refused_target", PigmanGameTests::refusedTarget),
            Case.alone("late_call_of_zombie", PigmanGameTests::lateCallOfZombie),
            Case.alone("search_is_rare", PigmanGameTests::searchIsRare),
            Case.alone("reinforcement", PigmanGameTests::reinforcement),
            new Case("only_angry_pigmen_stop_sleep", PigmanGameTests::onlyAngryPigmenStopSleep),
            new Case("fire_does_not_hurt", PigmanGameTests::fireDoesNotHurt),
            new Case("lava_does_not_hurt", PigmanGameTests::lavaDoesNotHurt),
            new Case("hostile_death_counts_for_the_player", PigmanGameTests::hostileDeathCountsForThePlayer),
            new Case("water_does_not_convert", PigmanGameTests::waterDoesNotConvert),
            new Case("old_drops_only", PigmanGameTests::oldDropsOnly),
            new Case("experience", PigmanGameTests::experience),
            new Case("spawn_egg", PigmanGameTests::spawnEgg),
            new Case("game_spawn_lists", PigmanGameTests::gameSpawnLists),
            new Case("pigman_spawn_data", PigmanGameTests::pigmanSpawnData),
            new Case("normal_monster", PigmanGameTests::normalMonster),
            Case.alone("limits", PigmanGameTests::limits),
            Case.wide("natural_groups", 64, PigmanGameTests::naturalGroups),
            Case.wide("spawner_tick", 64, PigmanGameTests::spawnerTick),
            Case.wide("no_spawns_next_door", 64, PigmanGameTests::noSpawnsNextDoor),
            new Case("spawn_data_format", PigmanGameTests::spawnDataFormat),
            Case.wide("call_reaches_35_blocks_and_is_passed_on", 80, PigmanGameTests::callRange),
            Case.alone("drop_chances", PigmanGameTests::dropChances),
            Case.alone("babies_and_jockeys", PigmanGameTests::babiesAndJockeys),
            new Case("portal_spawns", Level.OVERWORLD, true, 8, PigmanGameTests::portalSpawns),
            Case.alone("own_pigmen_despawn", PigmanGameTests::ownPigmenDespawn),
            Case.alone("spawners_installed", PigmanGameTests::spawnersInstalled),
            new Case("spawn_data_files", PigmanGameTests::spawnDataFiles),
            new Case("creative_player_is_not_kept_as_target", PigmanGameTests::creativePlayerIsNotKeptAsTarget),
            new Case("egg_in_the_creative_tab", PigmanGameTests::eggInTheCreativeTab));

    private PigmanGameTests() {}

    private static ResourceKey<Consumer<GameTestHelper>> key(String name) {
        return ResourceKey.create(Registries.TEST_FUNCTION, ClassicPigman.id(name));
    }

    @SubscribeEvent
    static void functions(RegisterEvent event) {
        CASES.forEach(c -> event.register(Registries.TEST_FUNCTION, key(c.name).identifier(), () -> prepared(c)));
    }

    /**
     * The test server only keeps the chunk of the test itself ticking. A mob next door would stand still, or, while
     * its chunk still changes its state, be stored and loaded again as a new object. So the test only starts when all
     * chunks it uses tick. Mobs of older tests may still be around then, and could walk in.
     */
    private static Consumer<GameTestHelper> prepared(Case c) {
        return t -> {
            List<BlockPos> corners = new ArrayList<>();
            for (int x = -8; x <= c.reach; x += 8) {
                for (int z = -16; z <= 16; z += 8) {
                    corners.add(t.absolutePos(new BlockPos(x, 0, z)));
                }
            }
            waitUntil(t, () -> loaded(chunksTick(t, corners)), "the chunks tick", () -> {
                if (c.alone) {
                    removeAll(t, Mob.class);
                }
                c.body.accept(t);
            });
        };
    }

    private static boolean chunksTick(GameTestHelper t, List<BlockPos> corners) {
        if (corners.stream().allMatch(t.getLevel()::isPositionEntityTicking)) {
            return true;
        }
        corners.stream().map(ChunkPos::containing).distinct().forEach(chunk -> t.getLevel().setChunkForced(chunk.x(), chunk.z(), true));
        return false;
    }

    /** The test server does not wait between ticks, but chunks need real time to load. */
    private static boolean loaded(boolean ready) {
        if (!ready) {
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return ready;
    }

    /**
     * All waiting goes through sequences. GameTestHelper.runAfterDelay() must not be called from something that it
     * runs itself: the game changes the map of waiting actions while it goes through it, and can crash.
     */
    private static void waitUntil(GameTestHelper t, BooleanSupplier ready, String what, Runnable action) {
        t.startSequence().thenWaitUntil(() -> t.assertTrue(ready.getAsBoolean(), what)).thenExecute(action);
    }

    private static void removeAll(GameTestHelper t, Class<? extends Mob> type) {
        Lists.newArrayList(t.getLevel().getAllEntities()).stream().filter(type::isInstance).forEach(Entity::discard);
    }

    /** Data packs for the test server only: the list of tests, and spawn data for biomes of the End for the tests of the spawner. */
    @SubscribeEvent
    static void testDataPacks(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA && !Boolean.getBoolean("classicpigman.census")) {
            addPack("tests", writeTests(), event);
            addPack("testpack", ModList.getModFileById(ClassicPigman.ID).getFile().findResource("testpack"), event);
        }
    }

    private static void addPack(String name, Path files, AddPackFindersEvent event) {
        PackLocationInfo info = new PackLocationInfo(ClassicPigman.ID + "/" + name, Component.literal("Pigman " + name), PackSource.BUILT_IN, Optional.empty());
        Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(files), PackType.SERVER_DATA,
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) {
            throw new IllegalStateException("no data pack in " + files);
        }
        event.addRepositorySource(packs -> packs.accept(pack));
    }

    /** Forge has no event for tests, the game reads them from data packs. So the list above is written as one. */
    private static Path writeTests() {
        Path pack = FMLPaths.GAMEDIR.get().resolve("generated-tests");
        deleteFolder(pack); // or a test that is no longer in the list would still be there
        write(pack.resolve("pack.mcmeta"), "{\"pack\": {\"description\": \"The game tests\", \"min_format\": 121, \"max_format\": 121}}");
        Path data = pack.resolve("data").resolve(ClassicPigman.ID);
        String noEnvironment = "{\"type\": \"minecraft:all_of\", \"definitions\": []}";
        write(data.resolve("test_environment/default.json"), noEnvironment);
        for (Case c : CASES) {
            String where = c.alone ? "alone/" + c.name : "default";
            write(data.resolve("test_environment/" + where + ".json"), noEnvironment);
            write(data.resolve("test_instance/" + c.name + ".json"), """
                    {"type": "minecraft:function", "function": "%1$s:%2$s", "environment": "%1$s:%3$s", "dimension": "%4$s",
                    "structure": "minecraft:empty", "max_ticks": %5$d, "setup_ticks": 0, "required": true, "padding": 24}
                    """.formatted(ClassicPigman.ID, c.name, where, c.level.identifier(), MAX_TICKS));
        }
        return pack;
    }

    private static void deleteFolder(Path folder) {
        if (Files.exists(folder)) {
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void floor(GameTestHelper t) {
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                t.setBlock(new BlockPos(x, 0, z), Blocks.NETHERRACK);
                for (int y = 1; y <= 5; y++) {
                    t.setBlock(new BlockPos(x, y, z), Math.abs(x) == 8 || Math.abs(z) == 8 ? Blocks.GLASS : Blocks.AIR);
                }
            }
        }
    }

    private static ZombiePigman pigman(GameTestHelper t, int x, int z) {
        ZombiePigman mob = t.spawn(ClassicPigman.ZOMBIE_PIGMAN.get(), new BlockPos(x, 1, z), EntitySpawnReason.SPAWN_ITEM_USE);
        mob.setBaby(false);
        mob.setPersistenceRequired();
        return mob;
    }

    private static ServerPlayer player(GameTestHelper t, int x, int z) {
        ServerPlayer player = joinSurvivalPlayer(t);
        BlockPos pos = t.absolutePos(new BlockPos(x, 1, z));
        player.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        t.getLevel().getChunkSource().move(player);
        // Mobs ignore invulnerable players, so the test player just gets a lot of health.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        player.setHealth(1000.0F);
        return player;
    }

    /**
     * makeMockServerPlayerInLevel() always answers "creative" to gameMode(), whatever setGameMode() says,
     * and angry mobs calm down at once when their target is a creative player. So the tests log in their own player.
     */
    private static ServerPlayer joinSurvivalPlayer(GameTestHelper t) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-player"), false);
        ServerPlayer player = new ServerPlayer(t.getLevel().getServer(), t.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        t.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private static void hit(GameTestHelper t, Mob mob, LivingEntity attacker) {
        DamageSources damage = t.getLevel().damageSources();
        DamageSource source = attacker instanceof Player player ? damage.playerAttack(player) : damage.mobAttack(attacker);
        mob.hurtServer(t.getLevel(), source, 1.0F);
    }

    /**
     * Runs the action once the mob has lived for so many ticks. The test server does not wait between its ticks,
     * and a mob only starts to tick when the chunks around it are ready, so test ticks alone say nothing.
     */
    private static void after(GameTestHelper t, Mob clock, int ticks, Runnable action) {
        waitUntil(t, () -> clock.tickCount >= ticks, "a mob has lived for " + ticks + " ticks", action);
    }

    private static <T extends Mob> T calm(GameTestHelper t, EntityType<T> type, int x, int z) {
        T mob = t.spawn(type, new BlockPos(x, 1, z), EntitySpawnReason.SPAWN_ITEM_USE);
        mob.setBaby(false);
        mob.setPersistenceRequired();
        return mob;
    }

    private static void leave(GameTestHelper t, ServerPlayer player) {
        t.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void statsAndSword(GameTestHelper t) {
        floor(t);
        for (int i = 0; i < 20; i++) {
            ZombiePigman mob = pigman(t, 0, 0);
            t.assertTrue(mob.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.GOLDEN_SWORD), "always holds a golden sword");
            t.assertValueEqual(mob.getAttributeBaseValue(Attributes.MAX_HEALTH), 20.0, "health");
            t.assertValueEqual(mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 5.0, "damage");
            t.assertValueEqual(mob.getAttributeBaseValue(Attributes.ARMOR), 2.0, "armor");
            t.assertValueEqual(mob.getAttributeBaseValue(Attributes.SPAWN_REINFORCEMENTS_CHANCE), 0.0, "base chance of reinforcements");
            mob.discard();
        }
        EntityType<?> type = ClassicPigman.ZOMBIE_PIGMAN.get();
        t.assertTrue(type.builtInRegistryHolder().is(EntityTypeTags.UNDEAD), "counts as undead");
        ItemStack egg = ClassicPigman.SPAWN_EGG.get().getDefaultInstance();
        t.assertValueEqual(BuiltInRegistries.ITEM.getKey(egg.getItem()), ClassicPigman.id("zombie_pigman_spawn_egg"), "id of the egg");
        t.assertValueEqual(SpawnEggItem.getType(egg), type, "mob in the egg");
        t.succeed();
    }

    private static void neutralUntilHit(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 3, 0);
        ZombiePigman mob = pigman(t, -3, 0);
        after(t, mob, 80, () -> {
            boolean calm = mob.getTarget() == null && !mob.isAngry();
            leave(t, player);
            t.assertTrue(calm, "a pigman next to a player stays calm");
            t.succeed();
        });
    }

    private static void hitAngersOnlyPigmen(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman friend = pigman(t, -4, 3);
        ZombifiedPiglin piglin = t.spawn(EntityTypes.ZOMBIFIED_PIGLIN, new BlockPos(-4, 1, -3), EntitySpawnReason.SPAWN_ITEM_USE);
        after(t, friend, 20, () -> hit.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1.0F));
        after(t, friend, 60, () -> {
            boolean hitAngry = hit.getTarget() == player;
            boolean friendAngry = friend.getTarget() == player;
            boolean piglinCalm = piglin.getTarget() == null;
            leave(t, player);
            t.assertTrue(hitAngry, "the hit pigman attacks the player");
            t.assertTrue(friendAngry, "the other pigman attacks the player");
            t.assertTrue(piglinCalm, "the zombified piglin does not care");
            t.succeed();
        });
    }

    private static void piglinsDoNotAngerPigmen(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman pigman = pigman(t, -4, 3);
        ZombifiedPiglin piglin = calm(t, EntityTypes.ZOMBIFIED_PIGLIN, 0, 0);
        ZombifiedPiglin otherPiglin = calm(t, EntityTypes.ZOMBIFIED_PIGLIN, -4, -3);
        after(t, pigman, 20, () -> piglin.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1.0F));
        after(t, pigman, 140, () -> {
            boolean piglinAngry = piglin.getTarget() == player;
            boolean otherAngry = otherPiglin.getTarget() == player;
            boolean pigmanCalm = pigman.getTarget() == null && !pigman.isAngry();
            leave(t, player);
            t.assertTrue(piglinAngry, "a hit zombified piglin attacks the player as before");
            t.assertTrue(otherAngry, "zombified piglins still call each other");
            t.assertTrue(pigmanCalm, "the pigman stays out of the zombified piglins' fight");
            t.succeed();
        });
    }

    private static void fireDoesNotHurt(GameTestHelper t) {
        floor(t);
        ZombiePigman mob = pigman(t, 0, 0);
        t.setBlock(new BlockPos(0, 1, 0), Blocks.FIRE);
        float health = mob.getHealth();
        after(t, mob, 60, () -> {
            t.assertValueEqual(mob.getHealth(), health, "health after standing in fire");
            t.succeed();
        });
    }

    private static void oldDropsOnly(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 6, 6);
        ServerLevel level = t.getLevel();
        for (int i = 0; i < 300; i++) {
            ZombiePigman mob = pigman(t, 0, 0);
            mob.setItemSlot(EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
            mob.setItemSlot(EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
            mob.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
        }
        t.startSequence().thenIdle(5).thenExecute(() -> {
            Set<Item> seen = Set.copyOf(collectItems(t).elementSet());
            leave(t, player);
            t.assertValueEqual(seen, Set.of(Items.ROTTEN_FLESH, Items.GOLD_NUGGET, Items.GOLD_INGOT), "drops of 300 pigmen");
            t.succeed();
        });
    }

    private static Multiset<Item> collectItems(GameTestHelper t) {
        Multiset<Item> found = HashMultiset.create();
        AABB area = AABB.ofSize(Vec3.atCenterOf(t.absolutePos(BlockPos.ZERO)), 20, 16, 20);
        for (ItemEntity item : t.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            found.add(item.getItem().getItem(), item.getItem().getCount());
            item.discard();
        }
        return found;
    }

    private static void assertNear(GameTestHelper t, int count, int tries, double chance, String what) {
        double expected = tries * chance;
        double limit = 5 * Math.sqrt(expected * (1 - chance)); // five standard deviations
        LOGGER.info("[pigman] {}: {} of {}, expected {} +- {}", what, count, tries, expected, (int) limit);
        t.assertTrue(Math.abs(count - expected) <= limit, what + ": " + count + " of " + tries + ", expected about " + expected);
    }

    private static void speedCalmAndAngry(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 6, 6);
        ZombiePigman adult = pigman(t, -4, 0);
        ZombiePigman baby = pigman(t, -4, 3);
        baby.setBaby(true);
        double calmAdult = adult.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double calmBaby = baby.getAttributeValue(Attributes.MOVEMENT_SPEED);
        hit(t, adult, player);
        after(t, baby, 10, () -> {
            double angryAdult = adult.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double angryBaby = baby.getAttributeValue(Attributes.MOVEMENT_SPEED);
            boolean babyAngry = baby.isAngry();
            leave(t, player);
            t.assertTrue(babyAngry, "the baby was called");
            t.assertValueEqual(Math.round(calmAdult * 1000), 230L, "calm adult speed x1000");
            t.assertValueEqual(Math.round(angryAdult * 1000), 280L, "angry adult speed x1000");
            t.assertValueEqual(Math.round(calmBaby * 1000), 345L, "calm baby speed x1000");
            t.assertValueEqual(Math.round(angryBaby * 1000), 345L, "angry baby speed x1000");
            t.succeed();
        });
    }

    private static void weaponDamagePerDifficulty(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 1, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD)); // without a random enchantment
        after(t, mob, 5, () -> checkWeaponDamage(t, player, mob)); // the sword counts from the mob's next tick on
    }

    private static void checkWeaponDamage(GameTestHelper t, ServerPlayer player, ZombiePigman mob) {
        MinecraftServer server = t.getLevel().getServer();
        Difficulty before = t.getLevel().getDifficulty();
        List<Float> damage = new ArrayList<>();
        for (Difficulty difficulty : List.of(Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD)) {
            server.setDifficulty(difficulty, true);
            player.setHealth(1000.0F);
            player.damageCooldownTime = 0;
            mob.doHurtTarget(t.getLevel(), player);
            damage.add(1000.0F - player.getHealth());
        }
        server.setDifficulty(before, true);
        leave(t, player);
        t.assertValueEqual(damage, List.of(5.0F, 8.0F, 12.0F), "damage on easy, normal, hard");
        t.succeed();
    }

    private static void hitZombieDoesNotAngerPigmen(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        Zombie zombie = calm(t, EntityTypes.ZOMBIE, 0, 0);
        ZombiePigman pigman = pigman(t, -4, 3);
        Husk husk = calm(t, EntityTypes.HUSK, -4, -3);
        husk.targetSelector.removeAllGoals(goal -> true); // so that only the zombie's call can give it a target
        after(t, pigman, 20, () -> hit(t, zombie, player));
        after(t, pigman, 60, () -> {
            boolean called = husk.getTarget() == player;
            boolean calm = pigman.getTarget() == null && !pigman.isAngry();
            leave(t, player);
            t.assertTrue(called, "control: a hit zombie does call other kinds of zombies");
            t.assertTrue(calm, "the pigman ignores the zombie's call");
            t.succeed();
        });
    }

    private static void creativePlayerIsIgnored(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        player.setGameMode(GameType.CREATIVE);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman friend = pigman(t, -4, 3);
        after(t, friend, 20, () -> hit(t, hit, player));
        after(t, friend, 50, () -> {
            boolean calm = !hit.isAngry() && !friend.isAngry() && hit.getTarget() == null && friend.getTarget() == null;
            boolean hurt = hit.getHealth() < hit.getMaxHealth();
            leave(t, player);
            t.assertTrue(hurt, "the pigman was hit");
            t.assertTrue(calm, "nobody gets angry at a creative player");
            t.succeed();
        });
    }

    private static void hitWithoutLineOfSight(GameTestHelper t) {
        floor(t);
        for (int z = -7; z <= 7; z++) {
            for (int y = 1; y <= 5; y++) {
                t.setBlock(new BlockPos(3, y, z), Blocks.NETHERRACK);
            }
        }
        ServerPlayer player = player(t, 6, 0);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman friend = pigman(t, -4, 3);
        after(t, friend, 20, () -> hit(t, hit, player));
        after(t, friend, 30, () -> {
            boolean fightsBack = hit.getTarget() == player;
            boolean noAnger = !hit.isAngry() && !friend.isAngry() && friend.getTarget() == null;
            leave(t, player);
            t.assertTrue(fightsBack, "the hit pigman goes for the hidden player");
            t.assertTrue(noAnger, "but there is no group anger without line of sight");
            t.succeed();
        });
    }

    private static void oneHitKillCallsNobody(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman victim = pigman(t, 0, 0);
        ZombiePigman friend = pigman(t, -4, 3);
        after(t, friend, 20, () -> victim.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1000.0F));
        after(t, friend, 60, () -> {
            boolean dead = !victim.isAlive();
            boolean calm = !friend.isAngry() && friend.getTarget() == null;
            leave(t, player);
            t.assertTrue(dead && calm, "a pigman that dies from one hit calls nobody");
            t.succeed();
        });
    }

    private static void otherPlayersAreAttackedToo(GameTestHelper t) {
        floor(t);
        ServerPlayer attacker = player(t, 4, 0);
        ServerPlayer bystander = player(t, 4, 5);
        ZombiePigman pigman = pigman(t, 0, 0);
        ZombifiedPiglin piglin = calm(t, EntityTypes.ZOMBIFIED_PIGLIN, -2, 0);
        after(t, pigman, 10, () -> {
            hit(t, pigman, attacker);
            hit(t, piglin, attacker);
        });
        after(t, pigman, 20, () -> leave(t, attacker));
        after(t, pigman, 140, () -> {
            boolean old = pigman.getTarget() == bystander;
            boolean modern = piglin.getTarget() == null;
            leave(t, bystander);
            t.assertTrue(old, "an angry pigman attacks a player who did nothing");
            t.assertTrue(modern, "a zombified piglin still does not");
            t.succeed();
        });
    }

    private static void deathIsNotForgiven(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman pigman = pigman(t, 0, 0);
        ZombifiedPiglin piglin = calm(t, EntityTypes.ZOMBIFIED_PIGLIN, -2, 0);
        after(t, pigman, 10, () -> {
            hit(t, pigman, player);
            hit(t, piglin, player);
        });
        after(t, pigman, 20, () -> player.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), Float.MAX_VALUE));
        after(t, pigman, 25, () -> {
            boolean dead = player.isDeadOrDying();
            boolean pigmanAngry = pigman.isAngry();
            boolean piglinAngry = piglin.isAngry();
            leave(t, player);
            t.assertTrue(dead, "the player died");
            t.assertTrue(pigmanAngry, "the pigman is still angry");
            t.assertFalse(piglinAngry, "control: the zombified piglin forgives");
            t.succeed();
        });
    }

    private static void mobAttacker(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 5, 5);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman friend = pigman(t, -4, 3);
        Skeleton skeleton = calm(t, EntityTypes.SKELETON, 4, -4);
        skeleton.setNoAi(true);
        skeleton.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        skeleton.setHealth(1000);
        after(t, friend, 10, () -> hit(t, hit, skeleton));
        after(t, friend, 20, () -> {
            boolean both = hit.getTarget() == skeleton && friend.getTarget() == skeleton;
            boolean onlyFriendAngry = !hit.isAngry() && friend.isAngry();
            if (!both || !onlyFriendAngry) {
                leave(t, player);
            }
            t.assertTrue(both, "both pigmen fight the skeleton");
            t.assertTrue(onlyFriendAngry, "only the called pigman counts as angry");
            skeleton.discard();
        });
        after(t, friend, 150, () -> {
            boolean friendTurns = friend.getTarget() == player;
            boolean hitCalm = !hit.isAngry() || hit.getTarget() == player;
            leave(t, player);
            t.assertTrue(friendTurns, "after that the called pigman attacks a player nearby");
            t.assertTrue(hitCalm, "the hit pigman is calm, or was called by the other one");
            t.succeed();
        });
    }

    private static void angerTime(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        int min = Integer.MAX_VALUE;
        int max = 0;
        for (int i = 0; i < 20000; i++) {
            hit(t, mob, player);
            mob.setHealth(20.0F);
            min = Math.min(min, mob.angerTicks);
            max = Math.max(max, mob.angerTicks);
        }
        leave(t, player);
        LOGGER.info("[pigman] anger time of 20000 hits: {} to {} ticks", min, max);
        t.assertValueEqual(min, 400, "shortest anger");
        t.assertValueEqual(max, 799, "longest anger");
        t.succeed();
    }

    private static void angerRenewsInSight(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        after(t, mob, 5, () -> {
            hit(t, mob, player);
            mob.angerTicks = 40;
        });
        after(t, mob, 60, () -> {
            int left = mob.angerTicks;
            leave(t, player);
            t.assertTrue(left > 300, "anger starts again while the player is in sight, ticks left: " + left);
            t.succeed();
        });
    }

    private static void angerEndsOutOfSight(GameTestHelper t) {
        floor(t);
        for (int z = -7; z <= 7; z++) {
            for (int y = 1; y <= 5; y++) {
                t.setBlock(new BlockPos(3, y, z), Blocks.NETHERRACK);
            }
        }
        ServerPlayer player = player(t, 6, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        after(t, mob, 5, () -> {
            hit(t, mob, player);
            mob.angerTicks = 40;
        });
        after(t, mob, 60, () -> {
            boolean calm = !mob.isAngry() && mob.getTarget() == null;
            leave(t, player);
            t.assertTrue(calm, "anger ends while the player is out of sight");
            t.succeed();
        });
    }

    /** Saves an angry pigman that no longer remembers the hit itself, and puts the loaded one into its place. */
    private static void angerIsSaved(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        hit(t, mob, player);
        mob.setLastHurtByMob(null); // the game itself saves this for 5 seconds, so it would hide a missing HurtBy
        mob.setUsesOwnLimit();
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, t.getLevel().registryAccess());
        mob.saveWithoutId(saved);
        int angerTicks = mob.angerTicks;
        mob.discard();
        ZombiePigman loaded = ClassicPigman.ZOMBIE_PIGMAN.get().create(t.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, t.getLevel().registryAccess(), saved.buildResult()));
        boolean same = loaded.angerTicks == angerTicks && loaded.usesOwnLimit() && loaded.getLastHurtByMob() == null;
        CompoundTag tag = saved.buildResult();
        t.assertTrue(tag.contains("Anger") && tag.contains("HurtBy"), "saved under the old names");
        t.assertTrue(same, "anger and the own limit survive saving and loading");
        t.assertTrue(t.getLevel().addFreshEntity(loaded), "the loaded pigman joins the world");
        after(t, loaded, 10, () -> {
            boolean remembers = loaded.getLastHurtByMob() == player && loaded.getTarget() == player;
            boolean credit = loaded.getLastHurtByPlayer() == player && loaded.getLastHurtByPlayerMemoryTime() > 0;
            leave(t, player);
            t.assertTrue(remembers, "the loaded pigman hunts the same player");
            t.assertTrue(credit, "its death counts for that player");
            t.succeed();
        });
    }

    private static void foreignTarget(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ServerPlayer creative = player(t, 4, 4);
        creative.setGameMode(GameType.CREATIVE);
        ZombiePigman told = pigman(t, 0, 0);
        told.setTarget(player);
        ZombiePigman called = ClassicPigman.ZOMBIE_PIGMAN.get().create(t.getLevel(), EntitySpawnReason.REINFORCEMENT);
        called.setTarget(player);
        ZombiePigman wrong = pigman(t, -4, -4);
        wrong.setTarget(creative);
        boolean ok = told.getTarget() == player && told.isAngry() && called.getTarget() == player && called.isAngry();
        boolean ignored = wrong.getTarget() == null && !wrong.isAngry();
        leave(t, player);
        leave(t, creative);
        t.assertTrue(ok, "a pigman takes a target from another mod or as reinforcement, and is angry then");
        t.assertTrue(ignored, "but not a creative player");
        t.succeed();
    }

    private static void onlyAngryPigmenStopSleep(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ZombiePigman mob = pigman(t, 0, 0);
        boolean calm = mob.isPreventingPlayerRest(t.getLevel(), player);
        hit(t, mob, player);
        boolean angry = mob.isPreventingPlayerRest(t.getLevel(), player);
        leave(t, player);
        t.assertFalse(calm, "a calm pigman lets players sleep");
        t.assertTrue(angry, "an angry one does not");
        t.succeed();
    }

    private static void lavaDoesNotHurt(GameTestHelper t) {
        floor(t);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                t.setBlock(new BlockPos(x, 1, z), x == 0 && z == 0 ? Blocks.LAVA : Blocks.NETHERRACK);
                t.setBlock(new BlockPos(x, 2, z), x == 0 && z == 0 ? Blocks.LAVA : Blocks.NETHERRACK);
            }
        }
        ZombiePigman mob = pigman(t, 0, 0);
        after(t, mob, 60, () -> {
            t.assertTrue(mob.isInLava(), "the pigman stands in lava");
            t.assertValueEqual(mob.getHealth(), mob.getMaxHealth(), "health after standing in lava");
            t.succeed();
        });
    }

    private static void hostileDeathCountsForThePlayer(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 5, 5);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman called = pigman(t, -4, 3);
        after(t, called, 5, () -> hit(t, hit, player));
        after(t, called, 130, () -> {
            boolean credit = called.getLastHurtByPlayer() == player && called.getLastHurtByPlayerMemoryTime() > 0;
            leave(t, player);
            t.assertTrue(credit, "a called pigman that was never hit itself counts as a kill by the player");
            t.succeed();
        });
    }

    private static void waterDoesNotConvert(GameTestHelper t) {
        floor(t);
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = 1; y <= 4; y++) {
                    t.setBlock(new BlockPos(x, y, z), Blocks.WATER);
                }
            }
        }
        ZombiePigman mob = pigman(t, 0, 0);
        Zombie zombie = calm(t, EntityTypes.ZOMBIE, 5, 5);
        after(t, mob, 1100, () -> {
            t.assertTrue(zombie.isRemoved(), "control: the zombie became a drowned");
            t.assertTrue(mob.isAlive() && !mob.isRemoved() && !mob.isUnderWaterConverting(), "the pigman stays a pigman under water");
            t.succeed();
        });
    }

    private static void experience(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 6, 6);
        ZombiePigman adult = pigman(t, 0, 0);
        ZombiePigman baby = pigman(t, 3, 0);
        baby.setBaby(true);
        for (ZombiePigman mob : List.of(adult, baby)) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                mob.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        int adultXp = adult.getExperienceReward(t.getLevel(), player);
        int babyXp = baby.getExperienceReward(t.getLevel(), player);
        leave(t, player);
        t.assertValueEqual(adultXp, 5, "adult experience without equipment");
        t.assertValueEqual(babyXp, 12, "baby experience without equipment");
        t.succeed();
    }

    private static void spawnEgg(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ItemStack egg = ClassicPigman.SPAWN_EGG.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        t.useBlock(new BlockPos(0, 0, 0), player);
        AABB area = AABB.ofSize(Vec3.atCenterOf(t.absolutePos(BlockPos.ZERO)), 10, 8, 10);
        int count = t.getLevel().getEntitiesOfClass(ZombiePigman.class, area).size();
        leave(t, player);
        t.assertValueEqual(count, 1, "pigmen from one spawn egg");
        t.succeed();
    }

    private static MobSpawnSettings spawns(EnvironmentAttributeMap attributes) {
        return attributes.applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
    }

    /** The mod adds nothing to the game's spawn lists: every list of every biome and structure is the original. */
    private static void gameSpawnLists(GameTestHelper t) {
        RegistryAccess registries = t.getLevel().registryAccess();
        for (var entry : registries.lookupOrThrow(Registries.BIOME).entrySet()) {
            Biome biome = entry.getValue();
            MobSpawnSettings original = spawns(biome.modifiableBiomeInfo().getOriginalBiomeInfo().attributes());
            MobSpawnSettings modified = spawns(biome.getAttributes());
            String name = entry.getKey().identifier().toString();
            for (MobCategory category : MobCategory.values()) {
                t.assertValueEqual(modified.getMobsToSpawn(category), original.getMobsToSpawn(category), name + " list " + category.getName());
            }
            t.assertValueEqual(modified.allSpawnCosts(), original.allSpawnCosts(), name + " spawn costs");
        }
        for (var entry : registries.lookupOrThrow(Registries.STRUCTURE).entrySet()) {
            var info = entry.getValue().modifiableStructureInfo();
            t.assertValueEqual(entry.getValue().spawnOverrides(), info.getOriginalStructureInfo().structureSettings().spawnOverrides(),
                    entry.getKey().identifier() + " spawn lists");
        }
        t.assertFalse(PiglinAi.isZombified(pigman(t, 0, 0)), "piglins do not run from pigmen");
        t.succeed();
    }

    /** The data files of the mod, as the game has read them. */
    private static void pigmanSpawnData(GameTestHelper t) {
        PigmanSpawnData data = PigmanSpawnData.of(t.getLevel());
        PigmanSpawns expected = new PigmanSpawns(10, 4, 0.5F);
        t.assertValueEqual(data.biomes(),
                Map.of(Biomes.NETHER_WASTES, expected,
                        // from the test data pack
                        Biomes.THE_VOID, new PigmanSpawns(1000, 4, 1.0F), Biomes.END_BARRENS, new PigmanSpawns(1000, 4, 0.25F),
                        Biomes.END_MIDLANDS, new PigmanSpawns(2, 4, 1.0F), Biomes.END_HIGHLANDS, new PigmanSpawns(0, 4, 1.0F),
                        Biomes.SMALL_END_ISLANDS, new PigmanSpawns(10, 4, 0.0F)), "biomes with pigmen");
        t.assertValueEqual(data.structures(),
                Map.of(BuiltinStructures.FORTRESS, expected), "structures with pigmen");
        t.assertTrue(SpawnPlacements.getPlacementType(ClassicPigman.ZOMBIE_PIGMAN.get()) == SpawnPlacementTypes.ON_GROUND, "has a spawn rule");
        t.succeed();
    }

    /** For other mods and for the game a pigman is a normal monster. */
    private static void normalMonster(GameTestHelper t) {
        EntityType<?> type = ClassicPigman.ZOMBIE_PIGMAN.get();
        ZombiePigman mob = pigman(t, 0, 0);
        t.assertValueEqual(type.getCategory(), MobCategory.MONSTER, "category");
        t.assertTrue(mob instanceof Enemy, "an enemy, which golems and others look for");
        t.assertValueEqual(mob.getSoundSource(), SoundSource.HOSTILE, "sound channel");
        t.assertFalse(type.canSpawnFarFromPlayer(), "spawns far from players");
        t.assertFalse(type.isAllowedInPeaceful(), "allowed in peaceful");
        t.assertValueEqual(mob.getClassification(true), MobCategory.MONSTER, "counted as, from an egg");
        mob.setUsesOwnLimit();
        t.assertValueEqual(mob.getClassification(true), MobCategory.MISC, "counted as, from the mod's own spawner");
        t.assertValueEqual(mob.getClassification(false), MobCategory.MONSTER, "classification");
        t.succeed();
    }

    /** What fills which limit. */
    private static void limits(GameTestHelper t) {
        ServerPlayer player = player(t, 5, 5);
        t.startSequence().thenIdle(20).thenExecute(() -> {
            var chunks = t.getLevel().getChunkSource();
            removeAll(t, Mob.class); // mobs of older tests can have turned up since
            NaturalSpawner.ChunkGetter getter = (pos, use) -> use.accept(chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos)));
            List<ZombiePigman> mobs = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                // not t.spawn(), which makes every mob persistent
                ZombiePigman mob = ClassicPigman.ZOMBIE_PIGMAN.get().spawn(t.getLevel(), t.absolutePos(new BlockPos(0, 1, 0)), EntitySpawnReason.NATURAL);
                if (mob.getVehicle() instanceof Entity chicken) {
                    // one in 200 is a chicken jockey, and riders fill no limit
                    mob.stopRiding();
                    chicken.discard();
                }
                mobs.add(mob);
            }
            mobs.subList(0, 3).forEach(ZombiePigman::setUsesOwnLimit);
            mobs.getFirst().setPersistenceRequired();
            int monsters = NaturalSpawner.createState(289, t.getLevel(), getter, new LocalMobCapCalculator(chunks.chunkMap))
                    .getMobCategoryCounts().getInt(MobCategory.MONSTER);
            int own = PigmanSpawner.countPigmen(t.getLevel(), chunks.chunkMap).getInt(player);
            mobs.forEach(Entity::discard);
            leave(t, player);
            t.assertValueEqual(monsters, 2, "pigmen that count as monsters, those not from the own spawner");
            t.assertValueEqual(own, 2, "pigmen that count for the own limit, without the persistent one");
            t.succeed();
        });
    }

    private static final List<Integer> NATURAL_GROUPS = new ArrayList<>();
    private static @Nullable Consumer<Object> otherMod;
    private static @Nullable Predicate<LivingChangeTargetEvent> targetRefused;

    /** The first mob of a natural group has no group data yet, the others get that of the first. */
    @SubscribeEvent
    static void countGroups(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getEntity() instanceof ZombiePigman && event.getSpawnReason() == EntitySpawnReason.NATURAL) {
            if (event.getSpawnData() == null) {
                NATURAL_GROUPS.add(1);
            } else {
                NATURAL_GROUPS.set(NATURAL_GROUPS.size() - 1, NATURAL_GROUPS.getLast() + 1);
            }
        }
        if (otherMod != null) {
            otherMod.accept(event);
        }
    }

    @SubscribeEvent
    static void otherMod(LevelEvent.PotentialSpawns event) {
        if (otherMod != null) {
            otherMod.accept(event);
        }
    }

    @SubscribeEvent
    static void otherMod(MobSpawnEvent.SpawnPlacementCheck event) {
        if (otherMod != null) {
            otherMod.accept(event);
        }
    }

    @SubscribeEvent
    static void otherMod(MobSpawnEvent.PositionCheck event) {
        if (otherMod != null) {
            otherMod.accept(event);
        }
    }

    /** Runs the natural spawning on a platform 40 blocks from a player, also with "other mods" that stop it by an event. */
    private static void naturalGroups(GameTestHelper t) {
        spawnPlatform(t);
        BlockPos middle = t.absolutePos(new BlockPos(40, 1, 0));
        ServerPlayer player = player(t, 0, 0);
        t.startSequence().thenWaitUntil(() -> {
            // works as soon as the chunks are loaded
            setBiome(t, 16, 64, "nether_wastes");
            t.assertTrue(loaded(PigmanSpawns.at(t.getLevel(), middle) != null), "the platform is in the Nether Wastes");
        }).thenExecute(() -> {
            NATURAL_GROUPS.clear();
            int alone = spawnGroups(t, middle);
            List<Integer> groups = List.copyOf(NATURAL_GROUPS);
            int removedFromList = spawnGroupsWith(t, middle, event -> {
                if (event instanceof LevelEvent.PotentialSpawns list) {
                    list.getSpawnerDataList().stream().filter(entry -> entry.value().type() == ClassicPigman.ZOMBIE_PIGMAN.get()).toList()
                            .forEach(entry -> list.removeSpawnerData(entry.value()));
                }
            });
            int ruleRefused = spawnGroupsWith(t, middle, event -> {
                if (event instanceof MobSpawnEvent.SpawnPlacementCheck check) {
                    check.setResult(Result.DENY);
                }
            });
            int positionRefused = spawnGroupsWith(t, middle, event -> {
                if (event instanceof MobSpawnEvent.PositionCheck check) {
                    check.setResult(Result.DENY);
                }
            });
            int spawnCancelled = spawnGroupsWith(t, middle, event -> {
                if (event instanceof MobSpawnEvent.FinalizeSpawn spawn) {
                    spawn.setSpawnCancelled(true);
                }
            });
            t.getLevel().getServer().setDifficulty(Difficulty.PEACEFUL, true);
            int peaceful = spawnGroups(t, middle);
            t.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
            setBiome(t, 16, 64, NO_PIGMEN_HERE);
            leave(t, player);
            LOGGER.info("[pigman] natural spawns {}, sizes of groups {}; list {}, rule {}, position {}, cancelled {}, peaceful {}",
                    alone, HashMultiset.create(groups).entrySet(), removedFromList, ruleRefused, positionRefused, spawnCancelled, peaceful);
            t.assertTrue(groups.contains(4), "there are groups of four");
            t.assertTrue(groups.stream().allMatch(size -> size <= 4), "and none is bigger");
            t.assertValueEqual(List.of(removedFromList, ruleRefused, positionRefused, spawnCancelled), List.of(0, 0, 0, 0), "spawns that another mod stopped");
            t.assertValueEqual(peaceful, 0, "spawns on peaceful");
        }).thenSucceed();
    }

    private static int spawnGroupsWith(GameTestHelper t, BlockPos start, Consumer<Object> mod) {
        otherMod = mod;
        try {
            return spawnGroups(t, start);
        } finally {
            otherMod = null;
        }
    }

    private static int spawnGroups(GameTestHelper t, BlockPos start) {
        int count = 0;
        for (int i = 0; i < 400; i++) {
            List<ZombiePigman> group = PigmanSpawner.spawnGroup(t.getLevel(), start, 4);
            t.assertTrue(group.size() <= 4 && group.stream().allMatch(ZombiePigman::usesOwnLimit), "up to four with the own limit");
            count += group.size();
            group.forEach(Entity::discard);
        }
        return count;
    }

    /** Each test leaves its platform with this biome, or the next one, a few blocks away, would get pigmen from there. */
    private static final String NO_PIGMEN_HERE = "basalt_deltas";

    /**
     * Biomes are saved in cells of 4 blocks, and the game blurs their borders at random. So the platforms are painted 8 blocks wider than they
     * are, or in some places their edge would stay in the old biome.
     */
    private static void setBiome(GameTestHelper t, int fromX, int toX, String biome) {
        BlockPos from = t.absolutePos(new BlockPos(fromX, 0, -16));
        BlockPos to = t.absolutePos(new BlockPos(toX, 4, 16));
        MinecraftServer server = t.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(t.getLevel()).withSuppressedOutput(),
                "fillbiome %d %d %d %d %d %d minecraft:%s".formatted(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ(), biome));
    }

    private static boolean isBiome(GameTestHelper t, int x, String biome) {
        return t.getLevel().getBiome(t.absolutePos(new BlockPos(x, 1, 0))).is(Identifier.withDefaultNamespace(biome));
    }

    /** A platform with room for natural spawns, 24 to 56 blocks from the player. */
    private static void spawnPlatform(GameTestHelper t) {
        for (int x = 24; x <= 56; x++) {
            for (int z = -16; z <= 16; z++) {
                t.setBlock(new BlockPos(x, 0, z), Blocks.NETHERRACK);
            }
        }
    }

    private static List<ZombiePigman> pigmenOnPlatform(GameTestHelper t) {
        return t.getLevel().getEntitiesOfClass(ZombiePigman.class, AABB.ofSize(Vec3.atCenterOf(t.absolutePos(new BlockPos(40, 0, 0))), 80, 24, 80));
    }

    /** What came out of so many rounds of the natural spawner; left is what the spawner itself counts for the player. */
    private record Spawns(int born, int left, int groups) {}

    private static Spawns runSpawner(GameTestHelper t, ServerPlayer player, boolean spawnEnemies, int rounds, boolean clear) {
        // pigmen of older tests can have turned up since, and they would count
        removeAll(t, ZombiePigman.class);
        PigmanSpawner spawner = new PigmanSpawner();
        int[] groups = new int[1];
        int born = 0;
        otherMod = event -> groups[0] += event instanceof LevelEvent.PotentialSpawns ? 1 : 0;
        try {
            for (int i = 0; i < rounds; i++) {
                for (int tick = 0; tick < PigmanSpawner.INTERVAL; tick++) {
                    spawner.tick(t.getLevel(), spawnEnemies);
                }
                if (clear) {
                    List<ZombiePigman> found = pigmenOnPlatform(t);
                    born += found.size();
                    found.forEach(Entity::discard);
                }
            }
        } finally {
            otherMod = null;
        }
        int left = PigmanSpawner.countPigmen(t.getLevel(), t.getLevel().getChunkSource().chunkMap).getInt(player);
        born += pigmenOnPlatform(t).size();
        removeAll(t, ZombiePigman.class);
        return new Spawns(born, left, groups[0]);
    }

    /**
     * The whole spawner as the game calls it. The spawn data of the End biomes come from the test data pack:
     * the_void has limit 1000 and chance 1, end_barrens limit 1000 and chance 0.25, end_midlands limit 2 and chance 1.
     */
    private static void spawnerTick(GameTestHelper t) {
        spawnPlatform(t);
        ServerPlayer player = player(t, 0, 0);
        MinecraftServer server = t.getLevel().getServer();
        t.startSequence().thenWaitUntil(() -> {
            setBiome(t, 16, 64, "nether_wastes");
            t.assertTrue(loaded(isBiome(t, 25, "nether_wastes") && isBiome(t, 55, "nether_wastes")), "the platform is in the Nether Wastes");
        }).thenIdle(5).thenExecute(() -> {
            Spawns normal = runSpawner(t, player, true, 1000, false);
            Spawns noMonsters = runSpawner(t, player, false, 1000, false);
            server.setDifficulty(Difficulty.PEACEFUL, true);
            Spawns peaceful = runSpawner(t, player, true, 1000, false);
            server.setDifficulty(Difficulty.NORMAL, true);
            setBiome(t, 16, 64, "end_midlands");
            Spawns limitTwo = runSpawner(t, player, true, 1000, false);
            setBiome(t, 16, 64, "the_void");
            Spawns fullChance = runSpawner(t, player, true, 3000, true);
            setBiome(t, 16, 64, "end_barrens");
            Spawns quarterChance = runSpawner(t, player, true, 3000, true);
            setBiome(t, 16, 64, NO_PIGMEN_HERE);
            leave(t, player);
            LOGGER.info("[pigman] spawner: normal {}, spawnEnemies off {}, peaceful {}, limit 2 {}, chance 1 {}, chance 0.25 {}",
                    normal, noMonsters, peaceful, limitTwo, fullChance, quarterChance);
            // a group of four may start when one is missing
            t.assertTrue(normal.left >= 10 && normal.left <= 13, "stops at the limit of 10: " + normal);
            t.assertValueEqual(noMonsters, new Spawns(0, 0, 0), "with spawnEnemies off");
            t.assertValueEqual(peaceful, new Spawns(0, 0, 0), "on peaceful, not even an attempt");
            t.assertTrue(limitTwo.left >= 2 && limitTwo.left <= 5, "stops at the limit of 2, although another biome allows more: " + limitTwo);
            t.assertTrue(quarterChance.groups > 0 && quarterChance.groups < fullChance.groups / 2, "a chance of 0.25 gives a quarter of the groups: "
                    + quarterChance.groups + " and " + fullChance.groups);
        }).thenSucceed();
    }

    /** Groups that start in the Nether Wastes do not walk into a biome with limit 0 or chance 0. */
    private static void noSpawnsNextDoor(GameTestHelper t) {
        spawnPlatform(t);
        ServerPlayer player = player(t, 0, 0);
        t.startSequence().thenWaitUntil(() -> {
            setBiome(t, 16, 40, "nether_wastes");
            setBiome(t, 41, 64, "end_highlands");
            t.assertTrue(loaded(isBiome(t, 30, "nether_wastes") && isBiome(t, 50, "end_highlands")), "two biomes on the platform");
        }).thenExecute(() -> {
            List<String> problems = new ArrayList<>();
            for (String closed : List.of("end_highlands", "small_end_islands")) { // limit 0, chance 0
                setBiome(t, 41, 64, closed);
                int border = 30;
                while (!isBiome(t, border, closed)) {
                    border++;
                }
                BlockPos start = t.absolutePos(new BlockPos(border - 1, 1, 0));
                int allowed = 0;
                int wrong = 0;
                for (int i = 0; i < 400; i++) {
                    for (ZombiePigman mob : PigmanSpawner.spawnGroup(t.getLevel(), start, 4)) {
                        if (t.getLevel().getBiome(mob.blockPosition()).is(Biomes.NETHER_WASTES)) {
                            allowed++;
                        } else {
                            wrong++;
                        }
                        mob.discard();
                    }
                }
                LOGGER.info("[pigman] next to {}: {} pigmen on the open side, {} on the closed side", closed, allowed, wrong);
                if (allowed == 0 || wrong > 0 || PigmanSpawns.at(t.getLevel(), t.absolutePos(new BlockPos(50, 1, 0))) != null) {
                    problems.add(closed + ": " + allowed + " allowed, " + wrong + " wrong");
                }
            }
            setBiome(t, 16, 64, NO_PIGMEN_HERE);
            leave(t, player);
            t.assertValueEqual(problems, List.of(), "spawns next to a closed biome");
        }).thenSucceed();
    }

    /** The game never makes natural groups of more than four, so a data pack may not ask for more. */
    private static void spawnDataFormat(GameTestHelper t) {
        for (int size = 0; size <= 6; size++) {
            var json = JsonParser.parseString("{\"limit\": 10, \"group_size\": " + size + ", \"chance\": 0.5}");
            boolean ok = PigmanSpawns.CODEC.parse(JsonOps.INSTANCE, json).result().isPresent();
            t.assertValueEqual(ok, size >= 1 && size <= 4, "group_size " + size + " is accepted");
        }
        t.succeed();
    }

    @SubscribeEvent
    static boolean otherMod(LivingChangeTargetEvent event) {
        return targetRefused != null && targetRefused.test(event);
    }

    /** Another mod refuses or changes targets. */
    private static void refusedTarget(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        ServerPlayer decoy = player(t, 4, 4);
        ZombiePigman told = pigman(t, 0, 0);
        ZombiePigman hit = pigman(t, -1, 3);
        ZombiePigman peaceful = pigman(t, -4, 3);
        ZombiePigman redirected = pigman(t, -4, -4);
        targetRefused = change -> {
            if (change.getEntity() == redirected && change.getNewTarget() == player) {
                change.setNewTarget(decoy);
            }
            return change.getNewTarget() != null && (change.getEntity() == told || change.getEntity() == peaceful);
        };
        after(t, peaceful, 10, () -> {
            told.setTarget(player);
            boolean toldCalm = told.getTarget() == null && !told.isAngry();
            hit(t, hit, player);
            after(t, peaceful, 30, () -> {
                targetRefused = null;
                boolean hitAngry = hit.isAngry() && hit.getTarget() == player;
                boolean peacefulCalm = peaceful.getTarget() == null && !peaceful.isAngry() && !told.isAngry();
                boolean redirectedAngry = redirected.isAngry() && redirected.getTarget() == decoy;
                leave(t, player);
                leave(t, decoy);
                t.assertTrue(toldCalm, "a refused target makes nobody angry");
                t.assertTrue(hitAngry, "control: the hit pigman is angry");
                t.assertTrue(peacefulCalm, "a pigman whose target is refused stays out of the group's fight");
                t.assertTrue(redirectedAngry, "a changed target is the one that counts");
                t.succeed();
            });
        });
    }

    /** Counts how often something else gives it a target, and so how often it has to look for a calling zombie. */
    private static final class CountingPigman extends ZombiePigman {
        private int foreignTargets;

        CountingPigman(Level level) {
            super(ClassicPigman.ZOMBIE_PIGMAN.get(), level);
        }

        @Override
        public void setTarget(@Nullable LivingEntity target) {
            this.foreignTargets += target != null ? 1 : 0;
            super.setTarget(target);
        }
    }

    private static CountingPigman countingPigman(GameTestHelper t, int x, int z) {
        CountingPigman mob = new CountingPigman(t.getLevel());
        mob.snapTo(Vec3.atBottomCenterOf(t.absolutePos(new BlockPos(x, 1, z))), 0, 0);
        mob.setPersistenceRequired();
        t.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** A zombie that is busy with a skeleton answers the player's hit, and calls, only when the skeleton is gone. */
    private static void lateCallOfZombie(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 5, 0);
        Zombie zombie = calm(t, EntityTypes.ZOMBIE, 0, 0);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        zombie.setHealth(1000);
        Skeleton skeleton = calm(t, EntityTypes.SKELETON, 3, -4);
        skeleton.setNoAi(true);
        skeleton.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        skeleton.setHealth(1000);
        CountingPigman pigman = countingPigman(t, -4, 3);
        Husk husk = calm(t, EntityTypes.HUSK, -4, -3);
        husk.targetSelector.removeAllGoals(goal -> true);
        List<Boolean> busy = new ArrayList<>();
        after(t, zombie, 10, () -> hit(t, zombie, skeleton));
        after(t, zombie, 30, () -> {
            busy.add(zombie.getTarget() == skeleton);
            husk.setTarget(null);
            hit(t, zombie, player);
        });
        after(t, zombie, 45, () -> {
            busy.add(zombie.getTarget() == skeleton);
            skeleton.discard();
        });
        after(t, zombie, 60, () -> {
            boolean zombieTurns = zombie.getTarget() == player;
            boolean huskCalled = husk.getTarget() == player;
            boolean calm = pigman.getTarget() == null && !pigman.isAngry();
            leave(t, player);
            t.assertValueEqual(busy, List.of(true, true), "control: the zombie stays with the skeleton at first");
            t.assertTrue(zombieTurns && huskCalled, "control: then it goes for the player and calls others");
            t.assertTrue(calm, "the pigman ignores the late call");
            t.assertValueEqual(pigman.foreignTargets, 2, "calls that reached the pigman");
            t.succeed();
        });
    }

    /** In an ordinary fight next to a calm pigman the search for the calling zombie does not run again and again. */
    private static void searchIsRare(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        Zombie zombie = calm(t, EntityTypes.ZOMBIE, 0, 0);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        zombie.setHealth(1000);
        CountingPigman pigman = countingPigman(t, -4, 3);
        for (int i = 1; i <= 40; i++) {
            after(t, zombie, i * 15, () -> hit(t, zombie, player));
        }
        after(t, zombie, 620, () -> {
            boolean calm = !pigman.isAngry();
            leave(t, player);
            LOGGER.info("[pigman] 40 hits on a zombie in 600 ticks: {} searches by the pigman next to it", pigman.foreignTargets);
            t.assertTrue(calm, "the pigman stays out");
            t.assertTrue(pigman.foreignTargets >= 1 && pigman.foreignTargets <= 3, "searches: " + pigman.foreignTargets);
            t.succeed();
        });
    }

    /** On hard a hit pigman with the attribute calls in another pigman. */
    private static void reinforcement(GameTestHelper t) {
        for (int x = -44; x <= 44; x++) {
            for (int z = -44; z <= 44; z++) {
                t.setBlock(new BlockPos(x, 0, z), Blocks.NETHERRACK);
            }
        }
        for (int x = -48; x <= 48; x += 16) {
            for (int z = -48; z <= 48; z += 16) {
                ChunkPos chunk = ChunkPos.containing(t.absolutePos(new BlockPos(x, 0, z)));
                t.getLevel().setChunkForced(chunk.x(), chunk.z(), true);
            }
        }
        ServerPlayer player = player(t, 3, 0);
        MinecraftServer server = t.getLevel().getServer();
        AABB area = AABB.ofSize(Vec3.atCenterOf(t.absolutePos(BlockPos.ZERO)), 100, 100, 100);
        t.startSequence().thenWaitUntil(() -> {
            for (int x : new int[] {-40, 0, 40}) {
                for (int z : new int[] {-40, 0, 40}) {
                    t.assertTrue(loaded(t.getLevel().isPositionEntityTicking(t.absolutePos(new BlockPos(x, 1, z)))), "all chunks tick");
                }
            }
        }).thenExecute(() -> {
            Difficulty before = t.getLevel().getDifficulty();
            // only now, because a mob in a chunk that is still changing its state can be stored and loaded as a new object
            ZombiePigman hit = pigman(t, 0, 0);
            hit.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(1.0);
            // mobs of older tests can turn up when their chunks load again
            List<Zombie> strangers = t.getLevel().getEntitiesOfClass(Zombie.class, area);
            server.setDifficulty(Difficulty.HARD, true);
            t.getLevel().getGameRules().set(GameRules.SPAWN_MOBS, true, server);
            hit(t, hit, player);
            t.getLevel().getGameRules().set(GameRules.SPAWN_MOBS, false, server);
            server.setDifficulty(before, true);
            List<ZombiePigman> helpers = t.getLevel().getEntitiesOfClass(ZombiePigman.class, area, mob -> !strangers.contains(mob));
            boolean one = helpers.size() == 1;
            boolean angry = one && helpers.getFirst().isAngry() && helpers.getFirst().getTarget() == player;
            boolean monster = one && helpers.getFirst().getClassification(true) == MobCategory.MONSTER;
            boolean armed = one && helpers.getFirst().getMainHandItem().is(Items.GOLDEN_SWORD);
            boolean noZombie = t.getLevel().getEntitiesOfClass(Zombie.class, area, mob -> !(mob instanceof ZombiePigman) && !strangers.contains(mob)).isEmpty();
            boolean wasHit = hit.getHealth() < hit.getMaxHealth();
            helpers.forEach(Entity::discard);
            leave(t, player);
            t.assertTrue(wasHit, "control: the pigman was hit");
            t.assertTrue(one && noZombie, "one helper, and it is a pigman, but there were " + helpers.size());
            t.assertTrue(angry, "it is angry at the player");
            t.assertTrue(monster && armed, "it has its sword and counts as a normal monster");
        }).thenSucceed();
    }

    private static void callRange(GameTestHelper t) {
        for (int x = -6; x <= 75; x++) {
            for (int z = -3; z <= 3; z++) {
                t.setBlock(new BlockPos(x, 0, z), Blocks.NETHERRACK);
            }
        }
        ServerPlayer player = player(t, -3, 0);
        ZombiePigman hit = pigman(t, 0, 0);
        ZombiePigman near = pigman(t, 33, 0);
        ZombiePigman far = pigman(t, 45, 0);
        ZombiePigman tooFar = pigman(t, 73, 0);
        ZombiePigman high = pigman(t, 5, 0);
        high.setNoGravity(true);
        high.setPos(high.getX(), high.getY() + 13, high.getZ());
        for (ZombiePigman mob : List.of(hit, near, far, tooFar, high)) {
            mob.getAttribute(Attributes.FOLLOW_RANGE).removeModifiers();
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.setYRot(90);
        }
        far.setNoAi(true);
        t.startSequence().thenWaitUntil(() -> t.assertTrue(near.tickCount > 5 && hit.tickCount > 5, "the pigmen are not ticking yet"))
                .thenExecute(() -> hit(t, hit, player)).thenIdle(40).thenExecute(() -> {
            boolean nearAngry = near.isAngry();
            boolean farAngry = far.isAngry();
            boolean tooFarCalm = !tooFar.isAngry();
            boolean highCalm = !high.isAngry();
            LOGGER.info("[pigman] call: 33 blocks {}, 45 blocks {} (passed on), 73 blocks {}, 13 blocks up {}",
                    nearAngry, farAngry, !tooFarCalm, !highCalm);
            leave(t, player);
            t.assertTrue(nearAngry, "a pigman 33 blocks away is called");
            t.assertTrue(farAngry, "the called pigman passes the call on to one 45 blocks from the first");
            t.assertTrue(tooFarCalm, "one 73 blocks away, 40 from the nearest angry one that can move the call on, stays calm");
            t.assertTrue(highCalm, "one 13 blocks higher stays calm");
        }).thenSucceed();
    }

    private static void dropChances(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 6, 6);
        ItemStack looting = new ItemStack(Items.DIAMOND_SWORD);
        looting.enchant(t.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        int kills = 6000;
        for (ItemStack weapon : List.of(ItemStack.EMPTY, looting)) {
            boolean enchanted = !weapon.isEmpty();
            String name = enchanted ? " with looting III" : " without looting";
            player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
            Multiset<Item> items = killMany(t, player, kills);
            assertNear(t, items.count(Items.GOLD_INGOT), kills, enchanted ? 0.055 : 0.025, "gold ingots" + name);
            assertNear(t, items.count(Items.GOLDEN_SWORD), kills, enchanted ? 0.115 : 0.085, "golden swords" + name);
            double average = enchanted ? 2.0 : 0.5;
            LOGGER.info("[pigman] {} rotten flesh and {} nuggets{}", items.count(Items.ROTTEN_FLESH), items.count(Items.GOLD_NUGGET), name);
            t.assertTrue(Math.abs(items.count(Items.ROTTEN_FLESH) / (double) kills - average) < 0.08, "average rotten flesh" + name);
            t.assertTrue(Math.abs(items.count(Items.GOLD_NUGGET) / (double) kills - average) < 0.08, "average gold nuggets" + name);
        }
        Multiset<Item> withoutPlayer = killMany(t, null, 2000);
        leave(t, player);
        t.assertValueEqual(withoutPlayer.count(Items.GOLD_INGOT), 0, "gold ingots without a player");
        t.assertValueEqual(withoutPlayer.count(Items.GOLDEN_SWORD), 0, "golden swords without a player");
        t.assertTrue(withoutPlayer.count(Items.ROTTEN_FLESH) > 500, "rotten flesh drops without a player");
        t.succeed();
    }

    private static Multiset<Item> killMany(GameTestHelper t, @Nullable ServerPlayer player, int kills) {
        Multiset<Item> items = HashMultiset.create();
        DamageSources damage = t.getLevel().damageSources();
        for (int i = 0; i < kills; i++) {
            ZombiePigman mob = pigman(t, 0, 0);
            if (!mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); // pumpkin at Halloween
            }
            mob.hurtServer(t.getLevel(), player != null ? damage.playerAttack(player) : damage.genericKill(), 100000.0F);
            mob.discard();
            if (i % 200 == 199) {
                items.addAll(collectItems(t));
            }
        }
        items.addAll(collectItems(t));
        return items;
    }

    private static void babiesAndJockeys(GameTestHelper t) {
        floor(t);
        int babies = 0;
        int tries = 20000;
        for (int i = 0; i < tries; i++) {
            ZombiePigman mob = t.spawn(ClassicPigman.ZOMBIE_PIGMAN.get(), new BlockPos(0, 1, 0), EntitySpawnReason.NATURAL);
            babies += mob.isBaby() ? 1 : 0;
            if (mob.getVehicle() instanceof Chicken chicken) {
                chicken.discard();
            }
            mob.discard();
        }
        assertNear(t, babies, tries, 0.05, "babies");
        // jockeys are too rare among all pigmen for a sharp count, so only babies here
        int jockeys = 0;
        for (int i = 0; i < tries; i++) {
            ZombiePigman baby = ClassicPigman.ZOMBIE_PIGMAN.get().create(t.getLevel(), EntitySpawnReason.NATURAL);
            baby.snapTo(Vec3.atBottomCenterOf(t.absolutePos(new BlockPos(0, 1, 0))), 0, 0);
            ForgeEventFactory.onFinalizeSpawn(baby, t.getLevel(), t.getLevel().getCurrentDifficultyAt(baby.blockPosition()), EntitySpawnReason.NATURAL,
                    new Zombie.ZombieGroupData(true, true));
            if (baby.getVehicle() instanceof Chicken chicken) {
                jockeys++;
                chicken.discard();
            }
            baby.discard();
        }
        assertNear(t, jockeys, tries, 0.95 * 0.05, "chicken jockeys among babies");
        t.succeed();
    }

    private static void portalSpawns(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        for (int x = 0; x <= 3; x++) {
            for (int y = 0; y <= 4; y++) {
                boolean frame = x == 0 || x == 3 || y == 0 || y == 4;
                t.getLevel().setBlock(t.absolutePos(new BlockPos(x, y, 0)),
                        (frame ? Blocks.OBSIDIAN : Blocks.NETHER_PORTAL).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        ServerPlayer player = player(t, 1, 5);
        t.startSequence().thenIdle(20).thenExecute(() -> countPortalSpawns(t, player)); // the game notices the player's position a tick later
    }

    private static void countPortalSpawns(GameTestHelper t, ServerPlayer player) {
        ServerLevel level = t.getLevel();
        MinecraftServer server = level.getServer();
        Difficulty before = level.getDifficulty();
        List<String> problems = new ArrayList<>();
        int rounds = 4000;
        int oldTickSpeed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 3000, server); // a thousand times the normal speed
        AABB area = new AABB(t.absolutePos(new BlockPos(1, 2, 0))).inflate(4);
        for (Difficulty difficulty : Difficulty.values()) {
            server.setDifficulty(difficulty, true);
            for (boolean monsters : new boolean[] {false, true}) {
                PortalPigmanSpawner spawner = new PortalPigmanSpawner();
                int pigmen = 0;
                for (int i = 0; i < rounds * PortalPigmanSpawner.INTERVAL; i++) {
                    spawner.tick(level, monsters);
                    if (i % 20000 == 19999) {
                        List<ZombiePigman> found = level.getEntitiesOfClass(ZombiePigman.class, area);
                        t.assertTrue(found.stream().allMatch(ZombiePigman::usesOwnLimit), "portal pigmen take no room from monsters");
                        pigmen += found.size();
                        found.forEach(Entity::discard);
                        level.getEntitiesOfClass(Chicken.class, area).forEach(Entity::discard);
                    }
                }
                // six portal blocks, each gets 3000 of 4096 random ticks per tick, and 1 to 3 of 2000 of these spawn a mob
                double mean = monsters ? 6.0 * rounds * PortalPigmanSpawner.INTERVAL * 3000 / 4096 * difficulty.getId() / 2000 : 0;
                LOGGER.info("[pigman] portal, {}, monsters {}: {} pigmen, about {} expected", difficulty, monsters, pigmen, mean);
                if (Math.abs(pigmen - mean) > 5 * Math.sqrt(mean)) {
                    problems.add(difficulty + " pigmen " + pigmen + " instead of about " + mean);
                }
            }
        }
        // a biome that the test data pack has in the tag, and then the same portal without a player near it
        BlockPos portal = t.absolutePos(new BlockPos(1, 2, 0));
        setBiome(t, -8, 8, "the_end");
        boolean tagged = level.getBiome(portal).is(PortalPigmanSpawner.NO_PORTAL_PIGMEN);
        int inTaggedBiome = portalPigmen(level, area, rounds);
        setBiome(t, -8, 8, "plains");
        int again = portalPigmen(level, area, rounds);
        LevelChunk chunk = level.getChunkAt(portal);
        int nearPlayer = portalPigmenIn(level, area, rounds, chunk);
        // more than 128 blocks away, while a chunk loader of a mod that also asks for natural spawning keeps the portal in the list
        player.setPos(player.getX() + 118, player.getY(), player.getZ() + 118);
        level.getChunkSource().move(player);
        t.startSequence().thenIdle(20).thenWaitUntil(() -> {
            t.assertFalse(level.anyPlayerCloseEnoughForSpawning(portal), "the player is too far away");
        }).thenExecute(() -> {
            server.setDifficulty(Difficulty.HARD, true);
            int withoutPlayer = portalPigmenIn(level, area, rounds, chunk);
            level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, oldTickSpeed, server);
            server.setDifficulty(before, true);
            leave(t, player);
            LOGGER.info("[pigman] portal: {} in a biome with the tag, {} in one without, {} with a player near the chunk, {} without a player",
                    inTaggedBiome, again, nearPlayer, withoutPlayer);
            t.assertValueEqual(problems, List.of(), "portal spawns");
            t.assertTrue(tagged && inTaggedBiome == 0 && again > 0, "the biome tag stops them");
            t.assertTrue(nearPlayer > 0, "control: the chunk gives pigmen while a player is near");
            t.assertValueEqual(withoutPlayer, 0, "pigmen from a portal without a player near it");
        }).thenSucceed();
    }

    /** Gives the spawner a list with only this chunk, which the game itself leaves out when no player is near. */
    private static int portalPigmenIn(ServerLevel level, AABB area, int rounds, LevelChunk chunk) {
        for (int i = 0; i < rounds / 10; i++) {
            PortalPigmanSpawner.spawnIn(level, List.of(chunk), PortalPigmanSpawner.chance(level));
        }
        return countAndRemove(level, area);
    }

    private static int portalPigmen(ServerLevel level, AABB area, int rounds) {
        PortalPigmanSpawner spawner = new PortalPigmanSpawner();
        for (int i = 0; i < rounds * PortalPigmanSpawner.INTERVAL / 10; i++) {
            spawner.tick(level, true);
        }
        return countAndRemove(level, area);
    }

    private static int countAndRemove(ServerLevel level, AABB area) {
        List<ZombiePigman> found = level.getEntitiesOfClass(ZombiePigman.class, area);
        found.forEach(Entity::discard);
        level.getEntitiesOfClass(Chicken.class, area).forEach(Entity::discard);
        return found.size();
    }

    /** The monsters that fill the game's limit, counted by the game itself. */
    private static int countMonsters(GameTestHelper t) {
        var chunks = t.getLevel().getChunkSource();
        NaturalSpawner.ChunkGetter getter = (pos, use) -> {
            LevelChunk chunk = chunks.getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
            if (chunk != null) {
                use.accept(chunk);
            }
        };
        return NaturalSpawner.createState(289, t.getLevel(), getter, new LocalMobCapCalculator(chunks.chunkMap))
                .getMobCategoryCounts().getInt(MobCategory.MONSTER);
    }

    private static CompoundTag saved(GameTestHelper t, ZombiePigman mob) {
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, t.getLevel().registryAccess());
        mob.saveWithoutId(saved);
        return saved.buildResult();
    }

    /** A pigman in the air, as the spawner makes it or as an egg does. */
    private static ZombiePigman far(GameTestHelper t, BlockPos pos, boolean own) {
        ZombiePigman mob = ClassicPigman.ZOMBIE_PIGMAN.get().create(t.getLevel(), EntitySpawnReason.NATURAL);
        mob.snapTo(Vec3.atBottomCenterOf(pos), 0, 0);
        mob.setBaby(false);
        mob.setNoGravity(true);
        if (own) {
            mob.setUsesOwnLimit();
        }
        t.assertTrue(t.getLevel().addFreshEntity(mob), "a pigman far away joins the world");
        return mob;
    }

    private static ZombiePigman savedAndLoaded(GameTestHelper t, ZombiePigman mob) {
        CompoundTag tag = saved(t, mob);
        mob.discard();
        ZombiePigman loaded = ClassicPigman.ZOMBIE_PIGMAN.get().create(t.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, t.getLevel().registryAccess(), tag));
        t.assertTrue(t.getLevel().addFreshEntity(loaded), "the loaded pigman joins the world");
        return loaded;
    }

    /**
     * The pigmen of the own spawner are left out of the game's count, but not by being persistent. They must go like every
     * other monster: at once more than 128 blocks away, by chance from 32 blocks on, and on peaceful.
     */
    private static void ownPigmenDespawn(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 0, 0);
        ServerLevel level = t.getLevel();
        BlockPos there = t.absolutePos(new BlockPos(150, 40, 0));
        BlockPos near = t.absolutePos(new BlockPos(60, 40, 0));
        waitUntil(t, () -> loaded(chunksTick(t, List.of(there, near))), "the chunks far away tick", () -> {
            ZombiePigman own = far(t, there, true);
            ZombiePigman reloaded = savedAndLoaded(t, far(t, there, true));
            ZombiePigman fromEgg = far(t, there, false);
            ZombiePigman named = far(t, there, true);
            named.setPersistenceRequired(); // what a name tag does
            ZombiePigman holding = far(t, there, true);
            holding.setCanPickUpLoot(true);
            holding.equipItemIfPossible(level, new ItemStack(Items.DIAMOND_HELMET)); // what picking up does
            ZombiePigman leashed = far(t, there, true);
            leashed.setLeashedTo(named, true);
            ZombiePigman riding = far(t, there, true);
            riding.startRiding(named, true, false);
            List<ZombiePigman> persistent = List.of(named, holding, leashed, riding);
            t.assertTrue(riding.isPassenger() && leashed.isLeashed() && holding.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET),
                    "control: riding, leashed, holding");
            t.assertTrue(own.fillsOwnLimit() && reloaded.fillsOwnLimit(), "in the own limit, also after loading");
            t.assertTrue(persistent.stream().noneMatch(ZombiePigman::fillsOwnLimit), "persistent pigmen fill no limit");
            t.assertValueEqual(countMonsters(t), 1, "monsters for the game, only the one from the egg");
            waitUntil(t, () -> named.tickCount > 20, "the far chunk ticks", () -> {
                boolean gone = own.isRemoved() && reloaded.isRemoved() && fromEgg.isRemoved();
                List<Boolean> stay = persistent.stream().map(mob -> !mob.isRemoved()).toList();
                persistent.forEach(Entity::discard);

                int rounds = 800;
                boolean early = survives(t, near, true, rounds, 600);
                boolean close = survives(t, t.absolutePos(new BlockPos(20, 1, 0)), true, rounds, 10000);
                int tries = 3000;
                int ownLeft = 0;
                int eggLeft = 0;
                for (int i = 0; i < tries; i++) {
                    ownLeft += survives(t, near, true, rounds, 601) ? 1 : 0;
                    eggLeft += survives(t, near, false, rounds, 601) ? 1 : 0;
                }

                ZombiePigman peaceful = far(t, near, true);
                ZombiePigman peacefulNamed = far(t, near, true);
                peacefulNamed.setPersistenceRequired();
                level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
                peaceful.checkDespawn();
                peacefulNamed.checkDespawn();
                level.getServer().setDifficulty(Difficulty.NORMAL, true);
                leave(t, player);
                t.assertTrue(gone, "own pigmen, also loaded ones, disappear more than 128 blocks away, like one from an egg");
                t.assertValueEqual(stay, List.of(true, true, true, true), "named, holding a picked up item, leashed, riding: they stay");
                t.assertTrue(early && close, "none goes in the first 30 seconds, or 20 blocks from a player");
                double chance = Math.pow(1 - 1 / 800.0, rounds);
                assertNear(t, ownLeft, tries, chance, "own pigmen left after 800 ticks 60 blocks away");
                assertNear(t, eggLeft, tries, chance, "pigmen from eggs left after 800 ticks 60 blocks away");
                t.assertTrue(peaceful.isRemoved() && peacefulNamed.isRemoved(), "gone on peaceful");
                t.succeed();
            });
        });
    }

    /** Whether a pigman is still there after so many checks, when no player was near for idle ticks. */
    private static boolean survives(GameTestHelper t, BlockPos pos, boolean own, int rounds, int idle) {
        ZombiePigman mob = far(t, pos, own);
        for (int i = 0; i < rounds && !mob.isRemoved(); i++) {
            mob.setNoActionTime(idle);
            mob.checkDespawn();
        }
        boolean survives = !mob.isRemoved();
        mob.discard();
        return survives;
    }

    /** Each level has the two spawners once, after those of the game, and the game runs them under its own rules. */
    private static void spawnersInstalled(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        MinecraftServer server = level.getServer();
        for (ServerLevel each : server.getAllLevels()) {
            String name = each.dimension().identifier().toString();
            List<CustomSpawner> spawners = each.customSpawners;
            ClassicPigman.addSpawners(each); // as if another mod announced the level again
            t.assertTrue(each.customSpawners == spawners, "nothing is added twice in " + name);
            List<String> expected = new ArrayList<>(each.dimension() == Level.OVERWORLD
                    ? List.of("PhantomSpawner", "PatrolSpawner", "CatSpawner", "VillageSiege", "WanderingTraderSpawner") : List.of());
            expected.addAll(List.of("PigmanSpawner", "PortalPigmanSpawner"));
            t.assertValueEqual(spawners.stream().map(spawner -> spawner.getClass().getSimpleName()).toList(), expected, "custom spawners of " + name);
        }
        long separate = StreamSupport.stream(server.getAllLevels().spliterator(), false).flatMap(each -> each.customSpawners.stream()).distinct().count();
        t.assertValueEqual(separate, 11L, "spawners of three levels, none shared");

        List<CustomSpawner> spawners = level.customSpawners;
        List<Boolean> calls = new ArrayList<>();
        GameRules rules = level.getGameRules();
        boolean mobs = rules.get(GameRules.SPAWN_MOBS);
        boolean monsters = rules.get(GameRules.SPAWN_MONSTERS);
        Difficulty before = level.getDifficulty();
        level.customSpawners = List.of((l, spawnEnemies) -> calls.add(spawnEnemies));
        try {
            rules.set(GameRules.SPAWN_MOBS, true, server);
            rules.set(GameRules.SPAWN_MONSTERS, true, server);
            server.setDifficulty(Difficulty.NORMAL, true); // the game notes only here whether monsters may spawn, not after spawn_mobs
            t.assertTrue(level.isSpawningMonsters(), "control: monsters may spawn");
            level.getChunkSource().tick(() -> true, true);
            rules.set(GameRules.SPAWN_MONSTERS, false, server);
            level.getChunkSource().tick(() -> true, true);
            rules.set(GameRules.SPAWN_MONSTERS, true, server);
            server.tickRateManager().setFrozen(true);
            server.tickRateManager().tick(); // only now the game stops
            t.assertFalse(server.tickRateManager().runsNormally(), "control: time is frozen");
            level.getChunkSource().tick(() -> true, true);
            server.tickRateManager().setFrozen(false);
            server.tickRateManager().tick();
            rules.set(GameRules.SPAWN_MOBS, false, server);
            level.getChunkSource().tick(() -> true, true);
        } finally {
            server.tickRateManager().setFrozen(false);
            server.tickRateManager().tick();
            rules.set(GameRules.SPAWN_MOBS, mobs, server);
            rules.set(GameRules.SPAWN_MONSTERS, monsters, server);
            server.setDifficulty(before, true);
            level.customSpawners = spawners;
            removeAll(t, Mob.class);
        }
        t.assertValueEqual(calls, List.of(true, false), "calls: normal, spawn_monsters off, and none with frozen time or spawn_mobs off");
        t.succeed();
    }

    private static Map<ResourceKey<Biome>, PigmanSpawns> merged(GameTestHelper t, String... files) {
        List<PigmanSpawnData.Source> sources = new ArrayList<>();
        for (String file : files) {
            sources.add(new PigmanSpawnData.Source("test", JsonParser.parseString(file.replace('\'', '"'))));
        }
        return PigmanSpawnData.merge(t.getLevel().registryAccess(), Registries.BIOME, sources);
    }

    /** The files are read as NeoForge reads its data maps. */
    private static void spawnDataFiles(GameTestHelper t) {
        PigmanSpawns one = new PigmanSpawns(1, 1, 1.0F);
        PigmanSpawns two = new PigmanSpawns(2, 2, 0.5F);
        String a = "{'limit': 1, 'group_size': 1, 'chance': 1.0}";
        String b = "{'limit': 2, 'group_size': 2, 'chance': 0.5}";
        String wastes = "{'values': {'minecraft:nether_wastes': " + a + "}}";
        String nether = "{'values': {'#minecraft:is_nether': " + b + "}}";
        t.assertValueEqual(merged(t), Map.of(), "no files");
        t.assertValueEqual(merged(t, wastes), Map.of(Biomes.NETHER_WASTES, one), "one entry");
        t.assertValueEqual(merged(t, wastes, "{'values': {'minecraft:nether_wastes': " + b + ", 'plains': " + a + "}}"),
                Map.of(Biomes.NETHER_WASTES, two, Biomes.PLAINS, one), "a higher pack wins and adds");
        t.assertValueEqual(merged(t, wastes, "{'values': {'minecraft:nether_wastes': {'replace': true, 'value': " + b + "}}}"),
                Map.of(Biomes.NETHER_WASTES, two), "the long form");
        t.assertValueEqual(merged(t, wastes, "{'replace': true, 'values': {}}"), Map.of(), "replace with nothing");
        t.assertValueEqual(merged(t, wastes, "{'replace': true, 'values': {'minecraft:plains': " + b + "}}"), Map.of(Biomes.PLAINS, two), "replace with something else");
        t.assertValueEqual(merged(t, nether).keySet(), Set.of(Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST,
                Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS), "a biome tag");
        t.assertValueEqual(merged(t, wastes, nether).get(Biomes.NETHER_WASTES), two, "the tag of a higher pack wins too");
        t.assertValueEqual(merged(t, "{'values': {'#minecraft:is_nether': " + b + ", 'minecraft:nether_wastes': " + a + "}}").get(Biomes.NETHER_WASTES),
                one, "in one file the later entry wins");
        t.assertValueEqual(merged(t, "{'values': {'minecraft:nether_wastes': " + a + ", '#minecraft:is_nether': " + b + "}}").get(Biomes.NETHER_WASTES),
                two, "also if the later one is the tag");
        t.assertValueEqual(merged(t, nether, "{'values': {}, 'remove': ['minecraft:nether_wastes', 'minecraft:no_such_biome']}").keySet(),
                Set.of(Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST, Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS), "remove one");
        t.assertValueEqual(merged(t, nether, "{'values': {'minecraft:plains': " + a + "}, 'remove': ['#minecraft:is_nether']}"),
                Map.of(Biomes.PLAINS, one), "remove a tag");
        t.assertValueEqual(merged(t, "{'values': {'minecraft:no_such_biome': " + b + ", '#minecraft:no_such_tag': " + b + ", 'minecraft:nether_wastes': " + a + "}}"),
                Map.of(Biomes.NETHER_WASTES, one), "unknown names are skipped");
        for (String broken : List.of("{'values': {'minecraft:plains': {'limit': -1, 'group_size': 1, 'chance': 1.0}}}", "{}", "[]", "{'values': []}")) {
            t.assertValueEqual(merged(t, wastes, broken), Map.of(Biomes.NETHER_WASTES, one), "a file with a mistake is left out: " + broken);
        }
        t.assertValueEqual(merged(t, "{'values': {'minecraft:plains': {'neoforge:conditions': [], 'value': " + a + "}, 'minecraft:nether_wastes': " + a + "}}"),
                Map.of(Biomes.NETHER_WASTES, one), "an entry with conditions of NeoForge is left out");
        t.succeed();
    }

    /** Forge's Mob.setTarget would keep a creative player, and the calm pigman would attack once the player is in survival. */
    private static void creativePlayerIsNotKeptAsTarget(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t, 4, 0);
        player.setGameMode(GameType.CREATIVE);
        ZombiePigman told = pigman(t, 0, 0);
        told.setTarget(player);
        boolean ignored = told.getTarget() == null && !told.isAngry();
        player.setGameMode(GameType.SURVIVAL);
        boolean forgotten = told.getTarget() == null && !told.isAngry();
        told.setTarget(player);
        boolean control = told.getTarget() == player && told.isAngry();
        leave(t, player);
        t.assertTrue(ignored, "a creative player is no target");
        t.assertTrue(forgotten, "and does not become one by changing to survival");
        t.assertTrue(control, "control: a survival player is accepted");
        t.succeed();
    }

    /** The tab of the creative inventory, built as the game does it. */
    private static void eggInTheCreativeTab(GameTestHelper t) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.SPAWN_EGGS);
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(t.getLevel().enabledFeatures(), false, t.getLevel().registryAccess()));
        for (var stacks : List.of(tab.getDisplayItems(), tab.getSearchTabDisplayItems())) {
            List<Item> items = stacks.stream().map(ItemStack::getItem).toList();
            int piglin = items.indexOf(Items.ZOMBIFIED_PIGLIN_SPAWN_EGG);
            t.assertTrue(piglin >= 0, "control: the egg of the zombified piglin is there");
            t.assertValueEqual(items.indexOf(ClassicPigman.SPAWN_EGG.get()), piglin + 1, "place of the egg, right after that of the zombified piglin");
            t.assertValueEqual(items.stream().filter(ClassicPigman.SPAWN_EGG.get()::equals).count(), 1L, "eggs in the tab");
        }
        t.succeed();
    }
}
