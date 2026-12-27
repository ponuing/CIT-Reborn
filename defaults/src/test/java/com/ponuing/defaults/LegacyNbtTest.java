package com.ponuing.defaults;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.CITParsingException;
import com.ponuing.pack.PackParser;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BannerPatterns;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.*;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.TypedEntityData;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.potion.Potions;
import net.minecraft.predicate.BlockPredicate;
import net.minecraft.predicate.StatePredicate;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.state.property.Properties;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LegacyNbtTest extends CitTestSupport {
    @Test
    void testShieldPatterns() throws Exception {
        var shield = new ItemStack(Items.SHIELD);
        var patterns = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.BANNER_PATTERN);
        shield.set(DataComponentTypes.BASE_COLOR, DyeColor.BLACK);
        shield.set(DataComponentTypes.BANNER_PATTERNS, new BannerPatternsComponent.Builder()
                .add(patterns.getOrThrow(BannerPatterns.CROSS), DyeColor.RED)
                .add(patterns.getOrThrow(BannerPatterns.CIRCLE), DyeColor.YELLOW).build());
        assertTrue(matches("nbt.BlockEntityTag.Base=15", shield));
        assertTrue(matches("nbt.BlockEntityTag.Patterns.count=2", shield));
        assertTrue(matches("nbt.BlockEntityTag.Patterns.0.Pattern=cr", shield));
        assertTrue(matches("nbt.BlockEntityTag.Patterns.*.Color=14", shield));
        assertTrue(matches("nbt.BlockEntityTag.Patterns.1.Pattern=mc", shield));
        assertFalse(matches("nbt.BlockEntityTag.Patterns.1.Color=14", shield));
    }

    @Test
    void testAdventureBlocks() throws Exception {
        var stack = new ItemStack(Items.STONE);
        var destroy = BlockPredicate.Builder.create().blocks(Registries.BLOCK, Blocks.DIRT, Blocks.GRASS_BLOCK).build();
        var place = BlockPredicate.Builder.create().blocks(Registries.BLOCK, Blocks.OAK_LOG)
                .state(StatePredicate.Builder.create().exactMatch(Properties.AXIS, "x")).build();
        stack.set(DataComponentTypes.CAN_BREAK, new BlockPredicatesComponent(List.of(destroy)));
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.CAN_BREAK, true));
        stack.set(DataComponentTypes.CAN_PLACE_ON, new BlockPredicatesComponent(List.of(place)));
        assertTrue(matches("nbt.CanDestroy.count=2", stack));
        assertTrue(matches("nbt.CanDestroy.*=minecraft:grass_block", stack));
        assertTrue(matches("nbt.CanPlaceOn.0=minecraft:oak_log[axis=x]", stack));
        assertFalse(matches("nbt.CanPlaceOn.0=minecraft:oak_log[axis=z]", stack));
        assertTrue(matches("nbt.HideFlags=8", stack));
        assertTrue(matches("components.can_break.predicates.count=1", stack));
        assertTrue(matches("components.can_break.predicates.0.blocks.*=minecraft:grass_block", stack));
        assertTrue(matches("components.can_place_on.predicates.*.state.axis=x", stack));
        assertTrue(matches("components.can_place_on.state.axis=x", stack));
        assertFalse(matches("components.can_place_on.predicates.1.state.axis=x", stack));
        stack.set(DataComponentTypes.CAN_BREAK, new BlockPredicatesComponent(List.of(destroy, place)));
        assertTrue(matches("components.can_break.1.state.axis=x", stack));
        assertTrue(matches("components.can_break.predicates.1.state.axis=x", stack));
        assertTrue(matches("components.can_break.predicates.count=2", stack));
    }

    @Test
    void testWildcardGrouping() throws Exception {
        try (var manager = resources("box.png")) {
            var rule = PackParser.parseCIT(properties("""
                    items=shulker_box
                    texture=box
                    nbt.BlockEntityTag.Items.*.id=minecraft:emerald
                    nbt.BlockEntityTag.Items.*.Count=7
                    """), manager);
            var box = new ItemStack(Items.SHULKER_BOX);
            var emerald = new ItemStack(Items.EMERALD, 2);
            box.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(emerald, new ItemStack(Items.APPLE, 7))));
            assertFalse(rule.test(new CITContext(box, null, null)));
            box.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(new ItemStack(Items.EMERALD, 7))));
            assertTrue(rule.test(new CITContext(box, null, null)));
        }
    }

    @Test
    void testServerNames() throws Exception {
        var stack = new ItemStack(Items.DIAMOND);
        assertFalse(matches("nbt.display.Name=exists:true", stack));
        stack.set(DataComponentTypes.ITEM_NAME, Text.literal("Server gem"));
        assertTrue(matches("nbt.display.Name=Server gem", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Renamed gem"));
        assertFalse(matches("nbt.display.Name=Server gem", stack));
        assertTrue(matches("nbt.display.Name=Renamed gem", stack));
    }

    @Test
    void testNumericIds() throws Exception {
        assertTrue(matches("items=276", new ItemStack(Items.DIAMOND_SWORD)));
        assertTrue(matches("matchItems=310 311 312 313", new ItemStack(Items.DIAMOND_LEGGINGS)));
        assertFalse(matches("items=276", new ItemStack(Items.IRON_SWORD)));
        assertThrows(CITParsingException.class, () -> matches("items=999999", new ItemStack(Items.STICK)));
        var enchantments = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.ENCHANTMENT);
        var builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
        builder.add(enchantments.getOrThrow(Enchantments.LOYALTY), 3);
        var trident = new ItemStack(Items.TRIDENT);
        trident.set(DataComponentTypes.ENCHANTMENTS, builder.build());
        assertTrue(matches("enchantmentIDs=65", trident));
        assertTrue(matches("nbt.ench.*.id=65", trident));
        assertFalse(matches("enchantmentIDs=66", trident));
    }

    @Test
    void testSweepingAlias() throws Exception {
        var enchantments = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.ENCHANTMENT);
        var builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
        builder.add(enchantments.getOrThrow(Enchantments.SWEEPING_EDGE), 2);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponentTypes.ENCHANTMENTS, builder.build());
        assertTrue(matches("enchantments=sweeping", sword));
        assertTrue(matches("enchantmentIDs=minecraft:sweeping", sword));
        assertTrue(matches("enchantmentIDs=22", sword));
        assertTrue(matches("nbt.Enchantments.*.id=minecraft:sweeping", sword));
        assertTrue(matches("nbt.Enchantments.0.id=minecraft:sweeping_edge", sword));
        assertFalse(matches("nbt.Enchantments.*.id=!minecraft:sweeping", sword));
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponentTypes.STORED_ENCHANTMENTS, builder.build());
        assertTrue(matches("nbt.StoredEnchantments.*.id=pattern:*:sweeping", book));
        assertTrue(matches("nbt.StoredEnchantments.0.id=22", book));
        book.set(DataComponentTypes.CUSTOM_NAME, Text.literal("minecraft:sweeping_edge"));
        assertFalse(matches("nbt.display.Name=minecraft:sweeping", book));
    }

    @Test
    void testEnchantments() throws Exception {
        var enchantments = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.ENCHANTMENT);
        var builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
        builder.add(enchantments.getOrThrow(Enchantments.SHARPNESS), 5);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        assertTrue(matches("nbt.Enchantments=exists:false", sword));
        sword.set(DataComponentTypes.ENCHANTMENTS, builder.build());
        sword.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        sword.set(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT
                .with(DataComponentTypes.ENCHANTMENTS, true).with(DataComponentTypes.UNBREAKABLE, true));
        sword.set(DataComponentTypes.REPAIR_COST, 7);
        sword.setDamage(42);
        assertTrue(matches("nbt.Enchantments.*.id=minecraft:sharpness", sword));
        assertTrue(matches("components.enchantments.levels.~sharpness=5", sword));
        assertTrue(matches("components.enchantments.~sharpness=5", sword));
        assertFalse(matches("components.enchantments.~mending=5", sword));
        assertTrue(matches("components.enchantments.show_in_tooltip=false", sword));
        assertTrue(matches("components.tooltip_display.hidden_components.*=minecraft:unbreakable", sword));
        assertFalse(matches("component.enchantments.levels.~mending=5", sword));
        assertTrue(matches("nbt.Enchantments.0.lvl=5s", sword));
        assertTrue(matches("nbt.ench.0.id=16", sword));
        assertTrue(matches("nbt.tag.Enchantments.*.lvl=range:4-6", sword));
        assertTrue(matches("nbt.Unbreakable=1b", sword));
        assertTrue(matches("nbt.RepairCost=7", sword));
        assertTrue(matches("nbt.HideFlags=5", sword));
        assertTrue(matches("nbt.Damage=42", sword));
        assertFalse(matches("nbt.StoredEnchantments.*.id=minecraft:sharpness", sword));
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponentTypes.STORED_ENCHANTMENTS, builder.build());
        assertTrue(matches("nbt.StoredEnchantments.*.id=minecraft:sharpness", book));
        assertTrue(matches("nbt.StoredEnchantments.*.id=16s", book));
        assertTrue(matches("nbt.StoredEnchantments.0.id=16", book));
        assertFalse(matches("nbt.StoredEnchantments.0.id=17", book));
        assertTrue(matches("nbt.StoredEnchantments.0.lvl=5", book));
        assertFalse(matches("nbt.Enchantments.*.id=minecraft:sharpness", book));
    }

    @Test
    void testTooltipFlags() throws Exception {
        var stack = new ItemStack(Items.POTION);
        assertTrue(matches("nbt.HideFlags=exists:false", stack));
        assertFalse(matches("components.hide_tooltip=exists:true", stack));
        var tooltip = TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.POTION_CONTENTS, true);
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, tooltip);
        assertTrue(matches("nbt.HideFlags=32", stack));
        assertTrue(matches("components.hide_additional_tooltip=exists:true", stack));
        assertFalse(matches("components.hide_tooltip=exists:true", stack));

        for (var type : List.of(DataComponentTypes.ENCHANTMENTS, DataComponentTypes.ATTRIBUTE_MODIFIERS,
                DataComponentTypes.UNBREAKABLE, DataComponentTypes.CAN_BREAK, DataComponentTypes.CAN_PLACE_ON,
                DataComponentTypes.DYED_COLOR, DataComponentTypes.TRIM))
            tooltip = tooltip.with(type, true);
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, tooltip);
        assertTrue(matches("nbt.HideFlags=255", stack));
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, new TooltipDisplayComponent(true, new LinkedHashSet<>()));
        assertTrue(matches("components.hide_tooltip=exists:true", stack));
        assertTrue(matches("components.tooltip_display.hide_tooltip=true", stack));
        assertTrue(matches("components.hide_additional_tooltip=exists:false", stack));
        assertTrue(matches("nbt.HideFlags=exists:false", stack));
    }

    @Test
    void testAttributes() throws Exception {
        var tool = new ItemStack(Items.DIAMOND_SWORD);
        assertTrue(matches("nbt.AttributeModifiers=exists:false", tool));
        var modifier = new EntityAttributeModifier(Identifier.ofVanilla("test"), 4.5, EntityAttributeModifier.Operation.ADD_VALUE);
        tool.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.ATTACK_DAMAGE, modifier, AttributeModifierSlot.MAINHAND).build());
        assertTrue(matches("nbt.AttributeModifiers.*.AttributeName=minecraft:generic.attack_damage", tool));
        assertTrue(matches("nbt.AttributeModifiers.0.Slot=mainhand", tool));
        assertTrue(matches("nbt.AttributeModifiers.*.Amount=4.5", tool));
        assertTrue(matches("nbt.AttributeModifiers.*.Operation=0", tool));
        assertTrue(matches("components.attribute_modifiers.0.amount=4.5", tool));
        assertTrue(matches("components.attribute_modifiers.modifiers.0.amount=4.5", tool));
    }

    @Test
    void testPotionsAndPages() throws Exception {
        var potion = new ItemStack(Items.POTION);
        potion.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(
                Optional.of(Potions.INVISIBILITY), Optional.of(0x334cb2),
                List.of(new StatusEffectInstance(StatusEffects.WITHER, 60, 2)), Optional.empty()));
        assertTrue(matches("nbt.Potion=regex:minecraft:(invisibility|long_invisibility)", potion));
        assertTrue(matches("nbt.CustomPotionColor=#334cb2", potion));
        assertTrue(matches("nbt.CustomPotionEffects.0.Id=20", potion));
        assertTrue(matches("nbt.CustomPotionEffects.*.Amplifier=2", potion));
        assertTrue(matches("nbt.custom_potion_effects.*.id=minecraft:wither", potion));
        assertTrue(matches("nbt.CustomPotionEffects.0.Duration=60", potion));
        var book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(
                RawFilteredPair.of("Letter"), "Alex", 1, List.of(RawFilteredPair.of(Text.literal("Dear reader"))), true));
        assertTrue(matches("nbt.pages.0=ipattern:dear*", book));
        assertTrue(matches("nbt.pages.count=1", book));
        assertTrue(matches("nbt.title=Letter", book));
        assertTrue(matches("nbt.author=Alex", book));
        assertTrue(matches("nbt.generation=1", book));
        assertTrue(matches("nbt.resolved=1", book));
        var draft = new ItemStack(Items.WRITABLE_BOOK);
        draft.set(DataComponentTypes.WRITABLE_BOOK_CONTENT, new WritableBookContentComponent(List.of(RawFilteredPair.of("Draft"))));
        assertTrue(matches("nbt.pages.*=Draft", draft));
        assertFalse(matches("nbt.resolved=exists:true", draft));
    }

    @Test
    void testNestedItems() throws Exception {
        var box = new ItemStack(Items.SHULKER_BOX);
        var gem = new ItemStack(Items.EMERALD, 7);
        gem.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Crystal"));
        var data = new NbtCompound();
        data.putInt("ServerId", 83);
        gem.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        box.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(ItemStack.EMPTY, gem)));
        assertTrue(matches("nbt.BlockEntityTag.Items.*.id=minecraft:emerald", box));
        assertTrue(matches("nbt.BlockEntityTag.Items.*.Slot=1", box));
        assertTrue(matches("nbt.BlockEntityTag.Items.*.Count=7", box));
        assertTrue(matches("nbt.BlockEntityTag.Items.*.tag.display.Name=Crystal", box));
        assertTrue(matches("nbt.BlockEntityTag.Items.*.tag.ServerId=83", box));
        assertFalse(matches("nbt.BlockEntityTag.Items.*.tag.ServerId=82", box));
        assertFalse(gem.get(DataComponentTypes.CUSTOM_DATA).copyNbt().contains("display"));
        var bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponentTypes.BUNDLE_CONTENTS, new BundleContentsComponent(List.of(gem)));
        assertTrue(matches("nbt.Items.0.tag.display.Name=Crystal", bundle));
    }

    @Test
    void testBooksAndStew() throws Exception {
        var book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(
                new RawFilteredPair<>("Original", Optional.of("Filtered")), "Alex", 0,
                List.of(RawFilteredPair.of(Text.literal("First")),
                        new RawFilteredPair<>(Text.literal("Second"), Optional.of(Text.literal("Edited")))), true));
        assertTrue(matches("nbt.title=Original", book));
        assertTrue(matches("nbt.filtered_title=Filtered", book));
        assertTrue(matches("nbt.filtered_pages.1=Edited", book));
        assertTrue(matches("nbt.filtered_pages.0=exists:false", book));
        assertFalse(matches("nbt.pages.1=Edited", book));
        var stew = new ItemStack(Items.SUSPICIOUS_STEW);
        stew.set(DataComponentTypes.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffectsComponent(List.of(
                new SuspiciousStewEffectsComponent.StewEffect(StatusEffects.NIGHT_VISION, 100))));
        assertTrue(matches("nbt.Effects.*.EffectId=16", stew));
        assertTrue(matches("nbt.Effects.*.EffectDuration=100", stew));
        assertTrue(matches("nbt.effects.0.id=minecraft:night_vision", stew));
        assertFalse(matches("nbt.effects.0.duration=99", stew));
    }

    @Test
    void testSignText() throws Exception {
        var sign = new ItemStack(Items.OAK_SIGN);
        var block = new NbtCompound();
        var front = new NbtCompound();
        var lines = new NbtList();
        lines.add(NbtString.of("{\"text\":\"Entrance\"}"));
        lines.add(NbtString.of("{\"text\":\"Line 2\"}"));
        var styled = new NbtCompound();
        styled.putString("text", "Exit");
        styled.putString("color", "red");
        lines.add(styled);
        front.put("messages", lines);
        front.putString("color", "blue");
        front.putBoolean("has_glowing_text", true);
        block.put("front_text", front);
        sign.set(DataComponentTypes.BLOCK_ENTITY_DATA, TypedEntityData.create(BlockEntityType.SIGN, block));
        assertTrue(matches("nbt.BlockEntityTag.id=minecraft:sign", sign));
        assertTrue(matches("nbt.BlockEntityTag.Text1=Entrance", sign));
        assertTrue(matches("nbt.BlockEntityTag.Text2=raw:pattern:*Line 2*", sign));
        assertTrue(matches("nbt.BlockEntityTag.Text3=Exit", sign));
        assertTrue(matches("nbt.BlockEntityTag.Text3=raw:pattern:*\"color\":\"red\"*", sign));
        assertTrue(matches("nbt.BlockEntityTag.Color=blue", sign));
        assertTrue(matches("nbt.BlockEntityTag.GlowingText=1", sign));
        assertFalse(matches("nbt.BlockEntityTag.Text2=Entrance", sign));
        assertEquals(block, sign.get(DataComponentTypes.BLOCK_ENTITY_DATA).copyNbtWithoutId());
    }

    @Test
    void testMapHiveAndStick() throws Exception {
        var map = new ItemStack(Items.FILLED_MAP);
        var mark = new MapDecorationsComponent.Decoration(MapDecorationTypes.RED_MARKER, 3.5, 6, 90);
        map.set(DataComponentTypes.MAP_DECORATIONS, new MapDecorationsComponent(Map.of("treasure", mark)));
        assertTrue(matches("nbt.Decorations.0.id=treasure", map));
        assertTrue(matches("nbt.Decorations.0.type=2", map));
        assertTrue(matches("nbt.Decorations.0.x=3.5", map));
        assertTrue(matches("nbt.Decorations.0.rot=90", map));
        var hive = new ItemStack(Items.BEEHIVE);
        var entity = new NbtCompound();
        hive.set(DataComponentTypes.BEES, new BeesComponent(List.of(new BeehiveBlockEntity.BeeData(TypedEntityData.create(EntityType.BEE, entity), 10, 40))));
        assertTrue(matches("nbt.BlockEntityTag.Bees.0.EntityData.id=minecraft:bee", hive));
        assertTrue(matches("nbt.BlockEntityTag.Bees.*.TicksInHive=10", hive));
        assertTrue(matches("nbt.BlockEntityTag.bees.*.min_ticks_in_hive=40", hive));
        assertFalse(matches("nbt.BlockEntityTag.Bees.count=2", hive));
        var debug = new ItemStack(Items.DEBUG_STICK);
        debug.set(DataComponentTypes.DEBUG_STICK_STATE, new DebugStickStateComponent(
                Map.of(Registries.BLOCK.getEntry(Blocks.OAK_LOG), Properties.AXIS)));
        assertTrue(matches("nbt.DebugProperty.minecraft:oak_log=axis", debug));
    }

    @Test
    void testDynamicProfile() throws Exception {
        var head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponentTypes.PROFILE, ProfileComponent.ofDynamic("Alex"));
        assertTrue(matches("nbt.SkullOwner=Alex", head));
        assertFalse(matches("nbt.SkullOwner.Id=exists:true", head));
        head.set(DataComponentTypes.PROFILE, ProfileComponent.ofDynamic(new UUID(0, 2)));
        assertTrue(matches("nbt.SkullOwner.Id=00000000-0000-0000-0000-000000000002", head));
        assertFalse(matches("nbt.SkullOwner.Name=exists:true", head));
    }

    @Test
    void testProfileAndFireworks() throws Exception {
        var head = new ItemStack(Items.PLAYER_HEAD);
        var textures = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", "local-test-value")));
        head.set(DataComponentTypes.PROFILE, ProfileComponent.ofStatic(new GameProfile(new UUID(0, 1), "Alex", textures)));
        assertTrue(matches("nbt.SkullOwner.Name=Alex", head));
        assertTrue(matches("nbt.SkullOwner=Alex", head));
        assertFalse(matches("nbt.SkullOwner=Steve", head));
        assertTrue(matches("nbt.SkullOwner.Id=00000000-0000-0000-0000-000000000001", head));
        assertTrue(matches("nbt.SkullOwner.Id.3=1", head));
        assertTrue(matches("nbt.SkullOwner.Properties.textures.0.Value=local-test-value", head));
        var rocket = new ItemStack(Items.FIREWORK_ROCKET);
        var star = new FireworkExplosionComponent(FireworkExplosionComponent.Type.STAR, IntList.of(0x112233), IntList.of(), true, false);
        rocket.set(DataComponentTypes.FIREWORKS, new FireworksComponent(2, List.of(star)));
        assertTrue(matches("nbt.Fireworks.Explosions.0.Colors.0=#112233", rocket));
        assertTrue(matches("nbt.Fireworks.Explosions.*.Trail=true", rocket));
        var bow = new ItemStack(Items.CROSSBOW);
        bow.set(DataComponentTypes.CHARGED_PROJECTILES, ChargedProjectilesComponent.of(rocket));
        assertTrue(matches("nbt.Charged=1", bow));
        assertTrue(matches("nbt.ChargedProjectiles.0.tag.Fireworks.Flight=2", bow));
    }

    @Test
    void testMixedConditions() throws Exception {
        try (var manager = resources("letter.png")) {
            var rule = PackParser.parseCIT(properties("""
                    matchItems=written_book
                    texture=letter
                    nbt.display.Name=iregex:(Письмо|Letter).*
                    nbt.resolved=1
                    component.custom_data.Seal=red
                    """), manager);
            var stack = new ItemStack(Items.WRITTEN_BOOK);
            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Письмо с печатью"));
            stack.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, WrittenBookContentComponent.DEFAULT.asResolved());
            assertFalse(rule.test(new CITContext(stack, null, null)));
            var data = new NbtCompound();
            data.putString("Seal", "red");
            stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
            assertTrue(rule.test(new CITContext(stack, null, null)));
            stack.set(DataComponentTypes.WRITTEN_BOOK_CONTENT,
                    new WrittenBookContentComponent(RawFilteredPair.of("Letter"), "Alex", 0, List.of(), false));
            assertFalse(rule.test(new CITContext(stack, null, null)));
        }
    }

    @Test
    void testNegationAndExists() throws Exception {
        var stack = new ItemStack(Items.BOOK);
        assertTrue(matches("nbt.display.Name=exists:false", stack));
        assertTrue(matches("nbt.display.Lore.count=exists:false", stack));
        assertTrue(matches("nbt.Count=1b", stack));
        assertTrue(matches("nbt.display.Name=!pattern:*", stack));
        assertFalse(matches("nbt.display.Name=!exists:false", stack));
        assertTrue(matches("component.custom_name=exists:false", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Journal"));
        stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("One"), Text.literal("Two"))));
        assertTrue(matches("nbt.display.Name=exists:true", stack));
        assertFalse(matches("nbt.display.Name=!Journal", stack));
        assertTrue(matches("nbt.display.Lore.*=!ipattern:*three*", stack));
        assertFalse(matches("nbt.display.Lore.*=!ipattern:*one*", stack));
        assertFalse(matches("components.lore.*=!Two", stack));
        assertTrue(matches("nbt.display.Lore.2=exists:false", stack));
        assertThrows(CITParsingException.class, () -> matches("nbt.display.Name=exists:maybe", stack));
    }

    @Test
    void testRangesAndArrays() throws Exception {
        var stack = new ItemStack(Items.PAPER);
        var data = new NbtCompound();
        var values = new NbtCompound();
        values.putInt("Age", -7);
        values.putString("Rank", "9");
        values.putIntArray("Colors", new int[]{0x551122, 0x334cb2});
        data.put("ExtraAttributes", values);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        assertTrue(matches("nbt.ExtraAttributes.Age=range:(-25) (-10)-10 15 17", stack));
        assertFalse(matches("nbt.ExtraAttributes.Age=range:(-10)-(-8) 1-3", stack));
        assertTrue(matches("nbt.ExtraAttributes.Rank=range:1 5 7-9 12-15", stack));
        assertTrue(matches("components.custom_data.ExtraAttributes.Rank=range:9-", stack));
        assertTrue(matches("nbt.ExtraAttributes.Colors.*=#334cb2", stack));
        assertTrue(matches("nbt.ExtraAttributes.Colors.count=2", stack));
        assertFalse(matches("nbt.ExtraAttributes.Colors.3=exists:true", stack));
        assertTrue(matches("nbt.ExtraAttributes=raw:pattern:*Age:-7*", stack));
        assertThrows(CITParsingException.class, () -> matches("nbt.value=range:1--3", stack));
        assertThrows(CITParsingException.class, () -> matches("nbt.value=range:9-1", stack));
    }

    @Test
    void testArrayPaths() throws Exception {
        var stack = new ItemStack(Items.PAPER);
        var data = new NbtCompound();
        data.putByteArray("bytes", new byte[]{1, 7});
        data.putIntArray("ints", new int[]{1, 7});
        data.putLongArray("longs", new long[]{1L, 7L});
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        for (String key : List.of("bytes", "ints", "longs")) {
            assertTrue(matches("nbt." + key + ".1=7", stack));
            assertTrue(matches("nbt." + key + ".count=2", stack));
            assertTrue(matches("nbt." + key + ".*=range:6-8", stack));
            assertFalse(matches("nbt." + key + ".2=exists:true", stack));
            assertFalse(matches("nbt." + key + ".-1=exists:true", stack));
        }
        assertTrue(matches("nbt.ints=[I;1,7]", stack));
        assertFalse(matches("nbt.ints=[I;1,7]extra", stack));
    }

    @Test
    void testNumericTypes() throws Exception {
        var stack = new ItemStack(Items.STICK);
        var data = new NbtCompound();
        data.putByte("Byte", (byte) -9);
        data.putShort("Short", (short) 312);
        data.putInt("Color", 0xff99cc);
        data.putLong("Long", 9_007_199_254_740_993L);
        data.putFloat("Float", 1.25f);
        data.putDouble("Double", 2.125d);
        data.putString("Serial", "0007");
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        for (String check : List.of("Byte=-9", "Byte=-9b", "Short=312", "Short=312s", "Color=#ff99cc",
                "Color=0xFF99CC", "Long=9007199254740993", "Long=9007199254740993L",
                "Float=1.25", "Float=1.25f", "Double=2.125", "Double=2.125d", "Serial=0007"))
            assertTrue(matches("nbt." + check, stack), check);
        for (String invalid : List.of("Byte=247", "Short=312s junk", "Color=#ff99cd", "Long=9007199254740992",
                "Float=1.2", "Double=2.12", "Double=range:2-3", "Serial=7"))
            assertFalse(matches("nbt." + invalid, stack), invalid);
    }

    @Test
    void testPropertyEscapes() throws Exception {
        var stack = new ItemStack(Items.STONE);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Letter to Herobrine"));
        assertTrue(matches("nbt.display.Name = Letter to Hero\\\n    brine", stack));
        assertTrue(matches("nbt.display.Name: ipattern:Letter to *", stack));
        assertTrue(matches("nbt.display.Name\tiregex:letter (from|to) .*", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(" Key=7 "));
        assertTrue(matches("nbt.display.Name: \\ Key=7\\ ", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("#Potion"));
        assertTrue(matches("nbt.display.Name=\\\n   #Potion", stack));
        assertTrue(matches("components.minecraft:custom_name = #Potion", stack));
    }

    @Test
    void testRawWildcards() throws Exception {
        var stack = new ItemStack(Items.PAPER);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("123"));
        assertTrue(matches("nbt.display.Name=regex:\\\\d+", stack));
        assertFalse(matches("nbt.display.Name=regex:\\d+", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("\\"));
        assertTrue(matches("nbt.display.Name=regex:" + "\\".repeat(4), stack));
        assertTrue(matches("nbt.display.Name=pattern:" + "\\".repeat(4), stack));
        var custom = new NbtCompound();
        var branch = new NbtCompound();
        branch.putString("Name", "Гранат");
        custom.put("first", branch);
        custom.putString("other", "no");
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(custom));
        assertTrue(matches("nbt.*.Name=ipattern:гра?ат", stack));
        assertTrue(matches("nbt.first=raw:iregex:.*гранат.*", stack));
        assertFalse(matches("nbt.first=!raw:pattern:*Name*", stack));
        assertTrue(matches("nbt.*.Name=!regex:.*missing.*", stack));
        assertThrows(CITParsingException.class, () -> matches("nbt.*.Name=regex:[", stack));
    }

    @Test
    void testStyledNames() throws Exception {
        var stack = new ItemStack(Items.DIAMOND_AXE);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Chopper"));
        assertTrue(matches("nbt.display.Name=raw:'{\"text\":\"Chopper\"}'", stack));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Chopper").formatted(Formatting.DARK_RED, Formatting.ITALIC));
        assertTrue(matches("nbt.display.Name=Chopper", stack));
        assertTrue(matches("nbt.display.Name=\\u00a74\\u00a7oChopper", stack));
        assertTrue(matches("nbt.display.Name=raw:pattern:*\"color\":\"dark_red\"*", stack));
        assertFalse(matches("nbt.display.Name=raw:pattern:*\"color\":\"blue\"*", stack));
    }
}
