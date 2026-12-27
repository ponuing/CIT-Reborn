package com.ponuing.defaults.mixin.types.enchantment;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ponuing.cit.CITContext;
import com.ponuing.defaults.cit.types.TypeEnchantment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderState.class)
public class ItemRenderStateMixin implements TypeEnchantment.RenderState {
    @Unique private CITContext CITReborn$glintContext;

    @Override
    public void CITReborn$setGlintContext(CITContext context) {
        CITReborn$glintContext = context;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void CITReborn$clearGlint(CallbackInfo ci) {
        CITReborn$glintContext = null;
    }

    @WrapMethod(method = "render")
    private void CITReborn$drawGlint(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int outline,
                                     Operation<Void> original) {
        if (CITReborn$glintContext == null) {
            original.call(matrices, queue, light, overlay, outline);
            return;
        }
        TypeEnchantment.CONTAINER.withContext(CITReborn$glintContext, () -> original.call(matrices, queue, light, overlay, outline));
    }
}
