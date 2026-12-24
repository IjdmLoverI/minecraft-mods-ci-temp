package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** -Dfmf.probe=false leaves the minecart classes completely untouched, to prove that watching changes nothing. */
public final class Plugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.endsWith("SecondMoveMixin")) {
            return "twice".equals(System.getProperty("fmf.break"));
        }
        return mixin.endsWith("FuelAccessor") || (mixin.endsWith("GameTestServerMixin") ? Boolean.getBoolean("fmf.experimental") : !"false".equals(System.getProperty("fmf.probe")));
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    /** -Pbreak=step, -Pbreak=contact or -Pbreak=along: does what a mod does that replaces the code the fix hooks into. The game itself behaves the same. */
    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        String wanted = switch (System.getProperty("fmf.break", "")) {
            case "step" -> "moveMinecartOnRail move";
            case "contact" -> "pushOtherMinecart isFurnace";
            default -> "";
        };
        if ("along".equals(System.getProperty("fmf.break"))) {
            // As if moveAlongTrack was replaced by the code of the unmodified game, which moves the cart itself.
            node.methods.stream().filter(method -> method.name.equals("moveAlongTrack")).forEach(method -> method.instructions.forEach(instruction -> {
                if (instruction instanceof MethodInsnNode call && call.name.equals("moveMinecartOnRail")) {
                    method.instructions.insertBefore(call, new InsnNode(Opcodes.POP));
                    method.instructions.insertBefore(call, new FieldInsnNode(Opcodes.GETFIELD, call.owner, "minecart", "Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;"));
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, "io/github/ijdmloveri/furnaceminecartfix/test/Probe", "moveOnRail",
                            "(Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;)V", false));
                }
            }));
        }
        node.methods.forEach(method -> method.instructions.forEach(instruction -> {
            if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKEVIRTUAL && wanted.equals(method.name + " " + call.name)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.desc = call.desc.replace("(", "(L" + call.owner + ";");
                call.owner = "io/github/ijdmloveri/furnaceminecartfix/test/Probe";
            }
        }));
    }

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
