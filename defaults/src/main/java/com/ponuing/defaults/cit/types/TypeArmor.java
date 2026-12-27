package com.ponuing.defaults.cit.types;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import com.ponuing.api.CITTypeContainer;
import com.ponuing.cit.*;
import com.ponuing.defaults.cit.conditions.ConditionItems;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;

import java.util.*;
import java.util.function.BiFunction;

public class TypeArmor extends CITType {
    public static final Container CONTAINER = new Container();

    public final Map<String, Identifier> textures = new HashMap<>();

    @Override
    public Set<PropertyKey> typeProperties() {
        return Set.of(PropertyKey.of("texture"));
    }

    private static boolean isArmor(Item item) {
        if (item == null || item == Items.ELYTRA)
            return false;
        var equipment = item.getComponents().get(DataComponentTypes.EQUIPPABLE);
        return equipment != null && equipment.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                && equipment.assetId().isPresent();
    }

    @Override
    public void load(List<CITCondition> conditions, PropertyGroup properties, ResourceManager resourceManager) throws CITParsingException {
        boolean itemsConditionPresent = false;
        for (CITCondition condition : conditions)
            if (condition instanceof ConditionItems conditionItems)
                for (Item item : conditionItems.items)
                    if (isArmor(item))
                        itemsConditionPresent = true;
                    else
                        throw new CITParsingException("This type only accepts armor items for the items condition", properties, -1);

        if (!itemsConditionPresent) {
            Item item = ConditionItems.resolveItem(Identifier.tryParse(properties.stripName()));
            if (!isArmor(item))
                throw new CITParsingException("Not targeting any item type", properties, -1);
            conditions.add(new ConditionItems(item));
        }

        for (PropertyValue propertyValue : properties.get("citresewn", "texture")) {
            Identifier identifier = resolveAsset(properties.identifier, propertyValue, "textures", ".png", resourceManager);
            if (identifier == null) {
                warn("Skipping missing armor texture " + propertyValue.value(), propertyValue, properties);
                continue;
            }

            textures.put(propertyValue.keyMetadata(), identifier);
        }
        if (textures.isEmpty())
            throw new CITParsingException("No usable armor textures", properties, -1);
    }

    public static class Container extends CITTypeContainer<TypeArmor> {
        public Container() {
            super(TypeArmor.class, TypeArmor::new, "armor");
        }

        public final List<BiFunction<LivingEntity, EquipmentSlot, ItemStack>> getItemInSlotCompatRedirects = new ArrayList<>();

        public Set<CIT<TypeArmor>> loaded = new HashSet<>();
        public Map<Item, Set<CIT<TypeArmor>>> loadedTyped = new IdentityHashMap<>();

        @Override
        public void load(List<CIT<TypeArmor>> parsedCITs) {
            loaded.addAll(parsedCITs);
            for (CIT<TypeArmor> cit : parsedCITs)
                for (CITCondition condition : cit.conditions)
                    if (condition instanceof ConditionItems items)
                        for (Item item : items.items)
                            loadedTyped.computeIfAbsent(item, i -> new LinkedHashSet<>()).add(cit);
        }

        @Override
        public void dispose() {
            loaded.clear();
            loadedTyped.clear();
        }

        public CIT<TypeArmor> getCIT(CITContext context) {
            return ((CITCacheArmor) (Object) context.stack).CITReborn$getCacheTypeArmor().get(context).get();
        }

        public CIT<TypeArmor> getRealTimeCIT(CITContext context) {
            Set<CIT<TypeArmor>> loadedForItemType = loadedTyped.get(context.stack.getItem());
            if (loadedForItemType != null)
                for (CIT<TypeArmor> cit : loadedForItemType)
                    if (cit.test(context))
                        return cit;

            return null;
        }

        public ItemStack getVisualItemInSlot(LivingEntity entity, EquipmentSlot slot) {
            for (BiFunction<LivingEntity, EquipmentSlot, ItemStack> redirect : getItemInSlotCompatRedirects) {
                ItemStack stack = redirect.apply(entity, slot);
                if (stack != null)
                    return stack;
            }

            return entity.getEquippedStack(slot);
        }
    }

    public interface CITCacheArmor {
        CITCache.Single<TypeArmor> CITReborn$getCacheTypeArmor();
    }

    public Identifier resolveTexture(EquipmentModel.LayerType layerType, Identifier layerTextureId) {
        if (layerType != EquipmentModel.LayerType.HUMANOID && layerType != EquipmentModel.LayerType.HUMANOID_LEGGINGS)
            return null;

        String path = layerTextureId.getPath();
        String material = path.substring(path.lastIndexOf('/') + 1);
        String overlay = material.endsWith("_overlay") ? "_overlay" : "";
        material = material.substring(0, material.length() - overlay.length());
        String suffix = (layerType == EquipmentModel.LayerType.HUMANOID_LEGGINGS ? "2" : "1") + overlay;
        Identifier texture = textures.get(material + "_layer_" + suffix);
        if (texture == null) texture = textures.get("layer_" + suffix);
        if (texture == null) texture = textures.get(suffix);
        if (texture == null) texture = textures.get("layer" + suffix);
        return texture != null ? texture : textures.get(null);
    }
}
