package com.ponuing.defaults.cit.conditions;

import com.mojang.brigadier.StringReader;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.nbt.*;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import com.ponuing.api.CITConditionContainer;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.CITParsingException;
import com.ponuing.defaults.compat.LegacyItemTag;
import com.ponuing.defaults.compat.LegacyNbtUtils;
import com.ponuing.defaults.compat.LegacySpawnEggs;
import net.minecraft.registry.Registries;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class ConditionNBT extends CITCondition {
    public static final CITConditionContainer<ConditionNBT> CONTAINER = new CITConditionContainer<>(ConditionNBT.class, ConditionNBT::new,
            "nbt");

    protected String[] path;
    private boolean negate, raw, existence, formatted, enchantmentId, storedId, entityId;
    private List<Interval> intervals;
    private int wildcard = -1;
    private List<ConditionNBT> siblings;

    private record Interval(int min, int max) {
        private static final String BOUND = "(\\d+|\\(-?\\d+\\))";
        private static final Pattern SYNTAX = Pattern.compile(BOUND + "?(?:-" + BOUND + "?)?");

        static Interval parse(String token) {
            var match = SYNTAX.matcher(token);
            if (!match.matches() || match.group(1) == null && match.group(2) == null)
                throw new IllegalArgumentException("Invalid range");
            int min = match.group(1) == null ? Integer.MIN_VALUE : bound(match.group(1));
            int max = match.group(2) != null ? bound(match.group(2)) : token.endsWith("-") ? Integer.MAX_VALUE : min;
            if (min > max)
                throw new IllegalArgumentException("Reversed range");
            return new Interval(min, max);
        }

        private static int bound(String number) {
            return Integer.parseInt(number.startsWith("(") ? number.substring(1, number.length() - 1) : number);
        }
    }

    protected StringMatcher matchString = null;
    protected NbtInt matchInteger = null;
    protected NbtByte matchByte = null;
    protected NbtFloat matchFloat = null;
    protected NbtDouble matchDouble = null;
    protected NbtLong matchLong = null;
    protected NbtShort matchShort = null;
    protected NbtElement matchElement = null;

    @Override
    public void load(PropertyKey key, PropertyValue value, PropertyGroup properties) throws CITParsingException {
        if (value.keyMetadata() == null || value.keyMetadata().isEmpty())
            throw new CITParsingException("Missing nbt path", properties, value.position());

        String[] nbtPath = value.keyMetadata().split("\\.", -1);
        for (String s : nbtPath)
            if (s.isEmpty())
                throw new CITParsingException("Path segment cannot be empty", properties, value.position());

        loadNbtCondition(value, properties, nbtPath, value.value());
        if (path[path.length - 1].equals("id")) {
            entityId = path.length >= 2 && path[path.length - 2].equals("EntityTag");
            storedId = path.length >= 3 && path[path.length - 3].equals("StoredEnchantments");
            enchantmentId = storedId || path.length >= 3 && path[path.length - 3].equals("Enchantments");
        }
    }

    public void loadNbtCondition(PropertyValue value, PropertyGroup properties, String[] path, String nbtValue) throws CITParsingException {
        this.path = path;
        wildcard = Arrays.asList(path).indexOf("*");
        if (nbtValue.startsWith("!")) {
            negate = true;
            nbtValue = nbtValue.substring(1).stripLeading();
        }
        if (nbtValue.startsWith("raw:")) {
            raw = true;
            nbtValue = nbtValue.substring(4);
        }
        if (nbtValue.startsWith("exists:")) {
            existence = true;
            switch (nbtValue.substring(7).trim().toLowerCase(Locale.ROOT)) {
                case "true" -> { }
                case "false" -> negate = !negate;
                default -> throw new CITParsingException("Expected exists:true or exists:false", properties, value.position());
            }
            return;
        }
        if (nbtValue.startsWith("range:")) {
            intervals = new ArrayList<>();
            try {
                for (String token : nbtValue.substring(6).trim().split("\\s+"))
                    intervals.add(Interval.parse(token));
            } catch (IllegalArgumentException e) {
                throw new CITParsingException("Invalid NBT range", properties, value.position(), e);
            }
            return;
        }
        formatted = nbtValue.indexOf('§') >= 0;

        try {
            if (nbtValue.startsWith("regex:"))
                matchString = new StringMatcher.RegexMatcher(nbtValue.substring(6));
            else if (nbtValue.startsWith("iregex:"))
                matchString = new StringMatcher.IRegexMatcher(nbtValue.substring(7));
            else if (nbtValue.startsWith("pattern:"))
                matchString = new StringMatcher.PatternMatcher(nbtValue.substring(8));
            else if (nbtValue.startsWith("ipattern:"))
                matchString = new StringMatcher.IPatternMatcher(nbtValue.substring(9));
            else
                matchString = new StringMatcher.DirectMatcher(nbtValue);
        } catch (PatternSyntaxException e) {
            throw new CITParsingException("Malformatted regex expression", properties, value.position(), e);
        }
        if (!(matchString instanceof StringMatcher.DirectMatcher) || raw)
            return;
        matchInteger = LegacyNbtUtils.parseIntFlexible(nbtValue).map(NbtInt::of).orElse(null);
        try {
            matchByte = NbtByte.of(Byte.parseByte(nbtValue));
        } catch (Exception ignored) { }
        try {
            matchFloat = NbtFloat.of(Float.parseFloat(nbtValue));
        } catch (Exception ignored) { }
        try {
            matchDouble = NbtDouble.of(Double.parseDouble(nbtValue));
        } catch (Exception ignored) { }
        try {
            matchLong = NbtLong.of(Long.parseLong(nbtValue));
        } catch (Exception ignored) { }
        try {
            matchShort = NbtShort.of(Short.parseShort(nbtValue));
        } catch (Exception ignored) { }
        try {
            var input = new StringReader(nbtValue);
            var parsed = new StringNbtReader(input).parseElement();
            input.skipWhitespace();
            if (!input.canRead())
                matchElement = parsed;
        } catch (Exception ignored) { }
    }

    @Override
    public boolean test(CITContext context) {
        return finish(matchesLegacy(context));
    }

    // Negation applies to the whole search.
    boolean finish(boolean matched) {
        return matched != negate;
    }

    boolean canGroup() {
        return !negate && wildcard > 0 && wildcard + 1 < path.length;
    }

    /** Match sibling fields on the same list entry. */
    boolean group(ConditionNBT sibling) {
        if (!sibling.canGroup() || wildcard != sibling.wildcard || raw != sibling.raw
                || !Arrays.equals(path, 0, wildcard, sibling.path, 0, wildcard))
            return false;
        if (siblings == null)
            siblings = new ArrayList<>();
        siblings.add(sibling);
        return true;
    }

    private boolean matchesLegacy(CITContext context) {
        // Check names and lore without building the full tag.
        if (path.length == 2 && path[0].equals("display") && path[1].equals("Name")) {
            Text name = LegacyItemTag.customName(context.stack);
            return (name != null && testString(null, name, context)) || testCustomData(context);
        }
        if (path.length == 3 && path[0].equals("display") && path[1].equals("Lore")) {
            var lore = context.stack.get(DataComponentTypes.LORE);
            return (lore != null && !lore.lines().isEmpty() && testLore(lore, path[2], context)) || testCustomData(context);
        }
        if (!raw && path[0].equals("SkullOwner")) {
            var owner = context.stack.get(DataComponentTypes.PROFILE);
            if (owner != null) {
                if (path.length == 1 && owner.name().filter(name -> testString(name, null, context)).isPresent())
                    return true;
                if (path.length == 2 && path[1].equals("Id")
                        && owner.id().filter(id -> testString(id.toString(), null, context)).isPresent())
                    return true;
            }
        }
        if (path.length == 1) {
            switch (path[0]) {
                case "Potion" -> {
                    var potion = ConditionPotion.potionId(context);
                    return (potion != null && testString(potion.toString(), null, context)) || testCustomData(context);
                }
                case "id" -> {
                    var id = Registries.ITEM.getId(context.stack.getItem());
                    return testString(id.toString(), null, context) || testCustomData(context);
                }
                case "Count" -> {
                    return testValue(NbtByte.of((byte) context.stack.getCount()), context) || testCustomData(context);
                }
                case "count" -> {
                    return testValue(NbtInt.of(context.stack.getCount()), context) || testCustomData(context);
                }
            }
        }
        if (path[0].equals("components") && testPath(LegacyNbtUtils.readFullStackNbt(context.stack, context.world), 0, context))
            return true;

        var tag = LegacyItemTag.get(context, raw);
        if (testPath(tag, 0, context))
            return true;
        if (path[0].equals("tag") && !tag.isEmpty() && testPath(tag, 1, context))
            return true;
        return testPath(tag.get("tag"), 0, context);
    }

    boolean testLore(LoreComponent lore, String key, CITContext context) {
        var lines = lore.lines();
        if (key.equals("count"))
            return testValue(NbtInt.of(lines.size()), context);
        if (key.equals("*")) {
            for (Text line : lines)
                if (testString(null, line, context))
                    return true;
            return false;
        }
        try {
            int index = Integer.parseInt(key);
            return index >= 0 && index < lines.size() && testString(null, lines.get(index), context);
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean testCustomData(CITContext context) {
        var tag = LegacyItemTag.customData(context);
        if (tag == null)
            return false;
        return testPath(tag, 0, context) || testPath(tag.get("tag"), 0, context);
    }

    private boolean testEntry(NbtElement entry, int index, CITContext context) {
        if (!testPath(entry, index + 1, context))
            return false;
        if (siblings != null && index == wildcard)
            for (var sibling : siblings)
                if (!sibling.testPath(entry, index + 1, context))
                    return false;
        return true;
    }

    public boolean testPath(NbtElement element, int pathIndex, CITContext context) {
        if (element == null)
            return false;

        if (pathIndex >= path.length)
            return testValue(element, context);

        final String path = this.path[pathIndex];
        if (path.equals("*")) {
            if (element instanceof NbtCompound compound) {
                for (String key : compound.getKeys())
                    if (testEntry(compound.get(key), pathIndex, context))
                        return true;
            } else if (element instanceof AbstractNbtList<?> list) {
                for (NbtElement subElement : list)
                    if (testEntry(subElement, pathIndex, context))
                        return true;
            }
        } else {
            if (element instanceof NbtCompound compound)
                return testPath(compound.get(path), pathIndex + 1, context);
            else if (element instanceof AbstractNbtList<?> list) {
                if (path.equals("count"))
                    return testPath(NbtInt.of(list.size()), pathIndex + 1, context);

                try {
                    return testPath(list.get(Integer.parseInt(path)), pathIndex + 1, context);
                } catch (NumberFormatException | IndexOutOfBoundsException ignored) { }
            }
        }

        return false;
    }

    public boolean testValue(NbtElement element, CITContext context) {
        if (element == null)
            return false;
        if (existence)
            return true;
        if (enchantmentId && element instanceof NbtString string) {
            Identifier id = Identifier.tryParse(string.asString());
            if (LegacyNbtUtils.SWEEPING_EDGE.equals(id) && testString(LegacyNbtUtils.SWEEPING.toString(), null, context))
                return true;
            // StoredEnchantments kept its name when IDs changed from shorts to strings.
            if (storedId && id != null) {
                Integer number = LegacyNbtUtils.legacyEnchantmentId(id);
                if (number != null && testValue(NbtShort.of(number.shortValue()), context))
                    return true;
            }
        }
        if (entityId && element instanceof NbtString string) {
            String name = LegacySpawnEggs.oldName(string.asString());
            if (name != null && testString(name, null, context))
                return true;
        }
        if (intervals != null)
            return element instanceof AbstractNbtNumber number ? inRange(number.doubleValue())
                    : element instanceof NbtString string && LegacyNbtUtils.parseIntFlexible(string.asString()).filter(this::inRange).isPresent();
        if (raw)
            return matchString.matches(element.toString());
        try {
            if (element instanceof NbtString nbtString)
                return testString(nbtString.asString(), null, context);
            else if (element instanceof NbtInt nbtInt && matchInteger != null)
                return nbtInt.equals(matchInteger);
            else if (element instanceof NbtByte nbtByte && matchByte != null)
                return nbtByte.equals(matchByte);
            else if (element instanceof NbtFloat nbtFloat && matchFloat != null)
                return nbtFloat.equals(matchFloat);
            else if (element instanceof NbtDouble nbtDouble && matchDouble != null)
                return nbtDouble.equals(matchDouble);
            else if (element instanceof NbtLong nbtLong && matchLong != null)
                return nbtLong.equals(matchLong);
            else if (element instanceof NbtShort nbtShort && matchShort != null)
                return nbtShort.equals(matchShort);
            else if ((element instanceof NbtCompound || element instanceof AbstractNbtList<?>) && matchElement != null)
                return NbtHelper.matches(matchElement, element, true);

            if (element instanceof AbstractNbtNumber nbtNumber)
                return matchString instanceof StringMatcher.DirectMatcher
                        ? nbtNumber.equals(matchElement)
                        : matchString.matches(String.valueOf(nbtNumber.numberValue()));
        } catch (Exception ignored) { }
        return false;
    }

    private boolean inRange(double number) {
        if (number != Math.rint(number))
            return false;
        for (Interval interval : intervals)
            if (number >= interval.min && number <= interval.max)
                return true;
        return false;
    }

    public boolean testString(String element, Text elementText, CITContext context) {
        if (existence)
            return element != null || elementText != null;
        if (intervals != null)
            return LegacyNbtUtils.parseIntFlexible(element == null ? elementText.getString() : element).filter(this::inRange).isPresent();
        if (raw)
            return matchString.matches((element == null ? LegacyNbtUtils.textTag(elementText, context.world)
                    : NbtString.of(element)).toString());
        if (element != null) {
            if (matchString.matches(element))
                return true;

            if (elementText == null && !element.isEmpty() && "{[\"".indexOf(element.charAt(0)) >= 0) {
                try {
                    var ops = context.world == null ? JsonOps.INSTANCE : context.world.getRegistryManager().getOps(JsonOps.INSTANCE);
                    elementText = TextCodecs.CODEC.parse(ops, JsonParser.parseString(element)).result().orElse(null);
                } catch (com.google.gson.JsonParseException ignored) { }
            }
        }

        if (elementText == null)
            return false;

        String plain = elementText.getString();
        if (matchString.matches(plain))
            return true;
        if (formatted)
            return matchString.matches(LegacyNbtUtils.formattedText(elementText));
        return plain.indexOf('§') >= 0 && matchString.matches(Formatting.strip(plain));
    }

    protected static abstract class StringMatcher {
        public abstract boolean matches(String value);

        public static class DirectMatcher extends StringMatcher {
            protected final String pattern;

            public DirectMatcher(String pattern) {
                this.pattern = pattern;
            }

            @Override
            public boolean matches(String value) {
                return pattern.equals(value);
            }
        }

        public static class RegexMatcher extends StringMatcher {
            protected final Pattern pattern;

            public RegexMatcher(String pattern) {
                this(Pattern.compile(pattern));
            }

            protected RegexMatcher(Pattern pattern) {
                this.pattern = pattern;
            }

            @Override
            public boolean matches(String value) {
                return this.pattern.matcher(value).matches();
            }
        }

        public static class PatternMatcher extends StringMatcher {
            protected final String pattern;

            public PatternMatcher(String pattern) {
                this.pattern = pattern;
            }

            @Override
            public boolean matches(String value) {
                return matchesPattern(value, this.pattern, 0, value.length(), 0, pattern.length());
            }

            /**
             * Author: Paul "prupe" Rupe<br>
             * Taken and modified from MCPatcher under public domain licensing.<br>
             * https://bitbucket.org/prupe/mcpatcher/src/1aa45839b2cd029143809edfa60ec59e5ef75f80/newcode/src/com/prupe/mcpatcher/mal/nbt/NBTRule.java#lines-269:301
             */
            protected boolean matchesPattern(String value, String pattern, int curV, int maxV, int curG, int maxG) {
                // Backtrack to the last '*' without recursion.
                int retryPattern = -1, retryValue = -1;
                while (curV < maxV) {
                    if (curG < maxG) {
                        char g = pattern.charAt(curG++);
                        if (g == '*') {
                            retryPattern = curG;
                            retryValue = curV;
                            continue;
                        }
                        boolean any = g == '?';
                        if (g == '\\' && curG < maxG)
                            g = pattern.charAt(curG++);
                        if (any || charsEqual(g, value.charAt(curV))) {
                            curV++;
                            continue;
                        }
                    }
                    if (retryPattern < 0)
                        return false;
                    curG = retryPattern;
                    curV = ++retryValue;
                }
                while (curG < maxG && pattern.charAt(curG) == '*')
                    curG++;
                return curG == maxG;
            }

            protected boolean charsEqual(char p, char v) {
                return p == v;
            }
        }

        public static class IRegexMatcher extends RegexMatcher {
            public IRegexMatcher(String pattern) {
                super(Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
            }
        }

        public static class IPatternMatcher extends PatternMatcher {
            public IPatternMatcher(String pattern) {
                super(pattern.toLowerCase(Locale.ROOT));
            }

            @Override
            protected boolean charsEqual(char p, char v) {
                return p == v || p == Character.toLowerCase(v);
            }
        }
    }
}
