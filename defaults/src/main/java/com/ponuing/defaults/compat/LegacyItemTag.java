package com.ponuing.defaults.compat;

import com.ponuing.cit.CITContext;
import net.minecraft.component.ComponentType;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.BlockPredicatesComponent;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.datafixer.fix.BannerPatternFormatFix;
import net.minecraft.entity.TypedEntityData;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.nbt.*;
import net.minecraft.predicate.StatePredicate;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.stream.Collectors;

import static net.minecraft.component.DataComponentTypes.*;

/** Pre-1.20.5 item tags built without serializing across world registries. */
public final class LegacyItemTag {
    private static final Function<CITContext, NbtCompound> PLAIN = context -> create(context.stack, context.world, false);
    private static final Function<CITContext, NbtCompound> RAW = context -> create(context.stack, context.world, true);
    private static final Function<CITContext, NbtCompound> CUSTOM = context -> context.stack.get(CUSTOM_DATA).copyNbt();
    private static final Map<String, String> BANNER_CODES = BannerPatternFormatFix.OLD_TO_NEW_PATTERNS.entrySet()
            .stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

    // Legacy hide_additional_tooltip components.
    private static final Set<ComponentType<?>> EXTRA_TOOLTIP = Set.of(BANNER_PATTERNS, BEES,
            BLOCK_ENTITY_DATA, BLOCK_STATE, BUNDLE_CONTENTS, CHARGED_PROJECTILES, CONTAINER, CONTAINER_LOOT,
            FIREWORK_EXPLOSION, FIREWORKS, INSTRUMENT, MAP_ID, PAINTING_VARIANT, POT_DECORATIONS,
            POTION_CONTENTS, TROPICAL_FISH_PATTERN, WRITTEN_BOOK_CONTENT);

    private LegacyItemTag() { }

    public static boolean hidesAdditionalTooltip(Set<ComponentType<?>> hidden) {
        return hidden.stream().anyMatch(EXTRA_TOOLTIP::contains);
    }

    public static NbtCompound get(CITContext context, boolean raw) {
        return context.nbt(raw ? RAW : PLAIN);
    }

    public static NbtCompound customData(CITContext context) {
        return context.stack.contains(CUSTOM_DATA) ? context.nbt(CUSTOM) : null;
    }

    public static Text customName(ItemStack stack) {
        var name = stack.get(CUSTOM_NAME);
        if (name != null)
            return name;
        // Server items can have a non-renameable item_name instead of custom_name.
        var itemName = stack.get(ITEM_NAME);
        return itemName != null && !itemName.equals(stack.getDefaultComponents().get(ITEM_NAME)) ? itemName : null;
    }

    private static NbtCompound create(ItemStack stack, World world, boolean raw) {
        var data = stack.get(CUSTOM_DATA);
        NbtCompound tag = data == null ? new NbtCompound() : data.copyNbt();
        display(tag, stack, world, raw);
        durability(tag, stack);
        enchantments(tag, "Enchantments", stack.get(ENCHANTMENTS));
        enchantments(tag, "StoredEnchantments", stack.get(STORED_ENCHANTMENTS));
        books(tag, stack, world, raw);
        potions(tag, stack);
        equipment(tag, stack);
        profile(tag, stack);
        blocks(tag, stack, world, raw);
        projectiles(tag, stack, world, raw);

        var mapId = stack.get(MAP_ID);
        if (mapId != null)
            tag.putInt("map", mapId.id());
        var decorations = stack.get(MAP_DECORATIONS);
        if (decorations != null && !decorations.decorations().isEmpty()) {
            var list = new NbtList();
            decorations.decorations().forEach((name, decoration) -> {
                var entry = new NbtCompound();
                entry.putString("id", name);
                entry.putByte("type", (byte) Registries.MAP_DECORATION_TYPE.getRawId(decoration.type().value()));
                entry.putDouble("x", decoration.x());
                entry.putDouble("z", decoration.z());
                entry.putDouble("rot", decoration.rotation());
                list.add(entry);
            });
            tag.put("Decorations", list);
        }
        var instrument = stack.get(INSTRUMENT);
        if (instrument != null)
            instrument.instrument().getKey().ifPresent(key -> tag.putString("instrument", key.getValue().toString()));
        var recipes = stack.get(RECIPES);
        if (recipes != null) {
            var list = new NbtList();
            recipes.forEach(key -> list.add(NbtString.of(key.getValue().toString())));
            tag.put("Recipes", list);
        }
        var lodestone = stack.get(LODESTONE_TRACKER);
        if (lodestone != null) {
            tag.putBoolean("LodestoneTracked", lodestone.tracked());
            lodestone.target().ifPresent(target -> {
                tag.putString("LodestoneDimension", target.dimension().getValue().toString());
                var pos = new NbtCompound();
                pos.putInt("X", target.pos().getX());
                pos.putInt("Y", target.pos().getY());
                pos.putInt("Z", target.pos().getZ());
                tag.put("LodestonePos", pos);
            });
        }
        return tag;
    }

