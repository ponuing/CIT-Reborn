package com.ponuing.mixin.broken_paths;

import net.minecraft.resource.ReloadableResourceManagerImpl;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourceReload;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ponuing.config.BrokenPaths;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(ReloadableResourceManagerImpl.class)
public class ReloadableResourceManagerImplMixin {
    @Shadow @Final private ResourceType type;

    @WrapMethod(method = "reload")
    private ResourceReload CITReborn$onReload(Executor prepareExecutor, Executor applyExecutor,
                                              CompletableFuture<Unit> initialStage, List<ResourcePack> packs,
                                              Operation<ResourceReload> original) {
        if (type != ResourceType.CLIENT_RESOURCES)
            return original.call(prepareExecutor, applyExecutor, initialStage, packs);
        BrokenPaths.beginReload();
        try {
            ResourceReload reload = original.call(prepareExecutor, applyExecutor, initialStage, packs);
            reload.whenComplete().whenComplete((result, error) -> BrokenPaths.endReload());
            return reload;
        } catch (RuntimeException | Error failure) {
            BrokenPaths.endReload();
            throw failure;
        }
    }
}
