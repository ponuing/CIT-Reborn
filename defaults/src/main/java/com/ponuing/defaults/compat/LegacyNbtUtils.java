package com.ponuing.defaults.compat;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.Map;
import java.util.Optional;

public final class LegacyNbtUtils {
    private LegacyNbtUtils() {
    }

    public static final Identifier SWEEPING = Identifier.ofVanilla("sweeping");
    public static final Identifier SWEEPING_EDGE = Identifier.ofVanilla("sweeping_edge");

    public static final Map<Integer, Identifier> LEGACY_ENCHANTMENT_IDS = Map.ofEntries(
            Map.entry(0, Identifier.of("minecraft", "protection")),
            Map.entry(1, Identifier.of("minecraft", "fire_protection")),
            Map.entry(2, Identifier.of("minecraft", "feather_falling")),
            Map.entry(3, Identifier.of("minecraft", "blast_protection")),
            Map.entry(4, Identifier.of("minecraft", "projectile_protection")),
            Map.entry(5, Identifier.of("minecraft", "respiration")),
            Map.entry(6, Identifier.of("minecraft", "aqua_affinity")),
            Map.entry(7, Identifier.of("minecraft", "thorns")),
            Map.entry(8, Identifier.of("minecraft", "depth_strider")),
            Map.entry(9, Identifier.of("minecraft", "frost_walker")),
            Map.entry(10, Identifier.of("minecraft", "binding_curse")),
            Map.entry(16, Identifier.of("minecraft", "sharpness")),
            Map.entry(17, Identifier.of("minecraft", "smite")),
            Map.entry(18, Identifier.of("minecraft", "bane_of_arthropods")),
            Map.entry(19, Identifier.of("minecraft", "knockback")),
            Map.entry(20, Identifier.of("minecraft", "fire_aspect")),
            Map.entry(21, Identifier.of("minecraft", "looting")),
            Map.entry(22, SWEEPING_EDGE),
            Map.entry(32, Identifier.of("minecraft", "efficiency")),
            Map.entry(33, Identifier.of("minecraft", "silk_touch")),
            Map.entry(34, Identifier.of("minecraft", "unbreaking")),
            Map.entry(35, Identifier.of("minecraft", "fortune")),
            Map.entry(48, Identifier.of("minecraft", "power")),
            Map.entry(49, Identifier.of("minecraft", "punch")),
            Map.entry(50, Identifier.of("minecraft", "flame")),
            Map.entry(51, Identifier.of("minecraft", "infinity")),
            Map.entry(61, Identifier.of("minecraft", "luck_of_the_sea")),
            Map.entry(62, Identifier.of("minecraft", "lure")),
            Map.entry(65, Identifier.of("minecraft", "loyalty")),
            Map.entry(66, Identifier.of("minecraft", "impaling")),
            Map.entry(67, Identifier.of("minecraft", "riptide")),
            Map.entry(68, Identifier.of("minecraft", "channeling")),
            Map.entry(70, Identifier.of("minecraft", "mending")),
            Map.entry(71, Identifier.of("minecraft", "vanishing_curse"))
    );

    public static final Map<Identifier, Integer> LEGACY_STATUS_EFFECT_IDS = Map.ofEntries(
            Map.entry(Identifier.of("minecraft", "speed"), 1),
            Map.entry(Identifier.of("minecraft", "slowness"), 2),
            Map.entry(Identifier.of("minecraft", "haste"), 3),
            Map.entry(Identifier.of("minecraft", "mining_fatigue"), 4),
            Map.entry(Identifier.of("minecraft", "strength"), 5),
            Map.entry(Identifier.of("minecraft", "instant_health"), 6),
            Map.entry(Identifier.of("minecraft", "instant_damage"), 7),
            Map.entry(Identifier.of("minecraft", "jump_boost"), 8),
            Map.entry(Identifier.of("minecraft", "nausea"), 9),
            Map.entry(Identifier.of("minecraft", "regeneration"), 10),
            Map.entry(Identifier.of("minecraft", "resistance"), 11),
            Map.entry(Identifier.of("minecraft", "fire_resistance"), 12),
            Map.entry(Identifier.of("minecraft", "water_breathing"), 13),
            Map.entry(Identifier.of("minecraft", "invisibility"), 14),
            Map.entry(Identifier.of("minecraft", "blindness"), 15),
            Map.entry(Identifier.of("minecraft", "night_vision"), 16),
            Map.entry(Identifier.of("minecraft", "hunger"), 17),
            Map.entry(Identifier.of("minecraft", "weakness"), 18),
            Map.entry(Identifier.of("minecraft", "poison"), 19),
            Map.entry(Identifier.of("minecraft", "wither"), 20),
            Map.entry(Identifier.of("minecraft", "health_boost"), 21),
            Map.entry(Identifier.of("minecraft", "absorption"), 22),
            Map.entry(Identifier.of("minecraft", "saturation"), 23),
            Map.entry(Identifier.of("minecraft", "glowing"), 24),
            Map.entry(Identifier.of("minecraft", "levitation"), 25),
            Map.entry(Identifier.of("minecraft", "luck"), 26),
            Map.entry(Identifier.of("minecraft", "unluck"), 27),
            Map.entry(Identifier.of("minecraft", "slow_falling"), 28),
            Map.entry(Identifier.of("minecraft", "conduit_power"), 29),
            Map.entry(Identifier.of("minecraft", "dolphins_grace"), 30),
            Map.entry(Identifier.of("minecraft", "bad_omen"), 31),
            Map.entry(Identifier.of("minecraft", "hero_of_the_village"), 32),
            Map.entry(Identifier.of("minecraft", "darkness"), 33)
    );

