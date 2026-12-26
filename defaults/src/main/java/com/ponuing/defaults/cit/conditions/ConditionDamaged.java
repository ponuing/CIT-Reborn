package com.ponuing.defaults.cit.conditions;

import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.builtin.conditions.BooleanCondition;

public class ConditionDamaged extends BooleanCondition {
    public static final CITConditionContainer<ConditionDamaged> CONTAINER =
            new CITConditionContainer<>(ConditionDamaged.class, ConditionDamaged::new, "damaged");

    @Override
    protected boolean getValue(CITContext context) {
        return context.stack.isDamaged();
    }
}
