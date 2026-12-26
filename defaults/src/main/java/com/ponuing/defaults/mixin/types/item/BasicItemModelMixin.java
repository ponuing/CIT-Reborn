package com.ponuing.defaults.mixin.types.item;

import com.llamalad7.mixinextras.sugar.Local;
import com.ponuing.cit.CITContext;
import net.minecraft.client.render.item.model.BasicItemModel;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import static com.ponuing.defaults.cit.types.TypeItem.CONTAINER;

@Mixin(BasicItemModel.class)
public class BasicItemModelMixin {
    @ModifyArg(method = "update", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderState$LayerRenderState;setModel(Lnet/minecraft/client/render/model/BakedModel;Lnet/minecraft/client/render/RenderLayer;)V"))
    private BakedModel CITReborn$selectVariant(BakedModel original,
                                              @Local(argsOnly = true) ItemStack stack,
                                              @Local(argsOnly = true) ModelTransformationMode mode,
                                              @Local(argsOnly = true) ClientWorld world,
                                              @Local(argsOnly = true) LivingEntity entity,
                                              @Local(argsOnly = true) int seed) {
        if (!CONTAINER.active() || CONTAINER.vanillaVariants.isEmpty())
            return original;
        var cit = CONTAINER.getCIT(new CITContext(stack, world, entity, mode), seed);
        return cit == null ? original : cit.type.selectVariant(CONTAINER.vanillaVariants.get(original), original);
    }
}
