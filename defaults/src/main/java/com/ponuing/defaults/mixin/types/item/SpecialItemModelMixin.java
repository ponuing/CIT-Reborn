package com.ponuing.defaults.mixin.types.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ponuing.cit.CITContext;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.model.SpecialItemModel;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static com.ponuing.defaults.cit.types.TypeItem.CONTAINER;

/** Shields and other special renderers never call BasicItemModel.update. */
@Mixin(SpecialItemModel.class)
public class SpecialItemModelMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderState$LayerRenderState;setSpecialModel(Lnet/minecraft/client/render/item/model/special/SpecialModelRenderer;Ljava/lang/Object;Lnet/minecraft/client/render/model/BakedModel;)V"))
    private void CITReborn$selectVariant(ItemRenderState.LayerRenderState layer, SpecialModelRenderer<?> renderer,
                                         Object data, BakedModel base, Operation<Void> original,
                                         @Local(argsOnly = true) ItemStack stack,
                                         @Local(argsOnly = true) ModelTransformationMode mode,
                                         @Local(argsOnly = true) ClientWorld world,
                                         @Local(argsOnly = true) LivingEntity entity,
                                         @Local(argsOnly = true) int seed) {
        if (CONTAINER.active() && !CONTAINER.vanillaVariants.isEmpty()) {
            var cit = CONTAINER.getCIT(new CITContext(stack, world, entity, mode), seed);
            if (cit != null) {
                var replacement = cit.type.selectVariant(CONTAINER.vanillaVariants.get(base), null);
                if (replacement != null) {
                    layer.setModel(replacement, RenderLayers.getItemLayer(stack));
                    return;
                }
            }
        }
        original.call(layer, renderer, data, base);
    }
}
