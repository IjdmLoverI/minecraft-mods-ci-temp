package io.github.ijdmloveri.furnaceminecartfix.test;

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
import net.minecraftforge.registries.RegisterEvent;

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

    static void register(RegisterEvent event) {
        event.register(Registries.ENTITY_TYPE, helper -> {
            helper.register(id("foreign_cart"), cart = type("foreign_cart", Minecart::new));
            helper.register(id("tagged_cart"), tagged = type("tagged_cart", Minecart::new));
            helper.register(id("foreign_furnace"), furnace = type("foreign_furnace", (EntityType<MinecartFurnace> t, net.minecraft.world.level.Level l) -> new MinecartFurnace(t, l) { }));
        });
        event.register(Registries.BLOCK, helper -> helper.register(id("foreign_rail"),
                rail = new RailBlock(BlockBehaviour.Properties.of().noCollision().strength(0.7F).setId(ResourceKey.create(Registries.BLOCK, id("foreign_rail"))))));
    }

    static Block railBlock() {
        return rail;
    }
}
