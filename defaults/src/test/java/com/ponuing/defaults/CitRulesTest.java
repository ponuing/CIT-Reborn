package com.ponuing.defaults;

import com.ponuing.cit.*;
import com.ponuing.config.BrokenPaths;
import com.ponuing.config.CITRebornConfig;
import com.ponuing.defaults.cit.types.TypeArmor;
import com.ponuing.defaults.cit.types.TypeElytra;
import com.ponuing.defaults.cit.types.TypeEnchantment;
import com.ponuing.defaults.cit.types.TypeItem;
import com.ponuing.defaults.compat.LegacyNbtUtils;
import com.ponuing.pack.PackParser;
import net.fabricmc.fabric.impl.client.model.loading.ModelLoadingEventDispatcher;
import net.fabricmc.fabric.impl.client.model.loading.ModelLoadingPluginManager;
import net.minecraft.client.item.ItemAsset;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentModelLoader;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.equipment.EquipmentModel.LayerType;
import net.minecraft.client.render.entity.model.LoadedEntityModels;
import net.minecraft.client.render.item.model.BasicItemModel;
import net.minecraft.client.render.model.*;
import net.minecraft.client.render.model.json.GeneratedItemModel;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.*;
import net.minecraft.client.texture.atlas.AtlasLoader;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.potion.Potions;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resource.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.util.profiler.Profilers;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CitRulesTest extends CitTestSupport {
    @Test
    void testLegacyNames() throws Exception {
        try (var manager = resources("adamantite_ingot.png", "cobalt_layer_1.png", "cobalt_layer_2.png")) {
            var item = PackParser.parseCIT(properties("""
                    type=item
                    items=netherite_ingot
                    texture=adamantite_ingot.png
                    nbt.display.Name=ipattern:*Adamantite Ingot*
                    """), manager);
            assertInstanceOf(TypeItem.class, item.type);
            var ingot = new ItemStack(Items.NETHERITE_INGOT);
            assertFalse(item.test(new CITContext(ingot, null, null)));
            ingot.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Rare ").append("ADAMANTITE INGOT"));
            assertTrue(item.test(new CITContext(ingot, null, null)));

            var armor = PackParser.parseCIT(properties("""
                    type=armor
                    items=minecraft:iron_helmet minecraft:iron_chestplate minecraft:iron_boots minecraft:iron_leggings
                    nbt.display.Name=ipattern:*Cobalt*
                    texture.iron_layer_1=cobalt_layer_1.png
                    texture.iron_layer_2=cobalt_layer_2.png
                    """), manager);
            var type = assertInstanceOf(TypeArmor.class, armor.type);
            var leggings = new ItemStack(Items.IRON_LEGGINGS);
            leggings.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Cobalt Leggings"));
            assertTrue(armor.test(new CITContext(leggings, null, null)));
            assertFalse(armor.test(new CITContext(ingot, null, null)));
            assertEquals(Identifier.ofVanilla("optifine/cit/cobalt_layer_1.png"),
                    type.resolveTexture(LayerType.HUMANOID, Identifier.ofVanilla("iron")));
            assertEquals(Identifier.ofVanilla("optifine/cit/cobalt_layer_2.png"),
                    type.resolveTexture(LayerType.HUMANOID_LEGGINGS, Identifier.ofVanilla("iron")));
        }
    }

    @Test
    void testLeatherOverlay() throws Exception {
        try (var manager = resources("blue.png")) {
            var armor = PackParser.parseCIT(properties("""
                    type=armor
                    items=minecraft:leather_leggings
                    texture.leather_layer_2_overlay=blue.png
                    components.dyed_color.rgb=#334cb2
                    """), manager);
            var type = assertInstanceOf(TypeArmor.class, armor.type);
            var stack = new ItemStack(Items.LEATHER_LEGGINGS);
            assertFalse(armor.test(new CITContext(stack, null, null)));
            for (boolean tooltip : List.of(true, false)) {
                stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(0x334cb2));
                stack.set(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT.with(DataComponentTypes.DYED_COLOR, !tooltip));
                assertTrue(matches("components.dyed_color=#334cb2", stack));
                assertEquals(tooltip, matches("components.dyed_color.show_in_tooltip=true", stack));
                assertEquals(!tooltip, matches("nbt.HideFlags=64", stack));
                assertTrue(armor.test(new CITContext(stack, null, null)));
                assertTrue(matches("component.minecraft\\:dyed_color.rgb=0x334CB2", stack));
                assertTrue(matches("nbt.display.color=#334cb2", stack));
                assertFalse(matches("components.dyed_color.rgb=#334cb3", stack));
            }
            Identifier overlay = Identifier.ofVanilla("leather_overlay");
            assertEquals(Identifier.ofVanilla("optifine/cit/blue.png"), type.resolveTexture(LayerType.HUMANOID_LEGGINGS, overlay));
            assertNull(type.resolveTexture(LayerType.HUMANOID_LEGGINGS, Identifier.ofVanilla("leather")));
            assertNull(type.resolveTexture(LayerType.HUMANOID, overlay));
        }
    }

    @Test
    void testRegistryMismatch() throws Exception {
        var oldRegistry = BuiltinRegistries.createWrapperLookup();
        var newRegistry = BuiltinRegistries.createWrapperLookup();
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        var enchantments = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
        enchantments.add(oldRegistry.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 5);
        sword.set(DataComponentTypes.ENCHANTMENTS, enchantments.build());
        sword.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Cobalt Sword"));
        assertNotNull(LegacyNbtUtils.encodeStack(sword, oldRegistry));
        assertTrue(ItemStack.CODEC.encodeStart(newRegistry.getOps(NbtOps.INSTANCE), sword).isError());
        assertNull(LegacyNbtUtils.encodeStack(sword, newRegistry));
        assertTrue(matches("nbt.display.Name=ipattern:*cobalt*", sword));
        assertTrue(matches("nbt.Enchantments.*.id=minecraft:sharpness", sword));
        assertTrue(matches("nbt.Enchantments.*.lvl=5", sword));
        assertTrue(matches("enchantments=sharpness", sword));
        assertTrue(matches("enchantmentIDs=16", sword));
    }

    @Test
    void testTextureAliases() throws Exception {
        var tool = new ItemStack(Items.IRON_PICKAXE);
        assertTrue(matches("damaged=false", tool));
        tool.setDamage(4);
        assertTrue(matches("damaged=1", tool));
        assertTrue(matches("unbreakable=0", tool));
        tool.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        assertTrue(matches("unbreakable=true", tool));
        var potion = new ItemStack(Items.POTION);
        potion.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Potions.HEALING));
        assertTrue(matches("potion=healing", potion));
        assertTrue(matches("nbt.Potion=regex:minecraft:(healing|water)", potion));
        assertFalse(matches("potion=minecraft:water", potion));
        try (var manager = resources("other.png")) {
            var rule = PackParser.parseCIT(properties("items=potion\ntiles=missing other\npotion=healing"), manager);
            assertTrue(rule.test(new CITContext(potion, null, null)));
        }
    }

    @Test
    void testDataWithoutWorld() throws Exception {
        var stack = new ItemStack(Items.DIAMOND_SWORD);
        stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("First"), Text.literal("Sec").append("ond"))));
        assertTrue(matches("nbt.display.Lore.*=ipattern:*eco*", stack));
        assertTrue(matches("nbt.display.Lore.0=First", stack));
        assertTrue(matches("nbt.display.Lore.count=2", stack));
        assertFalse(matches("nbt.display.Lore.count.extra=2", stack));
        assertTrue(matches("components.lore.*=Second", stack));
        assertTrue(matches("component.lore.1=Second", stack));
        assertTrue(matches("components.lore.count=2", stack));
        assertFalse(matches("components.lore.2=Second", stack));
        var data = new NbtCompound();
        data.putInt("ServerTag", 42);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        assertTrue(matches("nbt.ServerTag=42", stack));
        assertTrue(matches("components.custom_data.ServerTag=42", stack));
    }

    @Test
    void testGlintConfigReset() throws Exception {
        try (var manager = resources()) {
            Files.writeString(pack.resolve("assets/minecraft/optifine/cit.properties"), "cap=2\nuseGlint=false");
            ActiveCITs.load(manager, Profilers.get());
            assertFalse(ActiveCITs.isActive());
            assertEquals(2, TypeEnchantment.CONTAINER.globalCap);
            assertFalse(TypeEnchantment.CONTAINER.globalUseGlint);
            assertFalse(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE).hasGlint());
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
        assertEquals(Integer.MAX_VALUE, TypeEnchantment.CONTAINER.globalCap);
        assertTrue(TypeEnchantment.CONTAINER.globalUseGlint);
        assertTrue(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE).hasGlint());
    }

    @Test
    void testElytraPriority() throws Exception {
        try (var manager = resources("main.png", "fallback.png", "low.png")) {
            Path dir = pack.resolve("assets/minecraft/optifine/cit");
            Files.writeString(dir.resolve("main.properties"),
                    "type=elytra\nweight=5\ncit_fallback=optifine/cit/fallback.properties");
            Files.writeString(dir.resolve("fallback.properties"), "type=elytra\nweight=10");
            Files.writeString(dir.resolve("low.properties"), "type=elytra\nweight=1");
            ActiveCITs.load(manager, Profilers.get());
            var context = new CITContext(new ItemStack(Items.ELYTRA), null, null);
            assertEquals(2, TypeElytra.CONTAINER.loaded.size());
            assertEquals(Identifier.ofVanilla("optifine/cit/main.png"), TypeElytra.CONTAINER.getCIT(context).type.texture);
            Files.writeString(dir.resolve("main.properties"), "type=elytra\ntexture=missing");
            ActiveCITs.load(manager, Profilers.get());
            assertEquals(Identifier.ofVanilla("optifine/cit/fallback.png"), TypeElytra.CONTAINER.getCIT(context).type.texture);
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testWildcardEscapes() throws Exception {
        var stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("A*BCde"));
        assertTrue(matches("nbt.display.Name=ipattern:a\\\\*?c*e", stack));
        assertFalse(matches("nbt.display.Name=pattern:A\\\\?BCde", stack));
        assertTrue(matches("nbt.display.Name=pattern:" + "*".repeat(12_000) + "de", stack));
        assertFalse(matches("nbt.display.Name=pattern:*B*C*x", stack));
        stack.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, WrittenBookContentComponent.DEFAULT.asResolved());
        assertTrue(matches("nbt.resolved=1", stack));
        assertTrue(matches("nbt.resolved=true", stack));
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(List.of(23f), List.of(), List.of(), List.of()));
        assertTrue(matches("nbt.CustomModelData=23", stack));
        assertTrue(matches("components.custom_model_data=23", stack));
        assertFalse(matches("components.custom_model_data=24", stack));
        assertTrue(matches("components.custom_model_data.floats.0=23", stack));
    }

    @Test
    void testPropertyParsing() throws Exception {
        var group = properties("\uFEFFtexture: alpha\\\\\nitems=bow\tcrossbow");
        assertEquals("alpha\\", group.getLastWithoutMetadata("citresewn", "texture").value());
        assertTrue(matches("items=bow\tcrossbow", new ItemStack(Items.CROSSBOW)));
        assertThrows(java.io.IOException.class, () -> properties("type=\\u0g"));
        assertThrows(CITParsingException.class, () -> matches("components.custom_name.=abc", new ItemStack(Items.STICK)));
        assertThrows(CITParsingException.class, () -> matches("items=invalid:name:here", new ItemStack(Items.STICK)));
    }

    @Test
    void testLegacyPaths() throws Exception {
        String path = "optifine/cit/Mixed Folder/Руна.png";
        assertEquals(List.of("optifine", "cit", "Mixed Folder", "Руна.png"), BrokenPaths.legacyCitSegments(path));
        for (String invalid : List.of("other/cit/Sword.png", "optifine/cit/../Sword.png", "optifine/cit/./Sword.png",
                "optifine/cit//Sword.png", "optifine/cit/Dir\\Sword.png", "optifine/cit/C:Name.png",
                "optifine/cit/Bad./Sword.png", "optifine/cit/Bad /Sword.png"))
            assertTrue(BrokenPaths.legacyCitSegments(invalid).isEmpty(), invalid);
        assertNull(Identifier.tryParse(path));
        try (var manager = resources()) {
            var file = pack.resolve("assets/minecraft").resolve(path);
            Files.createDirectories(file.getParent());
            Files.writeString(file, "test");
            Identifier id;
            BrokenPaths.beginReload();
            try {
                BrokenPaths.beginReload();
                BrokenPaths.endReload();
                assertTrue(BrokenPaths.processingBrokenPaths());
                id = Identifier.tryParse(path);
                assertEquals(CITRebornConfig.INSTANCE.broken_paths, id != null);
            } finally {
                BrokenPaths.endReload();
            }
            assertFalse(BrokenPaths.processingBrokenPaths());
            assertNull(Identifier.tryParse(path));
            if (id != null)
                assertTrue(manager.getResource(id).isPresent());
        }
    }

    @Test
    void testQueuedGlints() throws Exception {
        try (var manager = resources("test.png")) {
            Files.writeString(pack.resolve("assets/minecraft/optifine/cit/test.properties"),
                    "type=enchantment\nitems=golden_sword\nenchantments=sharpness\nspeed=1");
            ActiveCITs.load(manager, Profilers.get());
            var registry = BuiltinRegistries.createWrapperLookup().getOrThrow(RegistryKeys.ENCHANTMENT);
            var plain = new ItemStack(Items.GOLDEN_SWORD);
            var full = plain.copy();
            full.addEnchantment(registry.getOrThrow(Enchantments.SHARPNESS), 1);
            var half = full.copy();
            half.addEnchantment(registry.getOrThrow(Enchantments.UNBREAKING), 1);

            var keys = new ArrayList<Object>();
            var layers = new ArrayList<RenderLayer>();
            var glints = TypeEnchantment.CONTAINER;
            for (var stack : List.of(plain, full, half, full)) {
                var state = new KeyedItemRenderState();
                glints.withContext(new CITContext(stack, null, null), () -> {
                    glints.markGlint(state);
                    if (glints.shouldApply())
                        TypeEnchantment.GlintRenderLayer.GLINT.submit(layers::add);
                });
                assertFalse(glints.shouldApply());
                assertEquals(stack != plain, state.isAnimated());
                keys.add(state.getModelKey());
            }
            assertNotEquals(keys.get(0), keys.get(1));
            assertNotEquals(keys.get(1), keys.get(2));
            assertEquals(keys.get(1), keys.get(3));
            assertEquals(3, layers.size());
            assertNotSame(layers.get(0), layers.get(1));
            assertSame(layers.get(0), layers.get(2));
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testInvalidGlobals() throws Exception {
        var settings = TypeEnchantment.CONTAINER;
        var value = properties("cap=-1\nfade=NaN\nuseGlint=maybe\nrotation=90");
        for (String key : List.of("cap", "fade", "useGlint"))
            assertThrows(Exception.class, () -> settings.globalProperty(key, value.getLastWithoutMetadata("citresewn", key)));
        assertEquals(Integer.MAX_VALUE, settings.globalCap);
        assertEquals(0.5f, settings.globalFade);
        assertTrue(settings.globalUseGlint);
        try (var manager = resources("test.png")) {
            var enchantment = PackParser.parseCIT(properties("type=enchantment\nrotation=90"), manager);
            var type = assertInstanceOf(TypeEnchantment.class, enchantment.type);
            assertEquals(Math.PI / 2, type.rotation, 1e-6);
            for (var layer : TypeEnchantment.GlintRenderLayer.values())
                assertNotNull(layer.build(type, enchantment.propertiesIdentifier));
        }
    }

    @Test
    void testRendererMixins() throws Exception {
        for (Class<?> target : List.of(EquipmentRenderer.class, BasicItemModel.Unbaked.class,
                net.minecraft.client.render.item.model.SpecialItemModel.Unbaked.class,
                net.minecraft.client.item.ItemModelManager.class, OrderedRenderCommandQueueImpl.class,
                net.minecraft.client.render.entity.feature.ElytraFeatureRenderer.class, BakedModelManager.class,
                ReloadableResourceManagerImpl.class, DirectoryResourcePack.class, net.minecraft.client.gui.screen.ChatScreen.class,
                net.minecraft.client.texture.atlas.AtlasLoader.class))
            Class.forName(target.getName(), false, target.getClassLoader());
        assertInstanceOf(TypeItem.CITCacheItem.class, new ItemStack(Items.BOW));
    }

    @Test
    void testMissingOverlay() throws Exception {
        try (var manager = resources("base.png")) {
            String rules = "type=armor\nitems=leather_chestplate\ntexture.leather_layer_1_overlay=missing.png\n";
            var armor = PackParser.parseCIT(properties(rules + "texture.leather_layer_1=base"), manager);
            var type = assertInstanceOf(TypeArmor.class, armor.type);
            assertNotNull(type.resolveTexture(LayerType.HUMANOID, Identifier.ofVanilla("leather")));
            assertNull(type.resolveTexture(LayerType.HUMANOID, Identifier.ofVanilla("leather_overlay")));
            assertThrows(CITParsingException.class, () -> PackParser.parseCIT(properties(rules), manager));
        }
    }

    @Test
    void testArmorCache() throws Exception {
        try (var manager = resources("blue.png", "new.png")) {
            Path rule = pack.resolve("assets/minecraft/optifine/cit/test.properties");
            String rules = """
                    type=armor
                    items=leather_leggings
                    components.dyed_color.rgb=#334cb2
                    texture.leather_layer_2_overlay=blue.png
                    """;
            Files.writeString(rule, rules);
            ActiveCITs.load(manager, Profilers.get());
            try {
                var layer = new EquipmentModel.Layer(Identifier.ofVanilla("leather_overlay"));
                var layerType = LayerType.HUMANOID_LEGGINGS;
                var equipment = new EquipmentModel(Map.of(layerType, List.of(layer)));
                var renderer = new EquipmentRenderer(new EquipmentModelLoader() {
                    public EquipmentModel get(RegistryKey<EquipmentAsset> key) { return equipment; }
                }, null);
                var model = new Model<Object>(new ModelPart(List.of(), Map.of()), RenderLayer::getArmorCutoutNoCull) {};
                var plain = new ItemStack(Items.LEATHER_LEGGINGS);
                var blue = plain.copy();
                blue.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(0x334cb2));
                List<RenderLayer> draws = new ArrayList<>();
                var queue = new OrderedRenderCommandQueueImpl() {
                    final BatchingRenderCommandQueue batch = new BatchingRenderCommandQueue(this) {
                        @Override
                        public <S> void submitModel(Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer,
                                                    int light, int overlay, int color, Sprite sprite, int outline,
                                                    ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
                            draws.add(layer);
                        }
                    };

                    @Override
                    public BatchingRenderCommandQueue getBatchingQueue(int order) { return batch; }
                };
                for (var stack : List.of(plain, blue, plain, blue))
                    renderer.render(layerType, EquipmentAssetKeys.LEATHER, model, null, stack, new MatrixStack(), queue, 0, 0);
                var vanilla = RenderLayer.getArmorCutoutNoCull(layer.getFullTextureId(layerType));
                var custom = RenderLayer.getArmorCutoutNoCull(Identifier.ofVanilla("optifine/cit/blue.png"));
                assertEquals(List.of(vanilla, custom, vanilla, custom), draws);

                Files.writeString(rule, rules.replace("blue.png", "new.png"));
                ActiveCITs.load(manager, Profilers.get());
                renderer.render(layerType, EquipmentAssetKeys.LEATHER, model, null, blue, new MatrixStack(), queue, 0, 0);
                assertSame(RenderLayer.getArmorCutoutNoCull(Identifier.ofVanilla("optifine/cit/new.png")), draws.getLast());
            } finally {
                ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
            }
        }
    }

    @Test
    void testTextureLookup() throws Exception {
        try (var manager = resources("gem.png")) {
            var dir = Files.createDirectories(pack.resolve("assets/minecraft/textures/item"));
            Files.writeString(dir.resolve("diamond.png"), "");
            Identifier rule = Identifier.ofVanilla("optifine/cit/test.properties");
            assertEquals(Identifier.ofVanilla("textures/item/diamond.png"),
                    CITType.resolveAsset(rule, "minecraft:items/Diamond", "textures", ".png", manager));
            assertEquals(Identifier.ofVanilla("optifine/cit/gem.png"),
                    CITType.resolveAsset(rule, "~/cit/gem", "textures", ".png", manager));
            assertEquals(Identifier.ofVanilla("optifine/cit/gem.png"),
                    CITType.resolveAsset(rule, "../cit/gem", "textures", ".png", manager));
            assertNull(CITType.resolveAsset(rule, "../../../gem", "textures", ".png", manager));
        }
    }

    @Test
    void testExternalSprites() throws Exception {
        try (var manager = resources()) {
            var root = pack.resolve("assets/minecraft");
            var dir = root.resolve("optifine/cit");
            Files.writeString(dir.resolve("stick.properties"), "items=stick\ntexture=mytextures/excalibur.png");
            Files.writeString(dir.resolve("paper.properties"), "items=paper\nmodel=./child");
            Files.writeString(dir.resolve("child.json"), "{\"parent\":\"./parent\"}");
            Files.writeString(dir.resolve("parent.json"), """
                    {"parent":"item/generated","textures":{"layer0":"~/icons/icon.png"}}
                    """);
            var icons = Files.createDirectories(root.resolve("optifine/icons"));
            var custom = Files.createDirectories(root.resolve("mytextures"));
            try (var image = new NativeImage(16, 32, true)) {
                image.setColorArgb(0, 0, 0xff334cb2);
                image.setColorArgb(0, 16, 0xff112233);
                image.writeTo(custom.resolve("excalibur.png"));
                image.writeTo(icons.resolve("icon.png"));
            }
            Files.writeString(custom.resolve("excalibur.png.mcmeta"), "{\"animation\":{\"frametime\":2}}");
            ActiveCITs.load(manager, Profilers.get());
            var sources = AtlasLoader.of(manager, Identifier.ofVanilla("blocks")).loadSources(manager);
            assertEquals(3, sources.size());
            var opener = SpriteOpener.create(Set.of(AnimationResourceMetadata.SERIALIZER));
            var ids = new ArrayList<Identifier>();
            for (var source : sources.subList(1, sources.size())) {
                try (var sprite = source.apply(opener)) {
                    assertNotNull(sprite);
                    ids.add(sprite.getId());
                    if (sprite.getId().getPath().equals("mytextures/excalibur")) {
                        assertEquals(16, sprite.getHeight());
                        assertEquals(2, sprite.getDistinctFrameCount().count());
                    }
                }
            }
            assertTrue(ids.contains(Identifier.ofVanilla("mytextures/excalibur")));
            assertTrue(ids.contains(Identifier.ofVanilla("optifine/icons/icon")));
        } finally {
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testNestedSprites() throws Exception {
        try (var manager = resources()) {
            var dir = Files.createDirectories(pack.resolve("assets/minecraft/optifine/cit/tools"));
            try (var image = new NativeImage(16, 16, true)) {
                image.setColorArgb(0, 0, 0xff334cb2);
                image.writeTo(dir.resolve("pickaxe.png"));
            }
            var sources = AtlasLoader.of(manager, Identifier.ofVanilla("blocks")).loadSources(manager);
            assertEquals(2, sources.size()); // missing sprite and the CIT
            try (var sprite = sources.getLast().apply(SpriteOpener.create(Set.of()))) {
                assertNotNull(sprite);
                assertEquals(Identifier.ofVanilla("optifine/cit/tools/pickaxe"), sprite.getId());
                assertEquals(16, sprite.getWidth());
            }
        }
    }

    @Test
    void testTextureFallback() throws Exception {
        try (var manager = resources()) {
            var dir = pack.resolve("assets/minecraft/optifine/cit");
            for (String folder : List.of("single", "multiple")) {
                var location = Files.createDirectories(dir.resolve(folder));
                Files.writeString(location.resolve("book.properties"), "items=book\nmodel=./book");
                Files.writeString(location.resolve("book.json"), """
                        {"parent":"item/generated", "textures":{"layer0":"./note","particle":"./missing"}}
                        """);
                Files.writeString(location.resolve("notes.png"), "");
                if (folder.equals("multiple"))
                    Files.writeString(location.resolve("other.png"), "");
                Files.writeString(location.resolve("faces.properties"), "items=paper\nmodel=./faces");
                Files.writeString(location.resolve("faces.json"), """
                        {"textures":{"layer0":"./notes"%s},
                         "elements":[{"from":[0,0,0],"to":[16,16,16],"faces":{"south":{"texture":"#missing"}}}]}
                        """.formatted(folder.equals("multiple") ? ",\"layer1\":\"./other\"" : ""));
            }
            var models = collect(manager, Map.of()).collectModels();
            var one = models.get(Identifier.of("citreborn", "minecraft/optifine/cit/single/book.properties/base"));
            var single = one.getTextures();
            assertEquals(Identifier.ofVanilla("optifine/cit/single/notes"), single.get("layer0").getTextureId());
            assertEquals(single.get("layer0"), single.get("particle"));
            var many = models.get(Identifier.of("citreborn", "minecraft/optifine/cit/multiple/book.properties/base"));
            var ambiguous = many.getTextures();
            assertEquals(Identifier.ofVanilla("./note"), ambiguous.get("layer0").getTextureId());
            var oneFace = models.get(Identifier.of("citreborn", "minecraft/optifine/cit/single/faces.properties/base"));
            var manyFaces = models.get(Identifier.of("citreborn", "minecraft/optifine/cit/multiple/faces.properties/base"));
            assertEquals(single.get("layer0"), oneFace.getTextures().get("missing"));
            assertNull(manyFaces.getTextures().get("missing"));
        } finally {
            ModelLoadingEventDispatcher.CURRENT.remove();
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    private ReferencedModelsCollector collect(ResourceManager manager, Map<Identifier, UnbakedModel> extra) throws Exception {
        var plugins = ModelLoadingPluginManager.preparePlugins(new ResourceReloader.Store(manager), Runnable::run).join();
        var dispatcher = new ModelLoadingEventDispatcher(plugins);
        ModelLoadingEventDispatcher.CURRENT.set(dispatcher);
        Map<Identifier, UnbakedModel> vanilla = new HashMap<>(extra);
        vanilla.put(Identifier.ofVanilla("item/generated"),
                JsonUnbakedModel.deserialize(new StringReader("{\"parent\":\"builtin/generated\"}")));
        var collector = new ReferencedModelsCollector(TypeItem.CONTAINER.withModels(vanilla), MissingModel.create());
        collector.addSpecialModel(GeneratedItemModel.GENERATED, new GeneratedItemModel());
        dispatcher.getExtraModels().values().forEach(collector::resolve);
        return collector;
    }

    @Test
    void testEggLayers() throws Exception {
        try (var manager = resources("shell.png", "spots.png")) {
            var dir = pack.resolve("assets/minecraft/optifine/cit");
            Files.writeString(dir.resolve("overlay.properties"), """
                    items=cow_spawn_egg zombie_spawn_egg
                    texture.spawn_egg_overlay=spots
                    """);
            Files.writeString(dir.resolve("both.properties"), """
                    items=cow_spawn_egg
                    texture.spawn_egg=shell
                    texture.spawn_egg_overlay=spots
                    """);
            Files.writeString(dir.resolve("custom.properties"), "items=cow_spawn_egg\nmodel=./old");
            Files.writeString(dir.resolve("old.json"), """
                    {"parent":"minecraft:item/template_spawn_egg","textures":{"layer0":"./shell","layer1":"./spots"}}
                    """);
            var vanilla = Files.createDirectories(pack.resolve("assets/minecraft/models/item"));
            for (String egg : List.of("cow_spawn_egg", "zombie_spawn_egg"))
                Files.writeString(vanilla.resolve(egg + ".json"), """
                        {"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/%s"}}
                        """.formatted(egg));

            var models = collect(manager, Map.of()).collectModels();
            String prefix = "minecraft/optifine/cit/";
            var spots = Identifier.ofVanilla("optifine/cit/spots");
            for (String egg : List.of("cow_spawn_egg", "zombie_spawn_egg")) {
                var id = Identifier.of("citreborn", prefix + "overlay.properties/variant/minecraft/item/" + egg);
                var layers = models.get(id).getTextures();
                assertEquals(Identifier.ofVanilla("item/" + egg), layers.get("layer0").getTextureId());
                assertEquals(spots, layers.get("layer1").getTextureId());
            }
            for (String id : List.of("both.properties/variant/minecraft/item/cow_spawn_egg", "custom.properties/base")) {
                var model = models.get(Identifier.of("citreborn", prefix + id));
                assertEquals(Identifier.ofVanilla("optifine/cit/shell"), model.getTextures().get("layer0").getTextureId());
                assertEquals(spots, model.getTextures().get("layer1").getTextureId());
                assertEquals(Identifier.ofVanilla("item/generated"), model.getModel().parent());
            }
        } finally {
            ModelLoadingEventDispatcher.CURRENT.remove();
            ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
        }
    }

    @Test
    void testModelVariants() throws Exception {
        try (var manager = resources("base.png", "drawn.png", "other.png")) {
            Path dir = pack.resolve("assets/minecraft/optifine/cit");
            Files.writeString(dir.resolve("bow.properties"), """
                    items=bow
                    texture=base
                    texture.bow_pulling_0=drawn
                    """);
            Files.writeString(dir.resolve("custom.properties"), """
                    items=netherite_ingot
                    model=./child
                    texture.layer0=./other
                    """);
            Files.writeString(dir.resolve("invalid.properties"), "items=netherite_ingot\nweight=100\nmodel=./broken");
            Files.writeString(dir.resolve("broken.json"), "{");
            Files.writeString(dir.resolve("child.json"), """
                    {"parent":"./parent", "textures":{"layer0":"./base","alias":"#layer0"}}
                    """);
            Files.writeString(dir.resolve("parent.json"), """
                    {"parent":"item/generated","textures":{"layer1":"./drawn"}}
                    """);
            try {
                var drawnId = Identifier.ofVanilla("item/bow_pulling_0");
                var collector = collect(manager, Map.of(drawnId, JsonUnbakedModel.deserialize(new StringReader("""
                        {"parent":"item/generated","textures":{"layer0":"item/bow_pulling_0"}}
                        """))));
                var vanillaDrawn = new BasicItemModel.Unbaked(drawnId, List.of());
                collector.resolve(vanillaDrawn);
                var models = collector.collectModels();
                var custom = models.get(Identifier.of("citreborn", "minecraft/optifine/cit/custom.properties/base"));
                assertNotNull(custom);
                var layers = custom.getTextures();
                assertEquals(Identifier.ofVanilla("optifine/cit/other"), layers.get("layer0").getTextureId());
                assertEquals(layers.get("layer0"), layers.get("alias"));
                assertEquals(Identifier.ofVanilla("optifine/cit/drawn"), layers.get("layer1").getTextureId());

                var itemId = Identifier.ofVanilla("bow");
                var baker = new ModelBaker(LoadedEntityModels.EMPTY, null, null, Map.of(),
                        Map.of(itemId, new ItemAsset(vanillaDrawn, ItemAsset.Properties.DEFAULT)), models, collector.getMissingModel());
                try (var image = new SpriteContents(Identifier.ofVanilla("test"), new SpriteDimensions(1, 1),
                        new NativeImage(1, 1, true))) {
                    Identifier atlas = Identifier.ofVanilla("test_atlas");
                    Sprite sprite = new Sprite(atlas, image, 1, 1, 0, 0) {};
                    Sprite replacement = new Sprite(atlas, image, 1, 1, 0, 0) {};
                    var baked = baker.bake(new ErrorCollectingSpriteGetter() {
                        public Sprite get(SpriteIdentifier id, SimpleModel name) {
                            return id.getTextureId().getPath().equals("optifine/cit/drawn") ? replacement : sprite;
                        }
                        public Sprite getMissing(String id, SimpleModel name) { return sprite; }
                    }, Runnable::run).join();
                    var context = new CITContext(new ItemStack(Items.BOW), null, null);
                    TypeItem bow = TypeItem.CONTAINER.getCIT(context, 0).type;
                    var base = bow.selectVariant(Identifier.ofVanilla("item/bow"), List.of(), null);
                    var drawn = bow.selectVariant(drawnId, List.of(), null);
                    assertNotNull(base);
                    assertNotNull(drawn);
                    assertNotSame(base, drawn);
                    assertSame(base, bow.selectVariant(Identifier.ofVanilla("item/bow_pulling_1"), List.of(), null));
                    assertNull(bow.getItemModel());
                    ItemRenderState state = new ItemRenderState();
                    baked.itemStackModels().get(itemId).update(state, context.stack, null,
                            ItemDisplayContext.GUI, null, null, 0);
                    assertSame(replacement, state.getParticleSprite(net.minecraft.util.math.random.Random.create()));
                    var ingot = new CITContext(new ItemStack(Items.NETHERITE_INGOT), null, null);
                    var selected = TypeItem.CONTAINER.getCIT(ingot, 0);
                    assertEquals(Identifier.ofVanilla("optifine/cit/custom.properties"), selected.propertiesIdentifier);
                    assertNotNull(selected.type.getItemModel());
                }
            } finally {
                ModelLoadingEventDispatcher.CURRENT.remove();
                ActiveCITs.load(ResourceManager.Empty.INSTANCE, Profilers.get());
            }
        }
    }
}
