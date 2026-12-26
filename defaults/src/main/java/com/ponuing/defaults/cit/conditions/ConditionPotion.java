package com.ponuing.defaults.cit.conditions;

import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.builtin.conditions.IdentifierCondition;
import com.ponuing.defaults.compat.LegacyItemTag;
import com.ponuing.defaults.compat.LegacyNbtUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

public class ConditionPotion extends IdentifierCondition {
    public static final CITConditionContainer<ConditionPotion> CONTAINER =
            new CITConditionContainer<>(ConditionPotion.class, ConditionPotion::new, "potion");

    private String effectName;

    public static ConditionPotion forTexture(String name) {
        var condition = new ConditionPotion();
        condition.effectName = switch (name) {
            case "confusion" -> "nausea";
            case "damageboost" -> "strength";
            case "digslowdown" -> "mining_fatigue";
            case "digspeed" -> "haste";
            case "fireresistance" -> "fire_resistance";
            case "harm" -> "instant_damage";
            case "heal" -> "instant_health";
            case "healthboost" -> "health_boost";
            case "jump" -> "jump_boost";
            case "moveslowdown" -> "slowness";
            case "movespeed" -> "speed";
            case "nightvision" -> "night_vision";
            case "waterbreathing" -> "water_breathing";
            default -> name;
        };
        return condition;
    }

    @Override
    public boolean test(CITContext context) {
        if (effectName == null)
            return super.test(context);
        var contents = context.stack.get(DataComponentTypes.POTION_CONTENTS);
        if (effectName.equals("other"))
            return contents == null || !contents.hasEffects();
        var id = potionId(context);
        if (id != null && id.getPath().equals(effectName))
            return true;
        if (contents != null)
            for (var effect : contents.getEffects())
                if (effect.getEffectType().getKey().map(key -> key.getValue().getPath().equals(effectName)).orElse(false))
                    return true;
        return false;
    }

    @Override
    protected Identifier getValue(CITContext context) {
        return potionId(context);
    }

    /** Pre-1.9 potion metadata used by damage and damageMask rules. */
    static int damage(Identifier id, boolean splash) {
        if (id == null || !id.getNamespace().equals("minecraft"))
            return 0;
        String path = id.getPath();
        int flags = splash ? 0x4000 : 0x2000;
        if (path.startsWith("long_")) {
            flags |= 0x40;
            path = path.substring(5);
        } else if (path.startsWith("strong_")) {
            flags |= 0x20;
            path = path.substring(7);
        }
        return switch (path) {
            case "water" -> 0;
            case "awkward" -> 16;
            case "thick" -> 32;
            case "mundane" -> 64;
            case "regeneration" -> flags | 1;
            case "swiftness" -> flags | 2;
            case "fire_resistance" -> flags | 3;
            case "poison" -> flags | 4;
            case "healing" -> flags | 5;
            case "night_vision" -> flags | 6;
            case "weakness" -> flags | 8;
            case "strength" -> flags | 9;
            case "slowness" -> flags | 10;
            case "leaping" -> flags | 11;
            case "harming" -> flags | 12;
            case "water_breathing" -> flags | 13;
            case "invisibility" -> flags | 14;
            default -> 0;
        };
    }

    static Identifier potionId(CITContext context) {
        var contents = context.stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents != null) {
            var potion = contents.potion().flatMap(RegistryEntry::getKey).map(RegistryKey::getValue);
            if (potion.isPresent())
                return potion.get();
        }
        String legacy = LegacyNbtUtils.readString(LegacyItemTag.customData(context), "Potion", "potion");
        return legacy == null ? null : Identifier.tryParse(legacy);
    }
}
