package io.github.ijdmloveri.furnaceminecartfix;

import com.google.common.collect.MapMaker;
import com.mojang.serialization.Codec;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

/**
 * Keeps the link of one cart and saves it with the cart, because after a restart in a curve or on a slope the carts do not touch in the
 * way vanilla needs. Forge calls it when the cart is saved and loaded.
 *
 * <p>It is not looked up as a capability: Forge takes the capabilities away from a removed cart, but the cart behind a broken one still
 * has to know whom the broken one followed. The keys are weak and compared by identity, a client's cart has the same id as the server's.
 */
final class SavedLink implements ICapabilitySerializable<Tag> {
    static final Identifier ID = Identifier.fromNamespaceAndPath(FurnaceMinecartFix.ID, "follows");
    private static final Codec<Link> CODEC = UUIDUtil.CODEC.fieldOf("leader").codec().xmap(Link::new, link -> link.leaderId);
    private static final Map<AbstractMinecart, SavedLink> ALL = new MapMaker().weakKeys().makeMap();

    private @Nullable Link link;

    static SavedLink create(AbstractMinecart cart) {
        SavedLink saved = new SavedLink();
        ALL.put(cart, saved);
        return saved;
    }

    static @Nullable Link get(AbstractMinecart cart) {
        SavedLink saved = ALL.get(cart);
        return saved == null ? null : saved.link;
    }

    static void set(AbstractMinecart cart, @Nullable Link link) {
        SavedLink saved = ALL.get(cart);
        if (saved != null) {
            saved.link = link;
        }
    }

    @Override
    public Tag serializeNBT(HolderLookup.Provider registries) {
        // Forge does not allow null here, so a cart without a leader saves an empty tag.
        return this.link == null ? new CompoundTag() : CODEC.encodeStart(NbtOps.INSTANCE, this.link).getOrThrow();
    }

    /** Damaged data is dropped with a line in the log, the cart is then an ordinary one. */
    @Override
    public void deserializeNBT(HolderLookup.Provider registries, Tag tag) {
        this.link = tag instanceof CompoundTag all && all.isEmpty() ? null : CODEC.parse(NbtOps.INSTANCE, tag)
                .resultOrPartial(error -> LoggerFactory.getLogger("Furnace Minecart Fix").warn("Dropped a damaged link of a minecart: {}", error)).orElse(null);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        return LazyOptional.empty();
    }
}
