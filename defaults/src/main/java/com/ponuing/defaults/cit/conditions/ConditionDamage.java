package com.ponuing.defaults.cit.conditions;

import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.builtin.conditions.IntegerCondition;
import net.minecraft.item.PotionItem;
import net.minecraft.item.Items;

import java.util.Set;

public class ConditionDamage extends IntegerCondition {
    public static final CITConditionContainer<ConditionDamage> CONTAINER = new CITConditionContainer<>(ConditionDamage.class, ConditionDamage::new,
            "damage");

    protected Integer mask = null;
    private ConditionItems items;

    public ConditionDamage() {
        super(true, false, true);
    }

    @Override
    protected int getValue(CITContext context) {
        int value;
        if (context.stack.getItem() instanceof PotionItem)
            value = ConditionPotion.damage(ConditionPotion.potionId(context), context.stack.isOf(Items.SPLASH_POTION));
        else if (context.stack.getMaxDamage() > 0)
            value = context.stack.getDamage();
        else
            value = items == null ? 0 : items.dataValue(context.stack.getItem());
        if (mask != null)
            value &= mask;
        return value;
    }

    @Override
    protected int getPercentageTotalValue(CITContext context) {
        return context.stack.getMaxDamage();
    }

    @Override
    public Set<Class<? extends CITCondition>> siblingConditions() {
        return Set.of(ConditionDamageMask.class, ConditionItems.class);
    }

    @Override
    public <T extends CITCondition> T modifySibling(T sibling) {
        if (sibling instanceof ConditionDamageMask damageMask) {
            this.mask = damageMask.getMask();
            return null;
        }
        if (sibling instanceof ConditionItems conditionItems)
            items = conditionItems;
        return sibling;
    }
}
