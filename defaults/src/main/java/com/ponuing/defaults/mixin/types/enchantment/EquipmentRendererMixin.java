package com.ponuing.defaults.mixin.types.enchantment;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.ponuing.cit.CITContext;
import com.ponuing.defaults.cit.types.TypeEnchantment.GlintRenderLayer;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(EquipmentRenderer.class)
public class EquipmentRendererMixin {
    @Unique private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V";

    @WrapMethod(method = RENDER)
    private void CITReborn$equipmentGlint(EquipmentModel.LayerType layer, RegistryKey<EquipmentAsset> asset,
                                           Model<?> model, Object state, ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                           int light, Identifier texture, int outline, int order, Operation<Void> original) {
        if (!CONTAINER.active()) {
            original.call(layer, asset, model, state, stack, matrices, queue, light, texture, outline, order);
            return;
        }
        CONTAINER.withContext(new CITContext(stack, null, null),
                () -> original.call(layer, asset, model, state, stack, matrices, queue, light, texture, outline, order));
    }

    @Inject(method = RENDER, at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/render/command/RenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"))
    private <S> void CITReborn$armor(EquipmentModel.LayerType layer, RegistryKey<EquipmentAsset> asset, Model<? super S> model,
                                    S state, ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                    int light, Identifier texture, int outline, int order, CallbackInfo ci,
                                    @Share("drawn") LocalBooleanRef drawn) {
        if (!CONTAINER.shouldApply() || drawn.get())
            return;
        drawn.set(true);
        GlintRenderLayer.ARMOR_ENTITY_GLINT.submit(pass -> queue.getBatchingQueue(order + 1)
                .submitModel(model, state, matrices, pass, light, OverlayTexture.DEFAULT_UV, 0, null));
    }
}
