package com.ponuing.defaults.mixin.types.enchantment;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.ponuing.defaults.cit.types.TypeEnchantment;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(value = net.minecraft.client.render.item.ItemRenderer.class, priority = 200)
public class ItemRendererMixin {
    @Inject(method = "getArmorGlintConsumer", cancellable = true, at = @At("RETURN"))
    private static void CITReborn$armorGlint(VertexConsumerProvider provider, RenderLayer layer, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        if (!CONTAINER.shouldApply())
            return;

        VertexConsumer vertexConsumer = TypeEnchantment.GlintRenderLayer.ARMOR_ENTITY_GLINT.tryApply(cir.getReturnValue(), layer, provider);
        if (vertexConsumer != null)
            cir.setReturnValue(vertexConsumer);
    }

    @Inject(method = "getItemGlintConsumer", cancellable = true, at = @At("RETURN"))
    private static void CITReborn$itemGlint(VertexConsumerProvider provider, RenderLayer layer, boolean solid, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        if (!CONTAINER.shouldApply())
            return;
        VertexConsumer vertexConsumer = MinecraftClient.isFabulousGraphicsOrBetter() && layer == TexturedRenderLayers.getItemEntityTranslucentCull() ? TypeEnchantment.GlintRenderLayer.GLINT_TRANSLUCENT.tryApply(cir.getReturnValue(), layer, provider) : (solid ? TypeEnchantment.GlintRenderLayer.GLINT.tryApply(cir.getReturnValue(), layer, provider) : TypeEnchantment.GlintRenderLayer.ENTITY_GLINT.tryApply(cir.getReturnValue(), layer, provider));
        if (vertexConsumer != null)
            cir.setReturnValue(vertexConsumer);
    }

}
