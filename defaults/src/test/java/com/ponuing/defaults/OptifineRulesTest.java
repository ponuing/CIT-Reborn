package com.ponuing.defaults;

import com.ponuing.cit.ActiveCITs;
import com.ponuing.cit.CIT;
import com.ponuing.cit.CITCache;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITContext;
import com.ponuing.cit.CITParsingException;
import com.ponuing.config.CITRebornConfig;
import com.ponuing.defaults.cit.types.TypeEnchantment;
import com.ponuing.defaults.cit.types.TypeEnchantment.MergeMethodIntensity.MergeMethod;
import com.ponuing.defaults.cit.types.TypeItem;
import com.ponuing.pack.PackParser;
import com.ponuing.util.logic.Loops;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.TypedEntityData;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.potion.Potions;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.ResourceManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.profiler.Profilers;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Cross-property behavior of pre-component OptiFine CIT packs. */
class OptifineRulesTest extends CitTestSupport {
    private static boolean applies(ResourceManager resources, String rules, ItemStack stack) throws Exception {
        var rule = PackParser.parseCIT(properties("texture=test\n" + rules), resources);
        return rule.test(new CITContext(stack, null, null));
    }

    private static String selected(ItemStack stack) {
        var context = new CITContext(stack, null, null);
        return TypeItem.CONTAINER.loaded.stream().filter(cit -> cit.test(context))
                .map(cit -> cit.propertiesIdentifier.getPath()).findFirst().orElse(null);
    }

