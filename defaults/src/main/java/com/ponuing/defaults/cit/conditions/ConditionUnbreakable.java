package com.ponuing.defaults.cit.conditions;

import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.builtin.conditions.BooleanCondition;
import net.minecraft.component.DataComponentTypes;

public class ConditionUnbreakable extends BooleanCondition {
    public static final CITConditionContainer<ConditionUnbreakable> CONTAINER =
            new CITConditionContainer<>(ConditionUnbreakable.class, ConditionUnbreakable::new, "unbreakable");

    @Override
    protected boolean getValue(CITContext context) {
        return context.stack.contains(DataComponentTypes.UNBREAKABLE);
    }
}
