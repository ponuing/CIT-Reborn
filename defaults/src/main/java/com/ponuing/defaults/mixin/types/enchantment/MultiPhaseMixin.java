package com.ponuing.defaults.mixin.types.enchantment;

import com.ponuing.defaults.cit.types.TypeEnchantment;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.render.RenderLayer$MultiPhase")
public class MultiPhaseMixin implements TypeEnchantment.GlintLayer {
    @Unique private Vector4fc tint;
    @Unique private int tintTick;

    @Override
    public boolean CITReborn$bind(Vector4f color, int tick) {
        // Commands sharing a layer are drawn together.
        if (tint != null && tintTick == tick)
            return tint.equals(color);
        tint = color;
        tintTick = tick;
        return true;
    }

    @ModifyArg(method = "draw", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gl/DynamicUniforms;write(Lorg/joml/Matrix4fc;Lorg/joml/Vector4fc;Lorg/joml/Vector3fc;Lorg/joml/Matrix4fc;F)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    private Vector4fc CITReborn$color(Vector4fc color) {
        return tint == null ? color : tint;
    }
}