    @Test
    void testStackInvalidation() throws Exception {
        int previous = CITRebornConfig.INSTANCE.cache_ms;
        try (var manager = resources("test.png")) {
            CITRebornConfig.INSTANCE.cache_ms = 60_000;
            var rule = PackParser.parseCIT(properties("items=stone\ntexture=test\nnbt.Flag=1\nstackSize=2"), manager);
            var sample = glint(0, 0);
            var single = new CITCache.Single<TypeEnchantment>(ctx -> rule.test(ctx) ? sample : null);
            var multi = new CITCache.MultiList<TypeEnchantment>(ctx -> rule.test(ctx) ? List.of(sample) : List.of());
            var stack = new ItemStack(Items.STONE, 2);
            var context = new CITContext(stack, null, null);
            assertNull(single.get(context).get());
            assertTrue(multi.get(context).isEmpty());
            var flag = new NbtCompound();
            flag.putBoolean("Flag", true);
            stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(flag));
            assertSame(sample, single.get(context).get());
            assertSame(sample, multi.get(context).getFirst().get());
            assertSame(single.get(context), single.get(context));
            stack.setCount(1);
            assertNull(single.get(context).get());
            assertTrue(multi.get(context).isEmpty());
            stack.setCount(2);
            assertSame(sample, single.get(context).get());
            stack.remove(DataComponentTypes.CUSTOM_DATA);
            assertNull(single.get(context).get());
        } finally {
            CITRebornConfig.INSTANCE.cache_ms = previous;
        }
    }

    @Test
    void testNestedGlobals() throws Exception {
        try (var manager = resources("test.png")) {
            var file = pack.resolve("assets/minecraft/optifine/cit/cit.properties");
            Files.writeString(file, "cap=2\nmethod=layered\nfade=0\nuseGlint=false");
            ActiveCITs.load(manager, Profilers.get());
            assertFalse(ActiveCITs.isActive());
            assertEquals(2, TypeEnchantment.CONTAINER.globalCap);
            assertEquals(MergeMethod.LAYERED, TypeEnchantment.CONTAINER.globalMergeMethod);
            assertEquals(0f, TypeEnchantment.CONTAINER.globalFade);
            assertFalse(TypeEnchantment.CONTAINER.globalUseGlint);
            Files.writeString(file, "items=stone\ntexture=test");
            ActiveCITs.load(manager, Profilers.get());
            assertEquals("optifine/cit/cit.properties", selected(new ItemStack(Items.STONE)));
            assertEquals(Integer.MAX_VALUE, TypeEnchantment.CONTAINER.globalCap);
            assertEquals(MergeMethod.AVERAGE, TypeEnchantment.CONTAINER.globalMergeMethod);
            assertEquals(0.5f, TypeEnchantment.CONTAINER.globalFade);
            assertTrue(TypeEnchantment.CONTAINER.globalUseGlint);
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testGlintLayers() {
        var context = new CITContext(new ItemStack(Items.STONE), null, null);
        var container = new TypeEnchantment.Container();
        var bottom = glint(0, 100);
        var top = glint(1, 10);
        var hidden = glint(1, 1);
        container.loadedLayered.add(List.of(bottom));
        container.loadedLayered.add(List.of(top, hidden));
        assertEquals(List.of(bottom, top), container.getRealTimeCIT(context));
        container.globalCap = 1;
        assertEquals(List.of(top), container.getRealTimeCIT(context));
        container.globalMergeMethod = MergeMethod.LAYERED;
        assertEquals(List.of(top), container.getRealTimeCIT(context));
        container.globalMergeMethod = MergeMethod.CYCLE;
        assertEquals(List.of(bottom, top), container.getRealTimeCIT(context));
        var loop = List.of(Map.entry(bottom, 1f), Map.entry(top, 1f));
        assertEquals(1f, Loops.statelessFadingLoop(loop, 0, 20, 20).get(top));
        assertEquals(0.5f, Loops.statelessFadingLoop(loop, 0.5f, 25, 20).get(bottom));
    }

    private static CIT<TypeEnchantment> glint(int layer, int weight) {
        var type = new TypeEnchantment();
        type.layer = layer;
        return new CIT<>(Identifier.ofVanilla("glint"), "test", type, new CITCondition[0], weight, null);
    }

    @Test
    void testGlintBlending() throws Exception {
        try (var manager = resources("test.png")) {
            String base = "type=enchantment\ntexture=test\n";
            var standard = (TypeEnchantment) PackParser.parseCIT(properties(base), manager).type;
            assertEquals(1f, standard.duration);
            assertEquals(0f, standard.speed);
            assertSame(TypeEnchantment.Blend.getBlend("add"), standard.blend);
            assertEquals(standard.blend, TypeEnchantment.Blend.getBlend("GL_SRC_ALPHA GL_ONE"));
            assertEquals(standard.blend, TypeEnchantment.Blend.getBlend("0x0302 1 0 1"));
            assertNull(TypeEnchantment.Blend.getBlend("replace").function());
            assertThrows(IllegalArgumentException.class, () -> TypeEnchantment.Blend.getBlend("1 0xDEAD"));
            assertThrows(IllegalArgumentException.class, () -> TypeEnchantment.Blend.getBlend("GL_ONE GL_SRC_ALPHA_SATURATE"));
            for (String blend : List.of("alpha", "add", "subtract", "multiply", "dodge", "burn", "screen",
                    "overlay", "replace", "GL_SRC_ALPHA\tGL_ONE", "0x0302 1 0 1")) {
                var rule = PackParser.parseCIT(properties(base +
                        "layer=3\nweight=9\nspeed=-0.25\nrotation=90\nduration=2.5\nuseGlint=true\nblur=false\nblend=" + blend), manager);
                var effect = (TypeEnchantment) rule.type;
                assertEquals(3, effect.layer);
                assertEquals(9, rule.weight);
                assertEquals(-0.25f, effect.speed);
                assertEquals(Math.PI / 2, effect.rotation, 1e-6);
                assertEquals(2.5f, effect.duration);
                assertTrue(effect.useGlint);
                assertFalse(effect.blur);
            }
            for (String invalid : List.of("blur=invalid", "useGlint=1", "rotation=NaN", "speed=Infinity", "blend=oops"))
                assertThrows(CITParsingException.class, () -> PackParser.parseCIT(properties(base + invalid), manager));
        }
    }

    @Test
    void testPotionFallback() throws Exception {
        try (var manager = resources("test.png")) {
            var dir = pack.resolve("assets/minecraft/optifine/cit");
            Files.writeString(dir.resolve("test.properties"), "items=potion\nnbt.display.Name=Special\ntexture=test");
            for (String file : List.of("normal/movespeed", "normal/other", "normal/water", "normal/empty",
                    "splash/harm", "linger/poison", "normal/ignored/subfolder", "invalid/other")) {
                var path = dir.resolve("potion/" + file + ".png");
                Files.createDirectories(path.getParent());
                Files.writeString(path, "");
            }
            ActiveCITs.load(manager, Profilers.get());
            assertEquals(7, TypeItem.CONTAINER.loaded.size());
            var stack = new ItemStack(Items.POTION);
            stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.LONG_SWIFTNESS));
            assertEquals("optifine/cit/potion/normal/movespeed.properties", selected(stack));
            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Special"));
            assertEquals("optifine/cit/test.properties", selected(stack));
            stack.remove(DataComponentTypes.CUSTOM_NAME);
            stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.WATER));
            assertEquals("optifine/cit/potion/normal/water.properties", selected(stack));
            stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.AWKWARD));
            assertEquals("optifine/cit/potion/normal/other.properties", selected(stack));
            assertEquals("optifine/cit/potion/normal/empty.properties", selected(new ItemStack(Items.GLASS_BOTTLE)));
            stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.POISON));
            assertNull(selected(stack));
            var lingering = new ItemStack(Items.LINGERING_POTION);
            lingering.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.POISON));
            assertEquals("optifine/cit/potion/linger/poison.properties", selected(lingering));
            var splash = new ItemStack(Items.SPLASH_POTION);
            splash.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.STRONG_HARMING));
            assertEquals("optifine/cit/potion/splash/harm.properties", selected(splash));
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testDisjointRanges() throws Exception {
        var stack = new ItemStack(Items.STONE, 32);
        assertTrue(matches("stackSize=1 7-10 30-40 60-", stack));
        assertFalse(matches("stackSize=1 7-10 40-50", stack));
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamage(42);
        assertTrue(matches("damage=1 30-33 42 100-", sword));
        assertFalse(matches("damage=1 30-33 43-", sword));
        assertTrue(matches("damage=2%", sword));
        assertTrue(matches("damage=0-5% 90-100%", sword));
        assertFalse(matches("damage=50%-100%", sword));
        assertThrows(CITParsingException.class, () -> matches("damage=10-1", sword));
        assertTrue(matches("hand=main", stack));
        assertFalse(matches("hand=off", stack));
        assertTrue(matches("hand=any", stack));
    }

    @Test
    void testLegacyVariants() throws Exception {
        try (var manager = resources("test.png")) {
            assertTrue(applies(manager, "items=stone\ndamage=1", new ItemStack(Items.GRANITE)));
            assertFalse(applies(manager, "items=stone", new ItemStack(Items.GRANITE)));
            assertFalse(applies(manager, "items=stone\ndamage=1", new ItemStack(Items.STONE)));
            assertTrue(applies(manager, "items=351\ndamage=1", new ItemStack(Items.RED_DYE)));
            assertTrue(applies(manager, "items=dye\ndamage=11", new ItemStack(Items.YELLOW_DYE)));
            assertTrue(applies(manager, "items=fish\ndamage=2", new ItemStack(Items.TROPICAL_FISH)));
            var splash = new ItemStack(Items.SPLASH_POTION);
            splash.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.FIRE_RESISTANCE));
            assertTrue(applies(manager, "items=potion\ndamage=3\ndamageMask=15", splash));
            assertFalse(applies(manager, "items=potion", splash));
        }
    }

    @Test
    void testSpawnEggs() throws Exception {
        try (var manager = resources("test.png")) {
            var zombie = new ItemStack(Items.ZOMBIE_SPAWN_EGG);
            assertTrue(applies(manager, "items=383\ndamage=54", zombie));
            assertFalse(applies(manager, "items=383\ndamage=54", new ItemStack(Items.SKELETON_SPAWN_EGG)));
            assertTrue(applies(manager, "items=spawn_egg\nnbt.EntityTag.id=Zombie", zombie));
            assertTrue(applies(manager, "items=spawn_egg\nnbt.EntityTag.id=minecraft:zombie", zombie));
            assertTrue(applies(manager, "items=383\ndamage=57\nnbt.EntityTag.id=PigZombie",
                    new ItemStack(Items.ZOMBIFIED_PIGLIN_SPAWN_EGG)));
            zombie.set(DataComponentTypes.ENTITY_DATA, TypedEntityData.create(EntityType.CREEPER, new NbtCompound()));
            assertTrue(matches("nbt.EntityTag.id=minecraft:creeper", zombie));
            assertFalse(matches("nbt.EntityTag.id=minecraft:zombie", zombie));
        }
    }

    @Test
    void testWoolAndPotions() throws Exception {
        try (var manager = resources("test.png")) {
            assertTrue(applies(manager, "items=wool\ndamage=14", new ItemStack(Items.RED_WOOL)));
            assertFalse(applies(manager, "items=35\ndamage=14", new ItemStack(Items.WHITE_WOOL)));
            assertTrue(applies(manager, "items=35\ndamage=0 14", new ItemStack(Items.RED_WOOL)));
            var potion = new ItemStack(Items.POTION);
            potion.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.LONG_FIRE_RESISTANCE));
            var splash = new ItemStack(Items.SPLASH_POTION);
            splash.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.FIRE_RESISTANCE));
            assertTrue(applies(manager, "items=373\ndamage=3\ndamageMask=15", potion));
            assertTrue(applies(manager, "items=373\ndamage=3\ndamageMask=15", splash));
            assertFalse(applies(manager, "items=373\ndamage=3\ndamageMask=16399", splash));
            assertTrue(applies(manager, "items=splash_potion\ndamage=16387\ndamageMask=16447", splash));
            assertTrue(applies(manager, "items=potion\ndamage=8259", potion));
            assertFalse(applies(manager, "items=potion\ndamage=3\ndamageMask=127", potion));
        }
    }

    @Test
    void testEnchantmentLevels() throws Exception {
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        var registry = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.ENCHANTMENT);
        var builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
        builder.add(registry.getOrThrow(Enchantments.SHARPNESS), 5);
        builder.add(registry.getOrThrow(Enchantments.UNBREAKING), 3);
        sword.set(DataComponentTypes.ENCHANTMENTS, builder.build());
        assertTrue(matches("enchantmentLevels=8-10", sword));
        assertFalse(matches("enchantmentLevels=5", sword));
        try (var manager = resources("test.png")) {
            String rule = "items=diamond_sword\nenchantments=minecraft:unbreaking fire_aspect\n";
            assertTrue(applies(manager, rule + "enchantmentLevels=1 3-4", sword));
            assertFalse(applies(manager, rule + "enchantmentLevels=5-", sword));
            assertTrue(applies(manager, "items=276\nenchantmentIDs=16\nenchantmentLevels=5", sword));
        }
    }
}