    private static NbtString text(Text text, World world, boolean raw) {
        return raw ? LegacyNbtUtils.textTag(text, world) : NbtString.of(text.getString());
    }

    private static void display(NbtCompound tag, ItemStack stack, World world, boolean raw) {
        NbtCompound display = tag.getCompoundOrEmpty("display");
        var name = customName(stack);
        if (name != null)
            display.put("Name", text(name, world, raw));
        var lore = stack.get(LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            var lines = new NbtList();
            lore.lines().forEach(line -> lines.add(text(line, world, raw)));
            display.put("Lore", lines);
        }
        var color = stack.get(DYED_COLOR);
        if (color != null)
            display.putInt("color", color.rgb());
        var mapColor = stack.get(MAP_COLOR);
        if (mapColor != null)
            display.putInt("MapColor", mapColor.rgb());
        if (!display.isEmpty())
            tag.put("display", display);
    }

    private static void durability(NbtCompound tag, ItemStack stack) {
        if (stack.contains(DAMAGE))
            tag.putInt("Damage", stack.getDamage());
        if (stack.contains(UNBREAKABLE))
            tag.putBoolean("Unbreakable", true);
        int cost = stack.getOrDefault(REPAIR_COST, 0);
        if (cost != 0)
            tag.putInt("RepairCost", cost);
        var model = stack.get(CUSTOM_MODEL_DATA);
        Float number = model == null ? null : model.getFloat(0);
        if (number != null) {
            if (number == number.intValue())
                tag.putInt("CustomModelData", number.intValue());
            else
                tag.putFloat("CustomModelData", number);
        }
    }

    private static void enchantments(NbtCompound tag, String name, ItemEnchantmentsComponent component) {
        if (component == null || component.isEmpty())
            return;
        var entries = new NbtList();
        var numeric = new NbtList();
        for (var entry : component.getEnchantmentEntries()) {
            Identifier id = entry.getKey().getKey().map(RegistryKey::getValue).orElse(null);
            if (id == null)
                continue;
            var enchantment = new NbtCompound();
            enchantment.putString("id", id.toString());
            enchantment.putShort("lvl", (short) entry.getIntValue());
            entries.add(enchantment);
            if (name.equals("Enchantments")) {
                Integer legacyId = LegacyNbtUtils.legacyEnchantmentId(id);
                if (legacyId != null) {
                    var old = enchantment.copy();
                    old.putShort("id", legacyId.shortValue());
                    numeric.add(old);
                }
            }
        }
        if (!entries.isEmpty())
            tag.put(name, entries);
        if (!numeric.isEmpty())
            tag.put("ench", numeric);
    }

