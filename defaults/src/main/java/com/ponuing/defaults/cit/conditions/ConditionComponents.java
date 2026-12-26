package com.ponuing.defaults.cit.conditions;

import com.mojang.serialization.DynamicOps;
import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.CITParsingException;
import com.ponuing.defaults.compat.LegacyNbtUtils;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;
import net.minecraft.component.ComponentType;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtInt;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.Set;

public class ConditionComponents extends CITCondition {
    public static final CITConditionContainer<ConditionComponents> CONTAINER = new CITConditionContainer<>(ConditionComponents.class, ConditionComponents::new,
            "components", "component", "nbt");

    private final ConditionNBT matcher = new ConditionNBT();
    private ComponentType<?> componentType;
    private boolean grouped;

    @Override
    public void load(PropertyKey key, PropertyValue value, PropertyGroup properties) throws CITParsingException {
        if (key.path().equals("nbt")) {
            matcher.load(key, value, properties);
            return;
        }

        String metadata = LegacyNbtUtils.normalizeComponentPath(value.keyMetadata());
        if (metadata == null || metadata.isBlank())
            throw new CITParsingException("Missing component path", properties, value.position());

        String[] parts = metadata.split("\\.", -1);
        for (String part : parts)
            if (part.isEmpty())
                throw new CITParsingException("Path segment cannot be empty", properties, value.position());

        Identifier id = Identifier.tryParse(parts[0]);
        if (id == null || (componentType = Registries.DATA_COMPONENT_TYPE.get(id)) == null)
            throw new CITParsingException("Unknown component type \"" + parts[0] + "\"", properties, value.position());

        matcher.loadNbtCondition(value, properties, Arrays.copyOfRange(parts, 1, parts.length), value.value());
    }

    @Override
    public Set<Class<? extends CITCondition>> siblingConditions() {
        return !grouped && componentType == null && matcher.canGroup() ? Set.of(ConditionComponents.class) : Set.of();
    }

    @Override
    public <T extends CITCondition> T modifySibling(T sibling) {
        if (sibling != this && sibling instanceof ConditionComponents other && other.componentType == null
                && matcher.group(other.matcher)) {
            other.grouped = true;
            return null;
        }
        return sibling;
    }

    @Override
    public boolean test(CITContext context) {
        return componentType == null ? matcher.test(context) : matcher.finish(testComponent(context, componentType));
    }

    private <T> boolean testComponent(CITContext context, ComponentType<T> type) {
        T component = context.stack.get(type);
        if (component == null)
            return false;
        if (component instanceof Text text && matcher.path.length == 0 && matcher.testString(null, text, context))
            return true;
        if (component instanceof LoreComponent lore && matcher.path.length == 1 && matcher.testLore(lore, matcher.path[0], context))
            return true;
        if (component instanceof DyedColorComponent color && (matcher.path.length == 0
                || matcher.path.length == 1 && matcher.path[0].equals("rgb"))
                && matcher.testValue(NbtInt.of(color.rgb()), context))
            return true;
        if (component instanceof CustomModelDataComponent model && matcher.path.length == 0
                && model.getFloat(0) != null && matcher.testValue(NbtFloat.of(model.getFloat(0)), context))
            return true;
        if (component instanceof ItemEnchantmentsComponent enchantments && matcher.path.length > 0 && matcher.path[0].equals("levels")) {
            var levels = new NbtCompound();
            for (var entry : enchantments.getEnchantmentEntries())
                entry.getKey().getKey().ifPresent(key -> levels.putInt(key.getValue().toString(), entry.getIntValue()));
            return matcher.testPath(levels, 1, context);
        }

        var codec = type.getCodec();
        if (codec == null)
            return false;
        DynamicOps<NbtElement> ops = context.world == null ? NbtOps.INSTANCE : context.world.getRegistryManager().getOps(NbtOps.INSTANCE);
        return codec.encodeStart(ops, component).result()
                .filter(nbt -> matcher.testPath(nbt, 0, context)).isPresent();
    }
}