    public static NbtString textTag(Text text, World world) {
        var ops = world == null ? JsonOps.INSTANCE : world.getRegistryManager().getOps(JsonOps.INSTANCE);
        var json = TextCodecs.CODEC.encodeStart(ops, text).result().orElse(null);
        if (json == null || json.isJsonPrimitive()) {
            JsonObject literal = new JsonObject();
            literal.addProperty("text", text.getString());
            json = literal;
        }
        return NbtString.of(json.toString());
    }

    /** Recreate section codes only when a pack explicitly looks for them. */
    public static String formattedText(Text text) {
        StringBuilder result = new StringBuilder();
        text.visit((style, part) -> {
            if (part.isEmpty())
                return Optional.empty();
            if (style.getColor() != null) {
                Formatting color = Formatting.byName(style.getColor().getName());
                if (color != null)
                    result.append(color);
            } else if (!result.isEmpty())
                result.append(Formatting.RESET);
            if (style.isObfuscated()) result.append(Formatting.OBFUSCATED);
            if (style.isBold()) result.append(Formatting.BOLD);
            if (style.isStrikethrough()) result.append(Formatting.STRIKETHROUGH);
            if (style.isUnderlined()) result.append(Formatting.UNDERLINE);
            if (style.isItalic()) result.append(Formatting.ITALIC);
            result.append(part);
            return Optional.empty();
        }, Style.EMPTY);
        return result.toString();
    }

    public static NbtCompound readFullStackNbt(ItemStack stack, World world) {
        return world == null ? null : encodeStack(stack, world.getRegistryManager());
    }

    public static NbtCompound encodeStack(ItemStack stack, RegistryWrapper.WrapperLookup registries) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }

        // Registry entries can still belong to the previous server during a transfer.
        NbtElement nbt = ItemStack.CODEC.encodeStart(registries.getOps(NbtOps.INSTANCE), stack)
                .result().orElse(null);
        return nbt instanceof NbtCompound compound ? compound : null;
    }

    private static final Map<Identifier, Integer> ENCHANTMENT_NUMBERS = LEGACY_ENCHANTMENT_IDS.entrySet().stream()
            .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

    public static Integer legacyEnchantmentId(Identifier id) {
        return ENCHANTMENT_NUMBERS.get(id);
    }

    public static String readString(NbtCompound compound, String... keys) {
        if (compound == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            if (compound.contains(key, NbtElement.STRING_TYPE)) {
                return compound.getString(key);
            }
        }
        return null;
    }

    public static String normalizeComponentPath(String raw) {
        if (raw == null) {
            return null;
        }
        String path = raw.replace("\\:", ":").trim();
        if (path.isEmpty()) {
            return path;
        }
        if (path.startsWith("minecraft.")) {
            path = "minecraft:" + path.substring("minecraft.".length());
        }
        String[] parts = path.split("\\.", -1);
        if (parts.length == 0) {
            return path;
        }
        parts[0] = normalizeSegment(parts[0], true);
        for (int i = 1; i < parts.length; i++) {
            parts[i] = normalizeSegment(parts[i], false);
        }
        return String.join(".", parts);
    }

    private static String normalizeSegment(String segment, boolean first) {
        if (segment == null) {
            return null;
        }
        if (segment.startsWith("~")) {
            return "minecraft:" + segment.substring(1);
        }
        if (first && !segment.contains(":")) {
            return "minecraft:" + segment;
        }
        if (!first && segment.contains(":")) {
            return segment;
        }
        return segment;
    }

    public static Optional<Integer> parseIntFlexible(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        try {
            if (trimmed.startsWith("#")) {
                return Optional.of(Integer.parseUnsignedInt(trimmed.substring(1), 16));
            }
            if (trimmed.startsWith("0x") || trimmed.startsWith("0X")) {
                return Optional.of(Integer.parseUnsignedInt(trimmed.substring(2), 16));
            }
            return Optional.of(Integer.parseInt(trimmed));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
