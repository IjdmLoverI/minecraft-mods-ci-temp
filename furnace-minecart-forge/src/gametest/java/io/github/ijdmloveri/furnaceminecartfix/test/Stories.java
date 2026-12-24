package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** What happens to a pulled train when something happens to it. Cart 0 is the furnace cart, the others are behind it in order. */
final class Stories {
    private static final String BENDS = "S16 L S4 R S4 U3 S4 D3 S30";
    private static final double[] hitBack = new double[1];
    static final List<MinecartGameTests.Case> ALL = new ArrayList<>();
    /** Only with -Pbreak=twice: a second move in one tick once crashed the server. Whether the train holds then is up to the other mod. */
    static final List<MinecartGameTests.Case> MOVED_TWICE = List.of(movedTwice());
    static final List<MinecartGameTests.Case> SHOVES = new ArrayList<>();

    private Stories() {}

    private static void story(String name, String track, int ticks, Consumer<Stage> start, Consumer<Stage> everyTick, Consumer<Stage> end) {
        ALL.add(Stage.story(name, track, ticks, start, everyTick, end));
    }

    private static MinecartGameTests.Case movedTwice() {
        boolean[] pulled = new boolean[1];
        return Stage.story("moved_twice", "S130", 200, s -> s.train(20.5, "ecmecmec", 1), s -> pulled[0] |= s.linked(1), s -> {
            s.check(pulled[0], "no cart was ever pulled, so this shows nothing");
            s.check(s.carts().size() == 9, "a cart is gone");
        });
    }

    /** With room for lines beside the first one. */
    private static void story(String name, String track, int north, int south, int ticks, Consumer<Stage> start, Consumer<Stage> everyTick, Consumer<Stage> end) {
        ALL.add(Stage.story(name, track, north, south, ticks, start, everyTick, end));
    }

    private static Consumer<Stage> at(int tick, Consumer<Stage> action) {
        return s -> {
            if (s.tick == tick) {
                action.accept(s);
            }
        };
    }

    private static void free(Stage s, int from, int to) {
        for (int i = from; i <= to; i++) {
            s.check(!s.linked(i), "cart " + i + " still pulled");
        }
    }

    private static BlockState rail(net.minecraft.world.level.block.Block block, boolean on) {
        return block.defaultBlockState().setValue(PoweredRailBlock.SHAPE, RailShape.EAST_WEST).setValue(PoweredRailBlock.POWERED, on);
    }