    private static void books(NbtCompound tag, ItemStack stack, World world, boolean raw) {
        var book = stack.get(WRITTEN_BOOK_CONTENT);
        if (book != null) {
            tag.putString("title", book.title().raw());
            book.title().filtered().ifPresent(title -> tag.putString("filtered_title", title));
            tag.putString("author", book.author());
            tag.putInt("generation", book.generation());
            tag.putBoolean("resolved", book.resolved());
            var pages = new NbtList();
            var filtered = new NbtCompound();
            book.pages().forEach(page -> {
                page.filtered().ifPresent(value -> filtered.put(Integer.toString(pages.size()), text(value, world, raw)));
                pages.add(text(page.raw(), world, raw));
            });
            tag.put("pages", pages);
            if (!filtered.isEmpty())
                tag.put("filtered_pages", filtered);
        }
        var draft = stack.get(WRITABLE_BOOK_CONTENT);
        if (draft != null) {
            var pages = new NbtList();
            var filtered = new NbtCompound();
            draft.pages().forEach(page -> {
                page.filtered().ifPresent(value -> filtered.putString(Integer.toString(pages.size()), value));
                pages.add(NbtString.of(page.raw()));
            });
            tag.put("pages", pages);
            if (!filtered.isEmpty())
                tag.put("filtered_pages", filtered);
        }
    }

    private static void potions(NbtCompound tag, ItemStack stack) {
        var potion = stack.get(POTION_CONTENTS);
        if (potion != null) {
            potion.potion().flatMap(e -> e.getKey()).ifPresent(key -> tag.putString("Potion", key.getValue().toString()));
            potion.customColor().ifPresent(rgb -> tag.putInt("CustomPotionColor", rgb));
            var effects = new NbtList();
            var modern = new NbtList();
            for (var effect : potion.customEffects()) {
                var id = effect.getEffectType().getKey().map(RegistryKey::getValue).orElse(null);
                if (id == null)
                    continue;
                var entry = new NbtCompound();
                var legacy = LegacyNbtUtils.LEGACY_STATUS_EFFECT_IDS.get(id);
                if (legacy == null)
                    entry.putString("Id", id.toString());
                else
                    entry.putByte("Id", legacy.byteValue());
                entry.putByte("Amplifier", (byte) effect.getAmplifier());
                entry.putInt("Duration", effect.getDuration());
                entry.putBoolean("Ambient", effect.isAmbient());
                entry.putBoolean("ShowParticles", effect.shouldShowParticles());
                entry.putBoolean("ShowIcon", effect.shouldShowIcon());
                effects.add(entry);
                var named = new NbtCompound();
                named.putString("id", id.toString());
                named.putInt("amplifier", effect.getAmplifier());
                named.putInt("duration", effect.getDuration());
                named.putBoolean("ambient", effect.isAmbient());
                named.putBoolean("show_particles", effect.shouldShowParticles());
                named.putBoolean("show_icon", effect.shouldShowIcon());
                modern.add(named);
            }
            if (!effects.isEmpty()) {
                tag.put("CustomPotionEffects", effects);
                tag.put("custom_potion_effects", modern);
            }
        }
        var stew = stack.get(SUSPICIOUS_STEW_EFFECTS);
        if (stew != null && !stew.effects().isEmpty()) {
            var effects = new NbtList();
            var legacy = new NbtList();
            for (var effect : stew.effects()) {
                var entry = new NbtCompound();
                effect.effect().getKey().ifPresent(key -> {
                    entry.putString("id", key.getValue().toString());
                    var number = LegacyNbtUtils.LEGACY_STATUS_EFFECT_IDS.get(key.getValue());
                    if (number != null) {
                        var old = new NbtCompound();
                        old.putByte("EffectId", number.byteValue());
                        old.putInt("EffectDuration", effect.duration());
                        legacy.add(old);
                    }
                });
                entry.putInt("duration", effect.duration());
                effects.add(entry);
            }
            tag.put("effects", effects);
            if (!legacy.isEmpty())
                tag.put("Effects", legacy);
        }
    }

    private static String attributeName(Identifier id) {
        if (!id.getNamespace().equals("minecraft"))
            return id.toString();
        String prefix = switch (id.getPath()) {
            case "spawn_reinforcements" -> "zombie.";
            case "jump_strength" -> "horse.";
            case "block_break_speed", "block_interaction_range", "entity_interaction_range", "mining_efficiency",
                    "sneaking_speed", "submerged_mining_speed", "sweeping_damage_ratio" -> "player.";
            default -> "generic.";
        };
        return id.withPrefixedPath(prefix).toString();
    }

