package com.ponuing.defaults.mixin.types.enchantment;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ponuing.cit.CITContext;
import com.ponuing.defaults.cit.types.TypeEnchantment;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(ItemModelManager.class)
public class ItemModelManagerMixin {
    // Glint flags are decided during update, but GUI and dropped items are drawn later.
    @WrapMethod(method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;Lnet/minecraft/world/World;Lnet/minecraft/entity/LivingEntity;I)V")
    private void CITReborn$prepareGlint(ItemRenderState state, ItemStack stack, ModelTransformationMode mode,
                                         World world, LivingEntity entity, int seed, Operation<Void> original) {
        if (!CONTAINER.active()) {
            original.call(state, stack, mode, world, entity, seed);
            return;
        }
        CITContext context = new CITContext(stack, world, entity, mode);
        ((TypeEnchantment.RenderState) state).CITReborn$setGlintContext(context);
        CONTAINER.withContext(context, () -> original.call(state, stack, mode, world, entity, seed));
    }
}
