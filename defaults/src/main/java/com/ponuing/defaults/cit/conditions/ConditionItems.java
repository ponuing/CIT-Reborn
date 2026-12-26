package com.ponuing.defaults.cit.conditions;

import net.minecraft.datafixer.fix.ItemIdFix;
import net.minecraft.datafixer.fix.ItemInstanceTheFlatteningFix;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.builtin.conditions.IdentifierCondition;
import com.ponuing.cit.builtin.conditions.ListCondition;
import com.ponuing.cit.CITParsingException;
import com.ponuing.defaults.compat.LegacySpawnEggs;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class ConditionItems extends ListCondition<ConditionItems.ItemCondition> {
    public static final CITConditionContainer<ConditionItems> CONTAINER = new CITConditionContainer<>(ConditionItems.class, ConditionItems::new,
            "items", "matchItems");

    public Item[] items = new Item[0];
    private final Map<Item, Integer> oldData = new IdentityHashMap<>();

    public ConditionItems() {
        super(ItemCondition.class, ItemCondition::new);
    }

    public ConditionItems(Item... items) {
        this();
        this.items = items;
    }

    /** Numeric IDs in older MCPatcher and OptiFine packs predate registry raw IDs. */
    public static Item resolveItem(Identifier id) {
        if (id == null)
            return null;
        if (Registries.ITEM.containsId(id))
            return Registries.ITEM.get(id);
        String old = legacyName(id);
        if (old == null)
            return null;
        String flattened = ItemInstanceTheFlatteningFix.getItem(old, 0);
        Identifier current = currentId(flattened != null ? flattened : old);
        return current != null && Registries.ITEM.containsId(current) ? Registries.ITEM.get(current) : null;
    }

    private static Identifier currentId(String flattened) {
        // The 1.13 flattening table predates these registry renames.
        return Identifier.tryParse(switch (flattened) {
            case "minecraft:clownfish" -> "minecraft:tropical_fish";
            case "minecraft:rose_red" -> "minecraft:red_dye";
            case "minecraft:cactus_green" -> "minecraft:green_dye";
            case "minecraft:dandelion_yellow" -> "minecraft:yellow_dye";
            case "minecraft:sign" -> "minecraft:oak_sign";
            case "minecraft:wooden_door" -> "minecraft:oak_door";
            case "minecraft:boat" -> "minecraft:oak_boat";
            case "minecraft:zombie_pigman_spawn_egg" -> "minecraft:zombified_piglin_spawn_egg";
            default -> flattened;
        });
    }

    private static String legacyName(Identifier id) {
        if (!id.getNamespace().equals("minecraft"))
            return null;
        if (!id.getPath().isEmpty() && id.getPath().chars().allMatch(Character::isDigit)) {
            try {
                String old = ItemIdFix.fromId(Integer.parseInt(id.getPath()));
                return "minecraft:air".equals(old) ? null : old;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return id.toString();
    }

    int dataValue(Item item) {
        return oldData.getOrDefault(item, 0);
    }

    private void addVariants(Identifier id, Set<Item> items, boolean metadata) {
        if (!metadata && Registries.ITEM.containsId(id))
            return;
        String name = legacyName(id);
        if (name == null)
            return;
        if (name.equals("minecraft:potion"))
            items.add(Items.SPLASH_POTION);
        // Old block/item IDs (e.g. wool) had up to 16 metadata variants.
        for (int data = 0; data < 16; data++) {
            String flattened = ItemInstanceTheFlatteningFix.getItem(name, data);
            if (flattened == null)
                break;
            Identifier variant = currentId(flattened);
            if (variant != null && Registries.ITEM.containsId(variant)) {
                Item item = Registries.ITEM.get(variant);
                items.add(item);
                oldData.putIfAbsent(item, data);
            }
        }
    }

    @Override
    public void load(PropertyKey key, PropertyValue value, PropertyGroup properties) throws CITParsingException {
        super.load(key, value, properties);

        Set<Item> items = new LinkedHashSet<>();

        boolean metadata = !properties.get("citresewn", "damage").isEmpty();
        for (ItemCondition itemCondition : this.conditions)
            if ("minecraft:spawn_egg".equals(legacyName(itemCondition.getValue(null)))) {
                for (var egg : SpawnEggItem.getAll()) {
                    items.add(egg);
                    oldData.put(egg, LegacySpawnEggs.damage(egg));
                }
            } else if (itemCondition.item != null) {
                items.add(itemCondition.item);
                addVariants(itemCondition.getValue(null), items, metadata);
            }

        if (items.isEmpty())
            throw new CITParsingException("No known items in items condition", properties, value.position());

        this.items = items.toArray(new Item[0]);
    }

    @Override
    public boolean test(CITContext context) {
        for (Item item : this.items)
            if (context.stack.getItem() == item)
                return true;

        return false;
    }

    protected static class ItemCondition extends IdentifierCondition {
        public Item item = null;

        @Override
        public void load(PropertyKey key, PropertyValue value, PropertyGroup properties) throws CITParsingException {
            super.load(key, value, properties);

            this.item = resolveItem(this.value);
            if (this.item == null && !"minecraft:spawn_egg".equals(legacyName(this.value)))
                warn(this.value + " is not in the item registry", value, properties);
        }

        @Override
        protected Identifier getValue(CITContext context) {
            return this.value;
        }
    }
}