    private static void equipment(NbtCompound tag, ItemStack stack) {
        var trim = stack.get(TRIM);
        if (trim != null) {
            var data = new NbtCompound();
            trim.material().getKey().ifPresent(key -> data.putString("material", key.getValue().toString()));
            trim.pattern().getKey().ifPresent(key -> data.putString("pattern", key.getValue().toString()));
            tag.put("Trim", data);
        }
        var attributes = stack.get(ATTRIBUTE_MODIFIERS);
        if (attributes != null && !attributes.modifiers().isEmpty() && !attributes.equals(stack.getDefaultComponents().get(ATTRIBUTE_MODIFIERS))) {
            var modifiers = new NbtList();
            for (var entry : attributes.modifiers()) {
                var value = new NbtCompound();
                entry.attribute().getKey().ifPresent(key -> value.putString("AttributeName", attributeName(key.getValue())));
                value.putString("Name", entry.modifier().id().toString());
                value.putDouble("Amount", entry.modifier().value());
                value.putInt("Operation", entry.modifier().operation().getId());
                if (entry.slot() != AttributeModifierSlot.ANY)
                    value.putString("Slot", entry.slot().asString());
                modifiers.add(value);
            }
            tag.put("AttributeModifiers", modifiers);
        }
        var tooltip = stack.get(TOOLTIP_DISPLAY);
        if (tooltip == null)
            return;
        var hidden = tooltip.hiddenComponents();
        int flags = 0;
        if (hidden.contains(ENCHANTMENTS)) flags |= 1;
        if (hidden.contains(ATTRIBUTE_MODIFIERS)) flags |= 2;
        if (hidden.contains(UNBREAKABLE)) flags |= 4;
        if (hidden.contains(CAN_BREAK)) flags |= 8;
        if (hidden.contains(CAN_PLACE_ON)) flags |= 16;
        if (hidden.contains(STORED_ENCHANTMENTS) || hidesAdditionalTooltip(hidden)) flags |= 32;
        if (hidden.contains(DYED_COLOR)) flags |= 64;
        if (hidden.contains(TRIM)) flags |= 128;
        if (flags != 0)
            tag.putInt("HideFlags", flags);
    }

    private static void profile(NbtCompound tag, ItemStack stack) {
        var profile = stack.get(PROFILE);
        if (profile == null)
            return;
        var owner = new NbtCompound();
        profile.getName().ifPresent(name -> owner.putString("Name", name));
        // getGameProfile() invents an offline UUID for name-only heads.
        ProfileComponent.CODEC.encodeStart(NbtOps.INSTANCE, profile).result()
                .flatMap(NbtElement::asCompound).flatMap(nbt -> nbt.getIntArray("id"))
                .ifPresent(id -> owner.putIntArray("Id", id));
        var properties = new NbtCompound();
        profile.getGameProfile().properties().asMap().forEach((name, values) -> {
            var list = new NbtList();
            for (var property : values) {
                var value = new NbtCompound();
                value.putString("Value", property.value());
                if (property.hasSignature())
                    value.putString("Signature", property.signature());
                list.add(value);
            }
            properties.put(name, list);
        });
        if (!properties.isEmpty())
            owner.put("Properties", properties);
        tag.put("SkullOwner", owner);
    }

    private static <T> NbtCompound withId(TypedEntityData<T> data, Registry<T> registry) {
        var tag = data.copyNbtWithoutId();
        var id = registry.getId(data.getType());
        if (id != null)
            tag.putString("id", id.toString());
        return tag;
    }

