package io.github.ijdmloveri.furnaceminecartfix;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

public final class FurnaceMinecartFix implements ModInitializer {
    public static final String ID = "furnaceminecartfix";

    private static final Identifier FOLLOWS = Identifier.fromNamespaceAndPath(ID, "follows");

    /**
     * Saved with the cart, because after a restart in a curve or on a slope the carts do not touch in the way vanilla needs. Fabric API
     * drops damaged data with a line in the log, the cart is then an ordinary one. Not sent to clients.
     */
    static final AttachmentType<Link> LINK = AttachmentRegistry.createPersistent(FOLLOWS,
            UUIDUtil.CODEC.fieldOf("leader").codec().xmap(Link::new, link -> link.leaderId));

    @Override
    public void onInitialize() {
        // In another dimension a cart is a new entity. Fabric API gives it the link object of the old one, but only the leader's UUID is still
        // true there. The phase makes this run after Fabric API.
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.addPhaseOrdering(Event.DEFAULT_PHASE, FOLLOWS);
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register(FOLLOWS, (old, cart, from, to) -> {
            Link link = cart.getAttached(LINK);
            if (link != null) {
                cart.setAttached(LINK, new Link(link.leaderId));
            }
        });
    }
}
