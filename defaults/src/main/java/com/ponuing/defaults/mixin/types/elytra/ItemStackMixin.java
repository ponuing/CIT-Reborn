package com.ponuing.defaults.mixin.types.elytra;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.ponuing.cit.CITCache;
import com.ponuing.defaults.cit.types.TypeElytra;

@Mixin(ItemStack.class)
public class ItemStackMixin implements TypeElytra.CITCacheElytra {
    @Unique private CITCache.Single<TypeElytra> CITReborn$cacheTypeElytra;

    @Override
    public CITCache.Single<TypeElytra> CITReborn$getCacheTypeElytra() {
        if (CITReborn$cacheTypeElytra == null)
            CITReborn$cacheTypeElytra = new CITCache.Single<>(TypeElytra.CONTAINER::getRealTimeCIT);
        return this.CITReborn$cacheTypeElytra;
    }
}
