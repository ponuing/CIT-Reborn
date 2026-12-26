package com.ponuing.defaults.mixin.types.armor;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.ponuing.cit.CITCache;
import com.ponuing.defaults.cit.types.TypeArmor;

@Mixin(ItemStack.class)
public class ItemStackMixin implements TypeArmor.CITCacheArmor {
    @Unique private CITCache.Single<TypeArmor> CITReborn$cacheTypeArmor;

    @Override
    public CITCache.Single<TypeArmor> CITReborn$getCacheTypeArmor() {
        if (CITReborn$cacheTypeArmor == null)
            CITReborn$cacheTypeArmor = new CITCache.Single<>(TypeArmor.CONTAINER::getRealTimeCIT);
        return this.CITReborn$cacheTypeArmor;
    }
}
