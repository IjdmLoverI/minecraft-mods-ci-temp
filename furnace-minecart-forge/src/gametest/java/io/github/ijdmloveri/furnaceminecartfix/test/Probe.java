package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

/** Called from the test-only mixins. With no switches set it only watches. */
public final class Probe {
    static final Map<AbstractMinecart, Train> TRAINS = new IdentityHashMap<>();

    private Probe() {}

    /** Stand-ins for the code of another mod, see Plugin.preApply. */
    public static void move(AbstractMinecart cart, net.minecraft.world.entity.MoverType type, Vec3 delta) {
        cart.move(type, delta);
    }

    /** For -Pbreak=along: what the unmodified game does at the end of moveAlongTrack. */
    public static void moveOnRail(AbstractMinecart cart) {
        double scale = cart.isVehicle() ? 0.75 : 1;
        double max = cart.getBehavior().getMaxSpeed((net.minecraft.server.level.ServerLevel) cart.level()) * (cart.isFurnace() ? cart.isInWater() ? 0.75 : 0.5 : 1);
        Vec3 v = cart.getDeltaMovement();
        cart.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(Math.clamp(scale * v.x, -max, max), 0, Math.clamp(scale * v.z, -max, max)));
    }

    public static boolean isFurnace(AbstractMinecart cart) {
        return cart.isFurnace();
    }

    public static boolean on(AbstractMinecart cart, String name) {
        Train train = TRAINS.get(cart);
        return train != null && train.setup.switches().contains(name);
    }

    /** Returns the value the game goes on with. */
    public static double facing(AbstractMinecart self, AbstractMinecart other, double dot) {
        Train train = TRAINS.get(self);
        if (train == null || TRAINS.get(other) != train) {
            return dot;
        }
        double used = train.setup.switches().contains("nodot") ? 1.0 : dot;
        train.onPush(self, other, dot, !(used < 0.8F));
        return used;
    }

    /** Switch "calm": a push never leaves a cart with more momentum than one tick of its full speed. */
    public static void calm(AbstractMinecart cart) {
        if (!cart.isFurnace() && on(cart, "calm")) {
            Vec3 v = cart.getDeltaMovement();
            double speed = v.horizontalDistance();
            if (speed > 0.4) {
                cart.setDeltaMovement(v.x * 0.4 / speed, v.y, v.z * 0.4 / speed);
            }
        }
    }

    /**
     * Switch "along": the same sums as the game, but with speeds along the rail instead of world vectors, so that a push
     * goes round the corner with the track.
     */
    public static boolean pushAlongRails(AbstractMinecart self, AbstractMinecart other) {
        Train train = TRAINS.get(self);
        if (train == null || TRAINS.get(other) != train || !train.setup.switches().contains("along")) {
            return false;
        }
        double x = other.getX() - self.getX();
        double z = other.getZ() - self.getZ();
        double d = Math.sqrt(x * x + z * z);
        double yaw = self.getYRot() * Math.PI / 180;
        double dot = Math.abs((x * Math.cos(yaw) + z * Math.sin(yaw)) / d);
        if (facing(self, other, dot) < 0.8F) {
            return true;
        }
        Vec3 a = train.tangent(self);
        Vec3 b = train.tangent(other);
        double va = signedSpeed(self, a);
        double vb = signedSpeed(other, b);
        double apart = 0.05 * Math.min(1, 1 / d) * Math.signum(train.ahead(self, other));
        if (other.isFurnace() && !self.isFurnace()) {
            va = va * 0.2 + vb - apart;
            vb *= 0.95;
        } else if (!other.isFurnace() && self.isFurnace()) {
            vb = vb * 0.2 + va + apart;
            va *= 0.95;
        } else {
            double mean = (va + vb) / 2;
            va = va * 0.2 + mean - apart;
            vb = vb * 0.2 + mean + apart;
        }
        self.setDeltaMovement(a.scale(va).add(0, self.getDeltaMovement().y, 0));
        other.setDeltaMovement(b.scale(vb).add(0, other.getDeltaMovement().y, 0));
        return true;
    }

    private static double signedSpeed(AbstractMinecart cart, Vec3 tangent) {
        Vec3 v = cart.getDeltaMovement();
        return v.dot(tangent) < 0 ? -v.horizontalDistance() : v.horizontalDistance();
    }
}