    private static void blocks(NbtCompound tag, ItemStack stack, World world, boolean raw) {
        predicates(tag, "CanDestroy", stack.get(CAN_BREAK));
        predicates(tag, "CanPlaceOn", stack.get(CAN_PLACE_ON));
        var debug = stack.get(DEBUG_STICK_STATE);
        if (debug != null && !debug.properties().isEmpty()) {
            var properties = new NbtCompound();
            debug.properties().forEach((block, property) -> block.getKey()
                    .ifPresent(key -> properties.putString(key.getValue().toString(), property.getName())));
            tag.put("DebugProperty", properties);
        }
        var entity = stack.get(ENTITY_DATA);
        if (entity != null)
            tag.put("EntityTag", withId(entity, Registries.ENTITY_TYPE));
        if (stack.getItem() instanceof SpawnEggItem) {
            var data = tag.getCompoundOrEmpty("EntityTag");
            Identifier type = LegacySpawnEggs.type(stack.getItem());
            if (type != null && !data.contains("id")) {
                data.putString("id", type.toString());
                tag.put("EntityTag", data);
            }
        }
        var bucket = stack.get(BUCKET_ENTITY_DATA);
        if (bucket != null)
            tag.copyFrom(bucket.copyNbt());
        var state = stack.get(BLOCK_STATE);
        if (state != null && !state.isEmpty()) {
            var block = new NbtCompound();
            state.properties().forEach(block::putString);
            tag.put("BlockStateTag", block);
        }
        var data = stack.get(BLOCK_ENTITY_DATA);
        var block = tag.getCompoundOrEmpty("BlockEntityTag");
        if (data != null)
            block.copyFrom(withId(data, Registries.BLOCK_ENTITY_TYPE));
        if (block.get("front_text") instanceof NbtCompound front) {
            signLines(block, front, "messages", "Text", world, raw);
            signLines(block, front, "filtered_messages", "FilteredText", world, raw);
            front.getString("color").ifPresent(color -> block.putString("Color", color));
            front.getBoolean("has_glowing_text").ifPresent(glowing -> block.putBoolean("GlowingText", glowing));
        }
        var bees = stack.get(BEES);
        if (bees != null && !bees.bees().isEmpty()) {
            var records = new NbtList();
            var oldRecords = new NbtList();
            for (var bee : bees.bees()) {
                var record = new NbtCompound();
                var old = new NbtCompound();
                record.put("entity_data", withId(bee.entityData(), Registries.ENTITY_TYPE));
                record.putInt("ticks_in_hive", bee.ticksInHive());
                record.putInt("min_ticks_in_hive", bee.minTicksInHive());
                old.put("EntityData", record.get("entity_data"));
                old.putInt("TicksInHive", bee.ticksInHive());
                old.putInt("MinOccupationTicks", bee.minTicksInHive());
                records.add(record);
                oldRecords.add(old);
            }
            block.put("bees", records);
            block.put("Bees", oldRecords);
        }
        var container = stack.get(CONTAINER);
        if (container != null) {
            var items = items(container.stream().toList(), world, raw, true);
            if (!items.isEmpty())
                block.put("Items", items);
        }
        var base = stack.get(BASE_COLOR);
        if (base != null)
            block.putInt("Base", base.getIndex());
        var banner = stack.get(BANNER_PATTERNS);
        if (banner != null && !banner.layers().isEmpty()) {
            var patterns = new NbtList();
            for (var layer : banner.layers()) {
                layer.pattern().getKey().ifPresent(key -> {
                    var pattern = new NbtCompound();
                    String id = key.getValue().toString();
                    pattern.putString("Pattern", BANNER_CODES.getOrDefault(id, id));
                    pattern.putInt("Color", layer.color().getIndex());
                    patterns.add(pattern);
                });
            }
            if (!patterns.isEmpty())
                block.put("Patterns", patterns);
        }
        var sherds = stack.get(POT_DECORATIONS);
        if (sherds != null)
            block.put("sherds", net.minecraft.block.entity.Sherds.CODEC, sherds);
        var sound = stack.get(NOTE_BLOCK_SOUND);
        if (sound != null)
            block.putString("note_block_sound", sound.toString());
        var loot = stack.get(CONTAINER_LOOT);
        if (loot != null) {
            block.putString("LootTable", loot.lootTable().getValue().toString());
            block.putLong("LootTableSeed", loot.seed());
        }
        if (!block.isEmpty())
            tag.put("BlockEntityTag", block);
    }

