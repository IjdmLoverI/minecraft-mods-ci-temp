package io.github.ijdmloveri.furnaceminecartfix.test;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Stands for another mod: its own carts, its own furnace cart and its own rail. */
final class Foreign {
    static EntityType<Minecart> cart;
    /** Like cart, but added to the tag of the fix by a data pack. */
    static EntityType<Minecart> tagged;
    static EntityType<MinecartFurnace> furnace;
    static RailBlock rail;

    private Foreign() {}

    private static <T extends AbstractMinecart> EntityType<T> type(String name, EntityType.EntityFactory<T> factory) {
        return EntityType.Builder.of(factory, MobCategory.MISC).sized(0.98F, 0.7F).build(ResourceKey.create(Registries.ENTITY_TYPE, id(name)));
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(MinecartGameTests.ID, name);
    }

    static void register() {
        cart = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("foreign_cart"), type("foreign_cart", Minecart::new));
        tagged = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("tagged_cart"), type("tagged_cart", Minecart::new));
        furnace = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("foreign_furnace"),
                type("foreign_furnace", (EntityType<MinecartFurnace> t, net.minecraft.world.level.Level l) -> new MinecartFurnace(t, l) { }));
        rail = Registry.register(BuiltInRegistries.BLOCK, id("foreign_rail"),
                new RailBlock(BlockBehaviour.Properties.of().noCollision().strength(0.7F).setId(ResourceKey.create(Registries.BLOCK, id("foreign_rail")))) { });
    }

    static Block railBlock() {
        return rail;
    }
}
