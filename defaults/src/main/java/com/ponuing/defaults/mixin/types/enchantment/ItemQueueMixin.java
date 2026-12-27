package com.ponuing.defaults.mixin.types.enchantment;

import com.ponuing.defaults.cit.types.TypeEnchantment.GlintRenderLayer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(OrderedRenderCommandQueueImpl.class)
public abstract class ItemQueueMixin {
    @Shadow public abstract BatchingRenderCommandQueue getBatchingQueue(int order);

    // Queue the glint while the stack is still known.
    @Inject(method = "submitItem", at = @At("RETURN"))
    private void CITReborn$item(MatrixStack matrices, ItemDisplayContext mode, int light, int overlay, int outline,
                                int[] tints, List<BakedQuad> quads, RenderLayer layer, ItemRenderState.Glint glint, CallbackInfo ci) {
        if (CONTAINER.shouldApply())
            GlintRenderLayer.item(layer, true).submit(pass -> getBatchingQueue(0).submitItem(
                    matrices, mode, light, overlay, 0, tints, quads, pass, ItemRenderState.Glint.NONE));
    }

    @Inject(method = "submitModelPart", at = @At("RETURN"))
    private void CITReborn$part(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay,
                                Sprite sprite, boolean solid, boolean glint, int color,
                                ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline, CallbackInfo ci) {
        if (CONTAINER.shouldApply())
            GlintRenderLayer.item(layer, solid).submit(pass -> getBatchingQueue(0).submitModelPart(
                    part, matrices, pass, light, overlay, sprite, solid, false, color, null, 0));
    }
}
