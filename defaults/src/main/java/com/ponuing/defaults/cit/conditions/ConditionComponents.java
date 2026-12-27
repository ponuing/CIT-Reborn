package com.ponuing.defaults.cit.conditions;

import com.mojang.serialization.DynamicOps;
import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.CITParsingException;
import com.ponuing.defaults.compat.LegacyItemTag;
import com.ponuing.defaults.compat.LegacyNbtUtils;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;
import net.minecraft.component.ComponentType;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.nbt.NbtByte;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtInt;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.Set;

import static net.minecraft.component.DataComponentTypes.*;

public class ConditionComponents extends CITCondition {
    public static final CITConditionContainer<ConditionComponents> CONTAINER = new CITConditionContainer<>(ConditionComponents.class, ConditionComponents::new,
            "components", "component", "nbt");
    private static final DynamicOps<NbtElement> STATIC_OPS = DynamicRegistryManager.of(Registries.REGISTRIES).getOps(NbtOps.INSTANCE);

    private final ConditionNBT matcher = new ConditionNBT();
    private ComponentType<?> componentType;
    private String tooltipKey;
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
        if (id == null)
            throw new CITParsingException("Invalid component id \"" + parts[0] + "\"", properties, value.position());
        if (parts[0].equals("minecraft:hide_tooltip") || parts[0].equals("minecraft:hide_additional_tooltip")) {
            tooltipKey = id.getPath();
            componentType = TOOLTIP_DISPLAY;
        } else if ((componentType = Registries.DATA_COMPONENT_TYPE.get(id)) == null)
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
        if (tooltipKey != null && component instanceof TooltipDisplayComponent tooltip) {
            boolean present = tooltipKey.equals("hide_tooltip") ? tooltip.hideTooltip()
                    : LegacyItemTag.hidesAdditionalTooltip(tooltip.hiddenComponents());
            return present && matcher.testPath(new NbtCompound(), 0, context);
        }
        if (matcher.path.length == 1 && matcher.path[0].equals("show_in_tooltip")
                && (type == ENCHANTMENTS || type == STORED_ENCHANTMENTS || type == ATTRIBUTE_MODIFIERS
                || type == UNBREAKABLE || type == CAN_BREAK || type == CAN_PLACE_ON || type == DYED_COLOR || type == TRIM)) {
            var tooltip = context.stack.getOrDefault(TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT);
            return matcher.testValue(NbtByte.of(!tooltip.hiddenComponents().contains(type)), context);
        }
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
        if (component instanceof ItemEnchantmentsComponent enchantments) {
            var levels = new NbtCompound();
            for (var entry : enchantments.getEnchantmentEntries())
                entry.getKey().getKey().ifPresent(key -> levels.putInt(key.getValue().toString(), entry.getIntValue()));
            int offset = matcher.path.length > 0 && matcher.path[0].equals("levels") ? 1 : 0;
            return matcher.testPath(levels, offset, context);
        }

        var codec = type.getCodec();
        if (codec == null)
            return false;
        var ops = context.world == null ? STATIC_OPS : context.world.getRegistryManager().getOps(NbtOps.INSTANCE);
        NbtElement nbt = codec.encodeStart(ops, component).result().orElse(null);
        if (nbt == null)
            return false;
        String first = matcher.path.length > 0 ? matcher.path[0] : "";
        if (type == ATTRIBUTE_MODIFIERS && first.equals("modifiers"))
            return matcher.testPath(nbt, 1, context);
        if (type == CAN_BREAK || type == CAN_PLACE_ON) {
            boolean wrapped = first.equals("predicates");
            // 1.21.5 stores single predicates as compounds.
            if (nbt instanceof NbtCompound && (wrapped || first.equals("0") || first.equals("*") || first.equals("count"))) {
                var list = new NbtList();
                list.add(nbt);
                nbt = list;
            }
            return matcher.testPath(nbt, wrapped ? 1 : 0, context);
        }
        return matcher.testPath(nbt, 0, context);
    }
}
