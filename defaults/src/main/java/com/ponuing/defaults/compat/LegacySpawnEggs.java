package com.ponuing.defaults.compat;

import net.minecraft.datafixer.fix.EntityIdFix;
import net.minecraft.datafixer.fix.ItemSpawnEggFix;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Before the flattening, a single item used damage and later EntityTag.id to select the mob. */
public final class LegacySpawnEggs {
    private static final Map<Item, Identifier> TYPES = new IdentityHashMap<>();
    private static final Map<String, Integer> DAMAGE = new HashMap<>();
    private static final Map<String, String> OLD_NAMES = new HashMap<>();

    static {
        for (var type : Registries.ENTITY_TYPE) {
            var egg = SpawnEggItem.forEntity(type);
            if (egg != null)
                TYPES.put(egg, Registries.ENTITY_TYPE.getId(type));
        }
        String[] names = ItemSpawnEggFix.DAMAGE_TO_ENTITY_IDS;
        for (int i = 0; i < names.length; i++) {
            if (names[i] == null)
                continue;
            String id = EntityIdFix.RENAMED_ENTITIES.get(names[i]);
            if (id == null)
                continue;
            String current = switch (id) {
                case "minecraft:zombie_pigman" -> "minecraft:zombified_piglin";
                case "minecraft:villager_golem" -> "minecraft:iron_golem";
                case "minecraft:snowman" -> "minecraft:snow_golem";
                default -> id;
            };
            DAMAGE.put(current, i);
            OLD_NAMES.put(current, names[i]);
        }
    }

    private LegacySpawnEggs() { }

    public static Identifier type(Item item) {
        return TYPES.get(item);
    }

    public static int damage(Item item) {
        Identifier type = type(item);
        return type == null ? 0 : DAMAGE.getOrDefault(type.toString(), 0);
    }

    public static String oldName(String type) {
        return OLD_NAMES.get(type);
    }
}
