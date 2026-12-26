package com.ponuing.defaults;

import com.ponuing.CITReborn;
import com.ponuing.cit.*;
import com.ponuing.pack.format.PropertyGroup;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagGroupLoader;
import net.minecraft.resource.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

abstract class CitTestSupport {
    private static boolean initialized;
    @TempDir Path pack;

    @BeforeAll
    static synchronized void bootstrap() {
        if (initialized)
            return;
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        // Headless tests skip client registry setup.
        ((net.minecraft.registry.SimpleRegistry<?>) Registries.ITEM).resetTagEntries();
        Registries.ITEM.freeze();
        Registries.ITEM.startTagReload(new TagGroupLoader.RegistryTags<>(RegistryKeys.ITEM,
                Map.of(ItemTags.DYEABLE, List.of(Registries.ITEM.getEntry(Items.LEATHER_LEGGINGS))))).apply();
        CITReborn.INSTANCE.onInitializeClient();
        initialized = true;
    }

    static PropertyGroup properties(String rules) throws Exception {
        return PropertyGroup.tryParseGroup("test", Identifier.ofVanilla("optifine/cit/test.properties"),
                new ByteArrayInputStream(rules.getBytes(StandardCharsets.UTF_8)));
    }

    static boolean matches(String rule, ItemStack stack) throws Exception {
        PropertyGroup group = properties(rule);
        var entry = group.properties.entrySet().iterator().next();
        var condition = CITRegistry.parseCondition(entry.getKey(), entry.getValue().iterator().next(), group);
        return condition.test(new CITContext(stack, null, null));
    }

    LifecycledResourceManagerImpl resources(String... files) throws Exception {
        Path dir = Files.createDirectories(pack.resolve("assets/minecraft/optifine/cit"));
        for (String file : files)
            Files.writeString(dir.resolve(file), "");
        var info = new ResourcePackInfo("test", Text.literal("test"), ResourcePackSource.NONE, Optional.empty());
        return new LifecycledResourceManagerImpl(ResourceType.CLIENT_RESOURCES, List.of(new DirectoryResourcePack(info, pack)));
    }
}