    static {
        Consumer<Stage> train = s -> s.train(10.5, "ecm", 2);

        // The ends of a train.
        story("end_cart_broken", "S70", 200, train, at(60, s -> s.cart(2).hurtServer(s.level, s.level.damageSources().generic(), 100)), s -> {
            s.whole(0, 1, "at the end");
            // As in vanilla the last cart closes the gap.
            s.check(s.linked(3) && s.s(1) - s.s(3) < 1.3, "the last cart did not close up");
            s.sane(3);
        });
        story("end_furnace_cart_broken", "S70", 200, train, at(60, s -> s.cart(0).hurtServer(s.level, s.level.damageSources().generic(), 100)), s -> {
            free(s, 1, 3);
            s.sane(3);
        });
        story("hole_in_the_track", "S70", 260, train.andThen(s -> s.block(30, Blocks.AIR.defaultBlockState())), s -> { }, s -> s.sane(4));
        double[] hit = new double[1];
        story("end_cart_hit_away", "S70", 140, train, at(60, s -> {
            hit[0] = s.s(3);
            s.shove(3, -4);
        }).andThen(at(70, s -> s.check(s.s(3) < hit[0] - 1, "the cart did not go back"))), s -> {
            s.whole(0, 2, "at the end");
            free(s, 3, 3);
            s.sane(4);
        });
        story("end_rail_broken", "S70", 200, train, at(60, s -> s.block(s.track.cells.indexOf(s.cell(2)), Blocks.AIR.defaultBlockState())), s -> {
            s.whole(0, 1, "at the end");
            s.sane(4);
        });
        story("end_other_branch", "S50", 160, s -> {
            for (int z = 1; z < 12; z++) {
                BlockPos p = s.track.cells.get(20).pos().south(z);
                s.level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                s.level.setBlock(p, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
            }
            s.level.setBlock(s.track.cells.get(20).pos().south(12), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            train.accept(s);
        }, s -> {
            if (s.s(1) >= 21) {
                s.block(20, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.SOUTH_WEST));
            }
        }, s -> {
            s.whole(0, 1, "at the end");
            free(s, 2, 3);
            s.check(Double.isNaN(s.s(2)) && s.cart(2).getZ() > s.track.cells.get(20).pos().getZ() + 1, "cart 2 did not take the branch");
            s.sane(4);
        });
        story("end_large_gap", "S70", 120, train, at(60, s -> s.cart(0).setPos(s.cart(0).position().add(5, 0, 0))).andThen(at(63, s -> free(s, 1, 3))), s -> s.check(s.carts().size() == 4, "a cart is gone"));
        story("end_refuelled_from_the_front", "S70", 110, s -> s.train(45.5, "ecm", 2), at(60, s -> {
            TestPlayer player = new TestPlayer(s.level);
            player.setPos(s.cart(0).position().add(2, 0, 0));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
            s.cart(0).interact(player, InteractionHand.MAIN_HAND, s.cart(0).position());
            hitBack[0] = s.s(0);
        }), s -> {
            free(s, 1, 3);
            s.check(s.s(0) < hitBack[0] - 5, "the furnace cart did not go back");
            s.sane(4);
        });
        for (String[] t : new String[][] {{"straight", "S70"}, {"curve", "S20 L S40"}, {"up", "S20 U10 S30"}, {"down", "S20 D10 S30"}}) {
            story("end_fuel_out_" + t[0], t[1], 300, s -> {
                train.accept(s);
                s.fuel(0, 2, t[0].equals("curve") ? 52 : 70);
            }, s -> {
                if (s.linked(1)) {
                    s.whole(0, 3, "while rolling");
                }
            }, s -> {
                free(s, 1, 3);
                s.sane(4);
            });
        }

        story("last_of_eight_nudged", "S130", 200, s -> s.train(20.5, "ecmecmec", 1), s -> {
            if (s.tick >= 60 && s.tick < 100) {
                s.shove(8, -0.05);
            }
        }, s -> {
            s.whole(0, 8, "at the end");
            s.sane(9);
        });
        story("last_of_eight_hit", "S130", 200, s -> s.train(20.5, "ecmecmec", 1), at(60, s -> s.shove(8, -1)), s -> {
            s.whole(0, 7, "at the end");
            free(s, 8, 8);
            s.sane(9);
        });

        // A train that only waits.
        story("blocked_and_freed", "S70", 330, train, s -> {
            if (s.tick == 40) {
                s.block(25, Blocks.STONE.defaultBlockState());
            }
            if (s.tick == 200) {
                s.check(s.s(0) < 25, "went through the block");
                s.whole(0, 3, "while blocked");
                s.block(25, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
            }
        }, s -> {
            s.whole(0, 3, "at the end");
            s.check(s.s(0) > 40, "did not go on");
            s.sane(4);
        });

        // Rails, water, kinds of carts, riders.
        story("special_rails", "S70", 270, train.andThen(s -> {
            for (int i = 0; i < 3; i++) {
                s.block(20 + i, rail(Blocks.POWERED_RAIL, true));
                s.block(27 + i, rail(Blocks.POWERED_RAIL, false));
                s.block(34 + i, rail(Blocks.DETECTOR_RAIL, false));
                s.block(41 + i, rail(Blocks.ACTIVATOR_RAIL, true));
            }
        }), s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.check(s.s(0) > 55, "too slow");
            s.sane(4);
        });
        story("water", "S70", 330, train.andThen(s -> {
            for (int i = 20; i < 30; i++) {
                s.block(i, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST).setValue(BaseRailBlock.WATERLOGGED, true));
            }
        }), s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.sane(4);
        });
        story("all_kinds_of_carts", BENDS, 250, s -> s.train(12.5, "hcmec", 2), s -> { }, s -> {
            s.whole(0, 5, "at the end");
            s.sane(6);
        });
        story("tnt_cart", "S70", 200, s -> s.train(10.5, "tet", 2), s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.sane(4);
        });
        ServerPlayer[] rider = new ServerPlayer[1];
        story("player_rides", BENDS, 250, s -> {
            s.train(12.5, "eee", 2);
            rider[0] = s.test.makeMockServerPlayerInLevel();
            rider[0].snapTo(s.cart(2).position());
            rider[0].startRiding(s.cart(2), true, false);
        }, s -> { }, s -> {
            s.check(rider[0].getVehicle() == s.cart(2), "the player lost the cart");
            s.whole(0, 3, "at the end");
            s.sane(4);
            s.level.getServer().getPlayerList().remove(rider[0]);
        });
        story("two_furnace_carts", BENDS, 250, s -> {
            s.train(12.5, "ec", 2);
            s.train(9.5, "ce", 2);
        }, s -> { }, s -> {
            s.whole(0, 2, "at the end");
            s.whole(3, 5, "at the end");
            s.check(s.s(3) < s.s(2) && s.s(2) - s.s(3) < 2, "the second furnace cart is not behind the first train");
            s.sane(6);
        });
        story("piston", "S70", 200, train, s -> {
            if (s.s(2) > 30 && s.s(2) % 1 > 0.25 && s.s(2) % 1 < 0.35 && s.linked(2)) {
                BlockPos beside = s.cell(2).pos().south();
                s.level.setBlock(beside, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
                s.level.setBlock(beside.south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }, s -> {
            free(s, 2, 3);
            s.whole(0, 1, "at the end");
            s.sane(4);
        });

        // Two trains.
        story("parallel_trains", "S70", 260, s -> {
            train.accept(s);
            s.line("S70", Direction.EAST, 0, 1);
            s.train(11.2, "eee", 2);
        }, s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.whole(4, 7, "at the end");
            s.sane(8);
        });
        story("parallel_trains_against", "S70", 260, s -> {
            train.accept(s);
            s.line("S70", Direction.WEST, 69, 1);
            s.train(10.5, "eee", 2);
        }, s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.whole(4, 7, "at the end");
            s.sane(8);
        });
        story("crossing_trains", "S50", 32, 32, 200, s -> {
            train.accept(s);
            s.line("S40", Direction.SOUTH, 25, -20);
            s.train(10.5, "eee", 2);
        }, s -> { }, s -> {
            // The rail in the middle belongs to the second line, so the first train turns onto it. Nobody changes trains.
            s.whole(4, 7, "at the end");
            for (int i = 0; i < 4; i++) {
                s.check(Double.isNaN(s.s(i)), "cart " + i + " did not reach the crossing");
                s.check(i == 0 || s.linked(i), "cart " + i + " not pulled");
            }
            s.sane(8);
        });
        story("head_on_trains", "S50", 300, s -> {
            train.accept(s);
            s.put('F', 40.5, 0);
            s.fuel(4, -2, 3600);
            s.put('e', 41.5, 0);
            s.put('c', 42.5, 0);
        }, s -> { }, s -> s.sane(7));

        // Other mods and damaged data.
        story("tagged_cart_is_pulled", BENDS, 250, s -> s.train(12.5, "yey", 2), s -> { }, s -> {
            s.whole(0, 3, "at the end");
            s.sane(4);
        });
        story("foreign_cart_in_the_middle", "S70", 100, s -> s.train(12.5, "exe", 2), s -> {
            free(s, 2, 3);
        }, s -> s.sane(4));
        story("foreign_rail_ends_it", "S70", 200, train.andThen(s -> {
            for (int i = 30; i < 35; i++) {
                s.block(i, Foreign.railBlock().defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
            }
        }), s -> {
            for (int i = 1; i < 4; i++) {
                s.check(!s.linked(i) || !(s.s(i) > 30.45) || s.s(i) > 35, "cart " + i + " pulled on a foreign rail");
            }
        }, s -> s.sane(4));
        story("ring_in_the_save", "S70", 200, s -> {
            s.put('e', 12.5, 0);
            s.put('c', 11.5, 0);
            s.put('e', 10.5, 0);
            for (int i = 0; i < 3; i++) {
                s.forge(i, new IntArrayTag(UUIDUtil.uuidToIntArray(s.ids.get((i + 1) % 3))));
            }
        }, s -> { }, s -> s.sane(3));
        story("ring_made_while_it_runs", "S70", 200, train, at(60, s -> {
            s.forge(1, new IntArrayTag(UUIDUtil.uuidToIntArray(s.ids.get(3))));
        }), s -> {
            // The ring is refused, the carts still touch, so vanilla pulls and they are linked again in the right order.
            s.whole(0, 3, "at the end");
            s.sane(4);
        });
        story("two_carts_with_one_leader", "S70", 200, train, at(60, s -> s.forge(3, new IntArrayTag(UUIDUtil.uuidToIntArray(s.ids.get(1))))), s -> {
            s.whole(0, 2, "at the end");
            s.check(s.s(2) - s.s(3) > 0.7, "two carts in one place");
            s.sane(4);
        });
        story("follows_itself", "S70", 200, train, at(60, s -> s.forge(2, new IntArrayTag(UUIDUtil.uuidToIntArray(s.ids.get(2))))), s -> s.sane(4));
        story("damaged_data", "S70", 200, train, at(60, s -> {
            s.forge(1, StringTag.valueOf("nonsense"));
            s.forge(2, new IntArrayTag(new int[] {1, 2}));
            s.forge(3, null);
        }), s -> s.sane(4));

        // A switch whose curve leads to the branch. A furnace cart passes on the main line, a cart that was just placed is parked on the branch.
        story("just_placed_on_a_branch", "S70", 0, 48, 200, s -> {
            s.train(10.5, "", 2);
            Track main = s.track;
            s.line("S30", Direction.SOUTH, 30, 1);
            main.place(s.level);
            s.level.setBlock(main.cells.get(30).pos(), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.SOUTH_EAST),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
            s.put('c', 0.8, 0);
            s.cart(1).setYRot(0);
            s.cart(1).yRotO = 0;
        }, s -> s.check(!s.linked(1), "the parked cart is pulled"), s -> s.check(Math.abs(s.s(1) - 0.8) < 0.01, "the parked cart moved"));
        // Carts that were just placed in front of a furnace cart on a north-south line, free to roll or against a block.
        for (boolean blocked : new boolean[] {false, true}) {
            story("just_placed_in_front_" + (blocked ? "blocked" : "free"), "S40", 32, 64, 120, s -> {
                s.line(blocked ? "S14" : "S60", Direction.SOUTH, 20, 0);
                for (int i = 0; i < 5; i++) {
                    s.put(i == 2 ? 'F' : 'e', 13.5 - i, 0);
                    s.cart(i).setYRot(0);
                    s.cart(i).yRotO = 0;
                }
                s.fuel(2, 2, 3600);
            }, s -> s.check(!s.linked(0) && !s.linked(1), "a cart in front follows"), s -> { });
        }

        // Carts that are near, but not behind on the same track.
        for (int carts = 0; carts <= 3; carts++) {
            String behind = "ecm".substring(0, carts);
            story("cart_on_a_siding_" + carts, "S70", 0, 16, 250, s -> {
                s.train(10.5, behind, 2);
                siding(s);
                s.put('c', 0.5, 0);
            }, s -> s.check(!s.linked(1 + behind.length()), "the parked cart is pulled"), s -> {
                int parked = 1 + behind.length();
                // Vanilla itself may push it down the siding, see the scene "siding" in Baseline.
                s.check(!Double.isNaN(s.s(parked)), "the parked cart left the siding");
                s.whole(0, behind.length(), "at the end");
                s.sane(parked + 1);
            });
        }
        for (int back : new int[] {1, 3, 6}) {
            // Freshly placed carts face east, so on a line to the south vanilla accepts the cart next to them.
            story("cart_on_the_next_line_" + back, "S40", 0, 80, 250, s -> {
                s.line("S60", Direction.SOUTH, 20, 5);
                s.put('F', 10.5, 0);
                s.fuel(0, 2, 3600);
                s.line("S60", Direction.SOUTH, 1, 0);
                s.put('e', 10.5 - back / 10.0, 0);
                for (int i = 0; i < 2; i++) {
                    s.cart(i).setYRot(0);
                    s.cart(i).yRotO = 0;
                }
            }, s -> s.check(!s.linked(1), "coupled across two lines"), s -> s.sane(2));
        }
        for (String[] t : new String[][] {{"tight_uturn", "S14 L L S30"}, {"zigzag", "S14 L L R R L L R R S30"}}) {
            for (int carts : new int[] {1, 3, 5, 6}) {
                boolean[] linked = new boolean[carts + 1];
                story("pushed_on_a_" + t[0] + "_" + carts, t[1], 160, s -> {
                    s.put('F', 5.5, 0);
                    s.fuel(0, 2, 3600);
                    for (int i = 1; i <= carts; i++) {
                        s.put('e', 5.5 + i, 0);
                    }
                }, s -> {
                    // A pushed cart must not start to follow. In tight turns vanilla itself throws carts behind the furnace cart or turns the
                    // furnace cart round; those are behind it now and may.
                    double way = Math.signum(s.cart(0).getDeltaMovement().dot(Track.along(s.cell(0))));
                    for (int i = 1; i <= carts; i++) {
                        s.check(!s.linked(i) || linked[i] || (s.s(0) - s.s(i)) * way > 0, "cart " + i + " follows from the front");
                        linked[i] = s.linked(i);
                    }
                }, s -> { });
            }
        }
        story("two_carts_behind_one", "S70", 200, s -> {
            s.put('F', 10.5, 0);
            s.fuel(0, 2, 3600);
            s.put('e', 9.5, 0);
            s.put('c', 9.4, 0);
        }, s -> s.check(!s.linked(1) || !s.linked(2) || !s.leader(1).equals(s.leader(2)), "two carts follow the same one"), s -> {
            s.check(s.linked(1) || s.linked(2), "nobody is pulled");
            s.sane(3);
        });

        // A cart that catches up moves as fast as vanilla allows, not faster.
        for (boolean water : new boolean[] {false, true}) {
            double[] was = {Double.NaN, 0};
            story("catches_up" + (water ? "_in_water" : ""), "S130", 200, s -> {
                if (water) {
                    for (int i = 0; i < 128; i++) {
                        s.block(i, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST).setValue(BaseRailBlock.WATERLOGGED, true));
                    }
                }
                s.train(10.5, "eee", 2);
            }, s -> {
                if (s.tick > 61 && s.s(1) < s.s(0)) {
                    was[1] = Math.max(was[1], s.s(1) - was[0]);
                }
                if (s.tick == 60) {
                    s.cart(1).setPos(s.cart(1).position().subtract(0.9, 0, 0));
                }
                if (s.tick == 61) {
                    s.fastest = 0;
                }
                was[0] = s.s(1);
            }, s -> {
                double limit = water ? 0.2 : 0.4;
                s.check(was[1] > limit - 0.1 && was[1] < limit + 0.001, "fastest step " + was[1]);
                s.whole(0, 1, "at the end");
                s.sane(4);
            });
        }
        story("leader_far_above", "S70", 150, s -> {
            for (Track.Cell c : s.track.cells) {
                BlockPos p = c.pos().above(10);
                s.level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                s.level.setBlock(p, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
            }
            train.accept(s);
        }, at(60, s -> s.cart(0).setPos(s.cart(0).position().add(0, 10, 0))).andThen(at(65, s -> free(s, 1, 3))), s -> s.check(s.carts().size() == 4, "a cart is gone"));

        // In another dimension a cart is a new entity and its leader is not there. It waits as an ordinary cart, and when it is back it follows again.
        AbstractMinecart[] away = new AbstractMinecart[1];
        story("another_dimension_and_back", "S70", 0, 0, 120, train.andThen(s -> {
            ServerLevel nether = s.level.getServer().getLevel(Level.NETHER);
            nether.setChunkForced(0, 0, true);
            nether.setBlock(new BlockPos(8, 200, 8), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            nether.setBlock(new BlockPos(8, 201, 8), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST), Block.UPDATE_CLIENTS);
        }), at(60, s -> {
            away[0] = move(s.cart(3), s.level.getServer().getLevel(Level.NETHER), new Vec3(8.5, 201.0625, 8.5));
            s.check(away[0] != s.last.get(3), "not a new entity");
        }).andThen(at(70, s -> {
            s.check(away[0].tickCount > 5, "the cart did not tick in the other dimension");
            s.check(Stage.linked(away[0]), "the cart forgot its leader");
            move(away[0], s.level, s.cart(2).position().subtract(1, 0, 0));
            s.check(s.linked(3), "the cart forgot its leader on the way back");
        })), s -> {
            s.whole(0, 3, "at the end");
            s.sane(4);
        });

        // Only with Forge: a mod takes a cart off the rail it stands on. It rolls on by itself and is not thrown forward.
        Vec3[] off = new Vec3[1];
        story("cart_may_not_use_rails", "S70", 100, train, at(60, s -> {
            s.cart(2).setCanUseRail(false);
            off[0] = s.cart(2).position();
        }).andThen(at(61, s -> {
            free(s, 2, 3);
            s.check(s.cart(2).position().distanceTo(off[0]) < 0.3, "the cart jumped");
        })), s -> {
            s.whole(0, 1, "at the end");
            s.sane(4);
        });

        // Chunks that go away and come back.
        story("all_chunks_reloaded_in_a_curve", "S16 L S4 R S40", 280, s -> s.train(12.5, "ecm", 2), new Reload(24, new boolean[1], new int[1]), s -> {
            s.whole(0, 3, "at the end");
            s.check(s.s(0) > 45, "did not go on");
            s.sane(4);
        });
        story("all_chunks_reloaded_on_a_slope", "S16 U5 S40", 280, s -> s.train(12.5, "ecm", 2), new Reload(32, new boolean[1], new int[1]), s -> {
            s.whole(0, 3, "at the end");
            s.check(s.s(0) > 45, "did not go on");
            s.sane(4);
        });

        for (int cart : new int[] {1, 2, 3}) {
            for (double pull : new double[] {0.3, 1, 2}) {
                for (double v : new double[] {-0.25, -0.5, -1, -1.5, -2, -2.5, -3, -4, 1}) {
                    shove(cart, pull, v, 1);
                }
                for (double v : new double[] {-0.05, -0.1, -0.25, -0.5, 0.05}) {
                    shove(cart, pull, v, 40);
                }
            }
        }
    }

    private static AbstractMinecart move(AbstractMinecart cart, ServerLevel to, Vec3 where) {
        return (AbstractMinecart) cart.teleport(new TeleportTransition(to, where, Vec3.ZERO, cart.getYRot(), 0, TeleportTransition.DO_NOTHING));
    }

    /** A dead end of three rails at a right angle, one block from the line; uses it from now on. */
    private static void siding(Stage s) {
        Track main = s.track;
        s.line("S3", Direction.SOUTH, 30, 1);
        main.place(s.level);
    }

    /** Unloads all chunks of the line at a tick, waits until the carts are really gone from memory, and loads them again. */
    private record Reload(int at, boolean[] gone, int[] waited) implements Consumer<Stage> {
        @Override
        public void accept(Stage s) {
            if (s.tick < at) {
                return;
            }
            if (s.tick == at) {
                s.whole(0, 3, "before the chunks go away");
                s.load(false);
                s.blind = true;
            }
            if (s.tick > at && !gone[0]) {
                Rig.breathe();
                gone[0] = s.carts().isEmpty();
                s.check(gone[0] || ++waited[0] < 1000, "the chunks were not unloaded");
                if (!gone[0] && waited[0] < 1000) {
                    s.tick--;
                    return;
                }
                gone[0] = true;
                s.load(true);
            }
            if (s.tick > at && (!s.ready() || s.carts().size() < 4)) {
                s.tick--;
                Rig.breathe();
            } else if (s.tick > at) {
                s.blind = false;
            }
        }
    }

    /** Pushes one pulled cart along the rail and writes down whether it stays with the train. Compare with a -Pvanilla run. */
    private static void shove(int cart, double pull, double v, int ticks) {
        String name = String.format(Locale.ROOT, "shove_%d_pull%.1f_%.2f_x%d", cart, pull, v, ticks).replace('-', 'm').replace('.', '_');
        SHOVES.add(Stage.story(name, "S130", 260, s -> s.train(20.5, "eee", pull), s -> {
            if (s.tick >= 60 && s.tick < 60 + ticks) {
                s.shove(cart, v);
            }
        }, s -> {
            int together = 1;
            while (together < 4 && !Double.isNaN(s.s(together)) && s.s(together - 1) - s.s(together) < 2) {
                together++;
            }
            MinecartGameTests.LOG.info(String.format(Locale.ROOT, "SHOVE cart=%d pull=%.1f v=%.2f ticks=%d together=%d", cart, pull, v, ticks, together - 1));
        }));
    }
}
