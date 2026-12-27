package com.ponuing.defaults.mixin.types.item;

import com.ponuing.defaults.cit.types.TypeItem;
import net.minecraft.client.render.model.BakedModelManager;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Map;

@Mixin(BakedModelManager.class)
public class BakedModelManagerMixin {
    @ModifyArg(method = "collect", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/model/ReferencedModelsCollector;<init>(Ljava/util/Map;Lnet/minecraft/client/render/model/UnbakedModel;)V"))
    private static Map<Identifier, UnbakedModel> CITReborn$addModels(Map<Identifier, UnbakedModel> models) {
        return TypeItem.CONTAINER.withModels(models);
    }
}
