package com.ponuing.pack;

import net.minecraft.resource.*;
import net.minecraft.util.Identifier;
import com.ponuing.CITReborn;
import com.ponuing.cit.builtin.conditions.core.FallbackCondition;
import com.ponuing.cit.builtin.conditions.core.WeightCondition;
import com.ponuing.cit.CITParsingException;
import com.ponuing.cit.CIT;
import com.ponuing.cit.CITCondition;
import com.ponuing.cit.CITRegistry;
import com.ponuing.cit.CITType;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;

import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Utility parsing methods for packs.
 */
public final class PackParser { private PackParser() {}
    /**
     * Possible CIT roots in resourcepacks ordered in increasing order of priority.
     */
    public static final List<String> ROOTS = List.of("mcpatcher", "optifine", "citresewn");
    private static final Set<String> OPTIFINE_GLOBAL_KEYS = Set.of("method", "cap", "fade", "useGlint");

    // Older packs sometimes use cit/cit.properties. A local item rule can also be named cit.
    private static boolean nestedGlobal(String root, PropertyGroup group) {
        return group.identifier.getPath().equals(root + "/cit/cit.properties")
                && !group.properties.isEmpty()
                && group.properties.keySet().stream().allMatch(key ->
                        key.namespace().equals("citresewn") && OPTIFINE_GLOBAL_KEYS.contains(key.path()));
    }

    /**
     * Loads a merged global property group from loaded packs making sure to respect order.
     *
     * @see GlobalProperties#callHandlers()
     * @param resourceManager the manager that contains the packs
     * @param globalProperties global property group to parse into
     * @return globalProperties
     */
    public static GlobalProperties loadGlobalProperties(ResourceManager resourceManager, GlobalProperties globalProperties) {
        for (ResourcePack pack : resourceManager.streamResourcePacks().toList())
            for (String namespace : pack.getNamespaces(ResourceType.CLIENT_RESOURCES))
                for (String root : ROOTS)
                    for (String path : List.of(root + "/cit.properties", root + "/cit/cit.properties")) {
                        Identifier identifier = Identifier.of(namespace, path);
                        try {
                            InputSupplier<InputStream> source = pack.open(ResourceType.CLIENT_RESOURCES, identifier);
                            if (source == null)
                                continue;
                            PropertyGroup group = PropertyGroup.tryParseGroup(pack.getId(), identifier, source.get());
                            if (path.equals(root + "/cit.properties") || nestedGlobal(root, group))
                                globalProperties.merge(group);
                        } catch (FileNotFoundException ignored) {
                        } catch (Exception e) {
                            CITReborn.logErrorLoading("Errored while loading global properties: " + identifier + " from " + pack.getId());
                            e.printStackTrace();
                        }
                    }
        return globalProperties;
    }

    /**
     * Attempts parsing all CITs out of all loaded packs.
     * @param resourceManager the manager that contains the packs
     * @return unordered list of successfully parsed CITs
     */
    public static List<CIT<?>> parseCITs(ResourceManager resourceManager) {
        List<CIT<?>> cits = new ArrayList<>();

        for (String root : ROOTS) {
            for (Map.Entry<Identifier, Resource> entry : resourceManager.findResources(root + "/cit", s -> s.getPath().endsWith(".properties")).entrySet()) {
                String packName = null;
                try {
                    packName = entry.getValue().getPackId();
                    var group = PropertyGroup.tryParseGroup(packName, entry.getKey(), entry.getValue().getInputStream());
                    if (!nestedGlobal(root, group)) cits.add(parseCIT(group, resourceManager));
                } catch (CITParsingException e) {
                    CITReborn.logErrorLoading(e.getMessage());
                } catch (Exception e) {
                    CITReborn.logErrorLoading("Errored while loading cit: " + entry.getKey() + (packName == null ? "" : " from " + packName));
                    e.printStackTrace();
                }
            }
        }

        for (var container : CITRegistry.TYPES.values())
            container.collectImplicitCITs(resourceManager, cits::add);
        return cits;
    }

    /**
     * Attempts parsing a CIT from a property group.
     * @param properties property group representation of the CIT
     * @param resourceManager the manager that contains the the property group, used to resolve relative assets
     * @return the successfully parsed CIT
     * @throws CITParsingException if the CIT failed parsing for any reason
     */
    public static CIT<?> parseCIT(PropertyGroup properties, ResourceManager resourceManager) throws CITParsingException {
        CITType citType = CITRegistry.parseType(properties);

        List<CITCondition> conditions = new ArrayList<>();

        Set<PropertyKey> ignoredProperties = citType.typeProperties();

        for (Map.Entry<PropertyKey, Set<PropertyValue>> entry : properties.properties.entrySet()) {
            if (entry.getKey().path().equals("type") && entry.getKey().namespace().equals("citresewn"))
                continue;
            if (ignoredProperties.contains(entry.getKey()))
                continue;

            for (PropertyValue value : entry.getValue())
                conditions.add(CITRegistry.parseCondition(entry.getKey(), value, properties));
        }

        for (CITCondition condition : new ArrayList<>(conditions))
            if (condition != null)
                for (Class<? extends CITCondition> siblingConditionType : condition.siblingConditions())
                    conditions.replaceAll(
                            siblingCondition -> siblingCondition != null && siblingConditionType == siblingCondition.getClass() ?
                                    condition.modifySibling(siblingCondition) :
                                    siblingCondition);

        WeightCondition weight = new WeightCondition();
        FallbackCondition fallback = new FallbackCondition();

        conditions.removeIf(condition -> {
            if (condition instanceof WeightCondition weightCondition) {
                weight.setWeight(weightCondition.getWeight());
                return true;
            } else if (condition instanceof FallbackCondition fallbackCondition) {
                fallback.setFallback(fallbackCondition.getFallback());
                return true;
            }

            return condition == null;
        });

        citType.load(conditions, properties, resourceManager);

        return new CIT<>(properties.identifier, properties.packName, citType, conditions.toArray(new CITCondition[0]), weight.getWeight(), fallback.getFallback());
    }
}
