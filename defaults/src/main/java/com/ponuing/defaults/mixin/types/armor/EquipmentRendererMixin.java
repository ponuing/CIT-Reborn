package com.ponuing.defaults.mixin.types.armor;

import com.llamalad7.mixinextras.sugar.Local;
import com.ponuing.cit.CIT;
import com.ponuing.cit.CITContext;
import com.ponuing.defaults.cit.types.TypeArmor;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    // Apply per stack overrides after vanilla's layer lookup.
    @ModifyArg(
            method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;getArmorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;")
    )
    private Identifier CITReborn$armorTexture(Identifier original,
                                               @Local(argsOnly = true) EquipmentModel.LayerType layerType,
                                               @Local(argsOnly = true) ItemStack stack,
                                               @Local EquipmentModel.Layer layer) {
        if (!TypeArmor.CONTAINER.active())
            return original;
        CIT<TypeArmor> cit = TypeArmor.CONTAINER.getCIT(new CITContext(stack, null, null));
        if (cit == null)
            return original;
        Identifier replacement = cit.type.resolveTexture(layerType, layer.textureId());
        return replacement != null ? replacement : original;
    }
}
