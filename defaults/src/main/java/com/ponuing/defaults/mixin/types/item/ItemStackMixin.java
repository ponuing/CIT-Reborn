package com.ponuing.defaults.mixin.types.item;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.ponuing.cit.CITCache;
import com.ponuing.defaults.cit.types.TypeItem;

@Mixin(ItemStack.class)
public class ItemStackMixin implements TypeItem.CITCacheItem {
    @Unique private CITCache.Single<TypeItem> CITReborn$cacheTypeItem;

    @Override
    public CITCache.Single<TypeItem> CITReborn$getCacheTypeItem() {
        if (CITReborn$cacheTypeItem == null)
            CITReborn$cacheTypeItem = new CITCache.Single<>(TypeItem.CONTAINER::getRealTimeCIT);
        return this.CITReborn$cacheTypeItem;
    }
}
