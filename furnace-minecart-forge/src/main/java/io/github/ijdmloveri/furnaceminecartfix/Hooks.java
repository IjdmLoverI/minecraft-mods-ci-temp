package io.github.ijdmloveri.furnaceminecartfix;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Another mod may have replaced the code we hook into. Then the game must start all the same, but half of the hooks would be worse
 * than none: carts are only linked if every hook is really called from the game's code. furnaceminecartfix$placed is not one of them:
 * without it only trains that were just placed on a north-south line start as in the normal game.
 */
public final class Hooks implements IMixinConfigPlugin {
    private static final Set<String> MISSING = new HashSet<>(Set.of("furnaceminecartfix$contact", "furnaceminecartfix$before", "furnaceminecartfix$step", "furnaceminecartfix$after",
            // Forge's own method with the step hook in it. Code that replaces moveAlongTrack may not call it.
            "moveMinecartOnRail"));
    private static boolean logged;

    public static boolean complete() {
        if (!MISSING.isEmpty() && !logged) {
            logged = true;
            LoggerFactory.getLogger("Furnace Minecart Fix").warn("Another mod changes how minecarts move ({} not in place). Furnace minecarts stay as in the normal game.", MISSING);
        }
        return MISSING.isEmpty();
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        targetClass.methods.forEach(method -> method.instructions.forEach(instruction -> {
            if (instruction instanceof MethodInsnNode call) {
                MISSING.removeIf(call.name::endsWith);
            }
        }));
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
