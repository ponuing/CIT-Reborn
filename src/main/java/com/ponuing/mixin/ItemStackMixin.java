package com.ponuing.mixin;

import com.ponuing.cit.CITCache;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Invalidate all CIT types without serializing or hashing components at render time. */
@Mixin(ItemStack.class)
public class ItemStackMixin implements CITCache.StackRevision {
    @Unique private int CITReborn$revision;

    @Override
    public int CITReborn$getRevision() {
        return CITReborn$revision;
    }

    @Inject(method = {"set", "remove"}, at = @At("RETURN"))
    private void CITReborn$componentChanged(CallbackInfoReturnable<?> cir) {
        CITReborn$revision++;
    }

    @Inject(method = {"applyChanges", "applyUnvalidatedChanges", "applyComponentsFrom", "setCount"}, at = @At("RETURN"))
    private void CITReborn$stackChanged(CallbackInfo ci) {
        CITReborn$revision++;
    }
}
