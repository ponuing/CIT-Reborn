package com.ponuing.defaults.mixin.types.enchantment;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ponuing.cit.CITContext;
import com.ponuing.defaults.cit.types.TypeEnchantment;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

import static com.ponuing.defaults.cit.types.TypeEnchantment.CONTAINER;

@Mixin(ItemModelManager.class)
public class ItemModelManagerMixin {
    // Glint flags are decided during update, but GUI and dropped items are drawn later.
    @WrapMethod(method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/util/HeldItemContext;I)V")
    private void CITReborn$prepareGlint(ItemRenderState state, ItemStack stack, ItemDisplayContext mode,
                                         World world, HeldItemContext holder, int seed, Operation<Void> original) {
        if (!CONTAINER.active()) {
            original.call(state, stack, mode, world, holder, seed);
            return;
        }
        CITContext context = new CITContext(stack, world, holder, mode);
        ((TypeEnchantment.RenderState) state).CITReborn$setGlintContext(context);
        CONTAINER.withContext(context, () -> {
            CONTAINER.markGlint(state);
            original.call(state, stack, mode, world, holder, seed);
        });
    }
}
