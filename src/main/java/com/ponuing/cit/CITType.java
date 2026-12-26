package com.ponuing.cit;

import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import com.ponuing.CITReborn;
import com.ponuing.api.CITTypeContainer;
import com.ponuing.pack.PackParser;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;

import java.util.*;

/**
 * Instanced parent for CIT Types that are applied to items when conditions pass.
 * @see CITTypeContainer
 * @see CIT
 */
public abstract class CITType {
    /**
     * Used to determine which property keys are not conditions.
     * @return a set of property keys used by this type
     */
    public abstract Set<PropertyKey> typeProperties();

    /**
     * Loads the given property group into the type.
     * @param conditions conditions that were parsed out of the property group
     * @param properties group of properties to be read into this type
     * @param resourceManager the CIT's containing resource manager
     * @throws CITParsingException if errored while parsing the type
     */
    public abstract void load(List<CITCondition> conditions, PropertyGroup properties, ResourceManager resourceManager) throws CITParsingException;

    protected void warn(String message, PropertyValue value, PropertyGroup properties) {
        CITReborn.logWarnLoading("Warning: " + properties.messageWithDescriptorOf(message, value == null ? -1 : value.position()));
    }

    /** Prefer the actual pack entry before trying legacy aliases or case corrections. */
    public static Identifier resolveAsset(Identifier rootIdentifier, String path, String defaultedTypeDirectory, String extension, ResourceManager resourceManager) {
        if (path != null && path.startsWith("~/")) {
            int slash = rootIdentifier.getPath().indexOf('/');
            String root = slash < 0 ? "" : rootIdentifier.getPath().substring(0, slash);
            if (PackParser.ROOTS.contains(root))
                path = rootIdentifier.getNamespace() + ":" + root + path.substring(1);
        }
        Identifier asset = findAsset(rootIdentifier, path, defaultedTypeDirectory, extension, resourceManager);
        if (asset != null || path == null)
            return asset;

        String lower = path.toLowerCase(Locale.ROOT);
        if (!lower.equals(path)) {
            asset = findAsset(rootIdentifier, lower, defaultedTypeDirectory, extension, resourceManager);
            if (asset != null)
                return asset;
        }
        if (defaultedTypeDirectory.equals("textures")) {
            int start = lower.indexOf(':') + 1;
            if (lower.startsWith("items/", start) || lower.startsWith("blocks/", start)) {
                int plural = lower.indexOf('/', start) - 1;
                return findAsset(rootIdentifier, lower.substring(0, plural) + lower.substring(plural + 1),
                        defaultedTypeDirectory, extension, resourceManager);
            }
        }
        return null;
    }

    private static Identifier findAsset(Identifier rootIdentifier, String path, String defaultedTypeDirectory, String extension, ResourceManager resourceManager) {
        if (path == null) {
            path = rootIdentifier.getPath();
            int dot = path.lastIndexOf('.');
            if (dot > path.lastIndexOf('/'))
                path = path.substring(0, dot);
            if (!path.endsWith(extension))
                path = path + extension;
            Identifier pathIdentifier = Identifier.of(rootIdentifier.getNamespace(), path);
            return resourceManager.getResource(pathIdentifier).isPresent() ? pathIdentifier: null;
        }

        path = path.replace('\\', '/');
        Identifier pathIdentifier = Identifier.tryParse(path);
        if (pathIdentifier == null || pathIdentifier.getPath().isBlank())
            return null;
        String namespace = path.contains(":") ? pathIdentifier.getNamespace() : rootIdentifier.getNamespace();

        path = pathIdentifier.getPath();
        if (!path.endsWith(extension))
            path = path + extension;

        if (path.startsWith("./"))
            path = path.substring(2);
        else if (!path.contains("..")) {
            pathIdentifier = Identifier.of(pathIdentifier.getNamespace(), path);
            if (resourceManager.getResource(pathIdentifier).isPresent())
                return pathIdentifier;
            else if (path.startsWith("assets/")) {
                path = path.substring(7);
                int sep = path.indexOf('/');
                if (sep <= 0)
                    return null;
                pathIdentifier = Identifier.tryParse(path.substring(0, sep) + ":" + path.substring(sep + 1));
                if (pathIdentifier == null)
                    return null;
                if (resourceManager.getResource(pathIdentifier).isPresent())
                    return pathIdentifier;
            }
            pathIdentifier = Identifier.of(pathIdentifier.getNamespace(), defaultedTypeDirectory + "/" + path);
            if (resourceManager.getResource(pathIdentifier).isPresent())
                return pathIdentifier;
        }

        LinkedList<String> pathParts = new LinkedList<>(Arrays.asList(rootIdentifier.getPath().split("/")));
        pathParts.removeLast();

        if (path.contains("/")) {
            for (String part : path.split("/")) {
                if (part.equals("..")) {
                    if (pathParts.isEmpty())
                        return null;
                    pathParts.removeLast();
                } else if (!part.isEmpty() && !part.equals("."))
                    pathParts.addLast(part);
            }
        } else
            pathParts.addLast(path);
        path = String.join("/", pathParts);

        pathIdentifier = Identifier.of(namespace, path);

        return resourceManager.getResource(pathIdentifier).isPresent() ? pathIdentifier : null;
    }

    public static Identifier resolveAsset(Identifier rootIdentifier, PropertyValue path, String defaultedTypeDirectory, String extension, ResourceManager resourceManager) {
        return resolveAsset(rootIdentifier, path == null ? null : path.value(), defaultedTypeDirectory, extension, resourceManager);
    }

    protected static Identifier resolveTexture(PropertyGroup properties, ResourceManager resources) {
        PropertyValue tile = properties.getLastWithoutMetadata("citresewn", "tile");
        if (tile != null)
            return resolveAsset(properties.identifier, tile, "textures", ".png", resources);
        PropertyValue tiles = properties.getLastWithoutMetadata("citresewn", "tiles");
        if (tiles != null) {
            for (String path : tiles.value().split("\\s+")) {
                Identifier texture = resolveAsset(properties.identifier, path, "textures", ".png", resources);
                if (texture != null)
                    return texture;
            }
            return null;
        }
        return resolveAsset(properties.identifier, properties.getLastWithoutMetadata("citresewn", "texture"), "textures", ".png", resources);
    }
}
