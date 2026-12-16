package dev.radarfcs.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Какие миксины мода применять. {@code client.LevelRendererCameraMixin} (область отрисовки вокруг дальней камеры) - только
 * без Sodium и его форков: они заменяют {@code LevelRenderer.setupRender} целиком, внедрение в заменённый метод роняло
 * игру при запуске. Sodium и так строит отрисовку от позиции камеры.
 */
public final class FcsMixinPlugin implements IMixinConfigPlugin {
    /** Моды, заменяющие отрисовку мира (setupRender). */
    private static final String[] RENDER_REPLACERS = {"sodium", "embeddium", "rubidium"};

    private static boolean renderReplaced() {
        try {
            var mods = net.neoforged.fml.loading.LoadingModList.get();
            if (mods != null) {
                for (String id : RENDER_REPLACERS) if (mods.getModFileById(id) != null) return true;
                return false;
            }
        } catch (Throwable ignored) {
            // список модов недоступен - по классам ниже
        }
        ClassLoader cl = FcsMixinPlugin.class.getClassLoader();
        return cl.getResource("net/caffeinemc/mods/sodium/client/SodiumClientMod.class") != null
                || cl.getResource("org/embeddedt/embeddium/impl/Embeddium.class") != null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".client.LevelRendererCameraMixin")) return !renderReplaced();
        return true;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
