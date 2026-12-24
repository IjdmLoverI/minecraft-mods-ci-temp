package io.github.ijdmloveri.furnaceminecartfix.test.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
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
    /** -Pbreak=step or -Pbreak=contact: does what a mod does that replaces the code the fix hooks into. The game itself behaves the same. */
    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        String wanted = switch (System.getProperty("fmf.break", "")) {
            case "step" -> "moveAlongTrack move";
            case "contact" -> "pushOtherMinecart isFurnace";
            default -> "";
        };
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
