package com.ponuing.defaults.mixin.types.item;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ponuing.defaults.cit.types.TypeItem;
import net.minecraft.client.render.item.model.BasicItemModel;
import net.minecraft.client.render.item.model.ItemModel;
import net.minecraft.client.render.item.model.SpecialItemModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin({BasicItemModel.Unbaked.class, SpecialItemModel.Unbaked.class})
public class ItemVariantMixin {
    @ModifyReturnValue(method = "bake", at = @At("RETURN"))
    private ItemModel CITReborn$wrapVariant(ItemModel original) {
        if ((Object) this instanceof BasicItemModel.Unbaked basic)
            return TypeItem.CONTAINER.wrapVariant(basic.model(), basic.tints(), original);
        var special = (SpecialItemModel.Unbaked) (Object) this;
        return TypeItem.CONTAINER.wrapVariant(special.base(), List.of(), original);
    }
}
