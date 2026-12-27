package com.ponuing.defaults.mixin.types.enchantment;

import com.ponuing.defaults.cit.types.TypeEnchantment;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.render.RenderLayer$MultiPhase")
public class MultiPhaseMixin implements TypeEnchantment.GlintLayer {
    @Unique
    private TypeEnchantment effect;

    @Override
    public void CITReborn$setEffect(TypeEnchantment effect) {
        this.effect = effect;
    }

    @ModifyArg(method = "draw", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gl/DynamicUniforms;write(Lorg/joml/Matrix4fc;Lorg/joml/Vector4fc;Lorg/joml/Vector3fc;Lorg/joml/Matrix4fc;F)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    private Vector4fc CITReborn$color(Vector4fc color) {
        return effect == null ? color : effect.color();
    }
}