    private static void signLines(NbtCompound block, NbtCompound front, String key, String prefix, World world, boolean raw) {
        var messages = front.getListOrEmpty(key);
        for (int i = 0; i < Math.min(4, messages.size()); i++) {
            var line = messages.get(i);
            String name = prefix + (i + 1);
            if (line instanceof NbtString) {
                block.put(name, line);
            } else {
                var ops = world == null ? NbtOps.INSTANCE : world.getRegistryManager().getOps(NbtOps.INSTANCE);
                TextCodecs.CODEC.parse(ops, line).result().ifPresent(value -> block.put(name, text(value, world, raw)));
            }
        }
    }

    private static void predicates(NbtCompound tag, String name, BlockPredicatesComponent checker) {
        if (checker == null)
            return;
        var entries = new NbtList();
        for (var predicate : checker.predicates) {
            var blocks = predicate.blocks().orElse(null);
            if (blocks == null)
                continue;
            // Legacy syntax: block or #tag, optional [state] and {nbt}.
            var state = new StringJoiner(",", "[", "]").setEmptyValue("");
            predicate.state().flatMap(value -> StatePredicate.CODEC.encodeStart(NbtOps.INSTANCE, value).result())
                    .ifPresent(value -> {
                        if (value instanceof NbtCompound properties)
                            for (String key : properties.getKeys())
                                properties.getString(key).ifPresent(text -> state.add(key + "=" + text));
                    });
            String suffix = state + predicate.nbt().map(nbt -> nbt.nbt().toString()).orElse("");
            if (blocks.getTagKey().isPresent()) {
                entries.add(NbtString.of("#" + blocks.getTagKey().get().id() + suffix));
            } else {
                for (var block : blocks)
                    block.getKey().ifPresent(key -> entries.add(NbtString.of(key.getValue() + suffix)));
            }
        }
        if (!entries.isEmpty())
            tag.put(name, entries);
    }

    private static NbtList items(List<ItemStack> stacks, World world, boolean raw, boolean slots) {
        var list = new NbtList();
        for (int i = 0; i < stacks.size(); i++) {
            var stack = stacks.get(i);
            if (stack.isEmpty())
                continue;
            var item = new NbtCompound();
            if (slots)
                item.putByte("Slot", (byte) i);
            item.putString("id", Registries.ITEM.getId(stack.getItem()).toString());
            item.putByte("Count", (byte) stack.getCount());
            var tag = create(stack, world, raw);
            if (!tag.isEmpty())
                item.put("tag", tag);
            list.add(item);
        }
        return list;
    }

    private static void projectiles(NbtCompound tag, ItemStack stack, World world, boolean raw) {
        var bundle = stack.get(BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty())
            tag.put("Items", items(bundle.stream().toList(), world, raw, false));
        var charged = stack.get(CHARGED_PROJECTILES);
        if (charged != null && !charged.isEmpty()) {
            tag.putBoolean("Charged", true);
            tag.put("ChargedProjectiles", items(charged.getProjectiles(), world, raw, false));
        }
        var explosion = stack.get(FIREWORK_EXPLOSION);
        if (explosion != null)
            tag.put("Explosion", explosion(explosion));
        var fireworks = stack.get(FIREWORKS);
        if (fireworks != null) {
            var data = new NbtCompound();
            data.putByte("Flight", (byte) fireworks.flightDuration());
            var effects = new NbtList();
            fireworks.explosions().forEach(effect -> effects.add(explosion(effect)));
            data.put("Explosions", effects);
            tag.put("Fireworks", data);
        }
    }

    private static NbtCompound explosion(FireworkExplosionComponent explosion) {
        var data = new NbtCompound();
        data.putByte("Type", (byte) explosion.shape().getId());
        data.putIntArray("Colors", explosion.colors().toIntArray());
        if (!explosion.fadeColors().isEmpty())
            data.putIntArray("FadeColors", explosion.fadeColors().toIntArray());
        if (explosion.hasTrail()) data.putBoolean("Trail", true);
        if (explosion.hasTwinkle()) data.putBoolean("Flicker", true);
        return data;
    }
}
