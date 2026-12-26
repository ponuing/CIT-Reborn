package com.ponuing.defaults.mixin.types.enchantment;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ponuing.cit.CITContext;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    @WrapMethod(method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Identifier;)V")
    private void CITReborn$equipmentGlint(EquipmentModel.LayerType layer, RegistryKey<EquipmentAsset> asset,
                                           Model model, ItemStack stack, MatrixStack matrices, VertexConsumerProvider vertices,
                                           int light, Identifier texture, Operation<Void> original) {
        if (!CONTAINER.active()) {
            original.call(layer, asset, model, stack, matrices, vertices, light, texture);
            return;
        }
        CONTAINER.withContext(new CITContext(stack, null, null),
                () -> original.call(layer, asset, model, stack, matrices, vertices, light, texture));
    }
}
