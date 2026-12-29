package com.vsc.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Mixin 插件 —— 让 Cobblemon 相关的 Mixin 变成「可选」。
 *
 * 没有装 Cobblemon 的环境不应该因为本模组崩溃，
 * 所以只有检测到 Cobblemon 时才加载 PokemonEntityMixin。
 */
public class VscMixinPlugin implements IMixinConfigPlugin {

    private static final String COBBLEMON_ID = "cobblemon";

    @Override
    public void onLoad(String mixinPackage) {
        // no-op
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith("PokemonEntityMixin")) {
            return FabricLoader.getInstance().isModLoaded(COBBLEMON_ID);
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        // no-op
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass,
                         String mixinClassName, IMixinInfo mixinInfo) {
        // no-op
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass,
                          String mixinClassName, IMixinInfo mixinInfo) {
        // no-op
    }
}
