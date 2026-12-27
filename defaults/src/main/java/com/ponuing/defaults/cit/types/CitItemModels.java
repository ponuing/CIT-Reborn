package com.ponuing.defaults.cit.types;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ponuing.CITReborn;
import com.ponuing.cit.CIT;
import com.ponuing.cit.CITType;
import com.ponuing.defaults.cit.conditions.ConditionItems;
import com.ponuing.defaults.common.RebornItemModelIdentifier;
import com.ponuing.pack.PackParser;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.render.model.ModelSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.*;

// CIT models for a single resource reload.
final class CitItemModels {
    private record Entry(TypeItem owner, Identifier variant, UnbakedModel model) { }

    private final ResourceManager resources;
    private final Map<Identifier, Entry> entries = new LinkedHashMap<>();
    private final Deque<Identifier> parentPaths = new ArrayDeque<>();
    private final Map<Identifier, UnbakedModel> parents = new HashMap<>();
    final Map<Identifier, Identifier> extraSprites = new LinkedHashMap<>();

    CitItemModels(ResourceManager resources) {
        this.resources = resources;
    }

    // Resolve inherited sprites before atlas stitching.
    void resolveParents() {
        Set<Identifier> visited = new HashSet<>();
        while (!parentPaths.isEmpty()) {
            Identifier path = parentPaths.removeFirst();
            if (!visited.add(path))
                continue;
            try {
                parents.put(RebornItemModelIdentifier.pack(path), deserialize(read(path), path, new HashMap<>()));
            } catch (Exception e) {
                CITReborn.logErrorLoading("Cannot load CIT parent " + path + ": " + e);
            }
        }
    }

    Map<Identifier, UnbakedModel> register(ModelLoadingPlugin.Context context) {
        Map<Identifier, UnbakedModel> models = new HashMap<>(parents);
        entries.forEach((id, entry) -> {
            models.put(id, entry.model);
            context.addModel(ExtraModelKey.create(id::toString), new SimpleUnbakedExtraModel<>(id, (model, baker) -> {
                var textures = model.getTextures();
                var quads = model.bakeGeometry(textures, baker, ModelRotation.X0_Y0).getAllQuads();
                var settings = ModelSettings.resolveSettings(baker, model, textures);
                return entry.owner.link(entry.variant, new CitItemModel(quads, settings));
            }));
        });
        return models;
    }

    void add(CIT<TypeItem> cit, Map<Identifier, Identifier> models, Map<String, Identifier> textures) throws IOException {
        if (cit.type.potionTexture) {
            // Potion PNGs already include the tinted liquid.
            JsonObject flat = new JsonObject();
            flat.addProperty("parent", "minecraft:item/generated");
            put(cit, null, deserialize(flat, cit.propertiesIdentifier, new HashMap<>(textures)));
            return;
        }
        if (!models.isEmpty()) {
            for (var entry : models.entrySet()) {
                Identifier path = entry.getValue();
                var overrides = new HashMap<>(textures);
                // Keep the fallback PNG out of named models.
                if (!models.containsKey(null))
                    overrides.remove(null);
                put(cit, entry.getKey(), deserialize(read(path), path, overrides));
            }
            if (models.containsKey(null) || textures.isEmpty())
                return;
        }

        // A texture key can name a layer of the base model or a separate vanilla model.
        Item item = cit.type.getReferenceItem();
        boolean egg = item instanceof SpawnEggItem;
        if ((isBottle(item) || egg) && textures.keySet().stream().anyMatch(Objects::nonNull)) {
            for (var condition : cit.conditions)
                if (condition instanceof ConditionItems targets)
                    for (Item target : targets.items) {
                        if (egg ? !(target instanceof SpawnEggItem) : !isBottle(target))
                            continue;
                        Identifier id = Registries.ITEM.getId(target).withPrefixedPath("item/");
                        var overrides = new HashMap<>(textures);
                        var model = textured(id, overrides);
                        if (!models.containsKey(id) && (overrides.size() < textures.size() || textures.containsKey(null)))
                            put(cit, id, model);
                    }
            return;
        }
        Identifier base = Registries.ITEM.getId(item).withPrefixedPath("item/");
        Map<String, Identifier> remaining = new LinkedHashMap<>(textures);
        UnbakedModel model = textured(base, remaining);
        boolean namedBase = remaining.size() < textures.size();
        if (namedBase && (item == Items.BOW || item == Items.CROSSBOW || item == Items.FISHING_ROD
                || item == Items.ELYTRA || base.getPath().startsWith("item/leather_"))) {
            // Only texture= applies to every state.
            if (!models.containsKey(base))
                put(cit, base, model);
            if (remaining.containsKey(null))
                put(cit, null, textured(base, new HashMap<>(remaining)));
        } else if (remaining.containsKey(null) || namedBase) {
            put(cit, null, model);
        }

        for (var entry : remaining.entrySet()) {
            if (entry.getKey() == null)
                continue;
            Identifier variant = Identifier.tryParse(entry.getKey());
            if (variant == null || variant.getPath().isEmpty())
                throw new IOException("Invalid variant " + entry.getKey());
            if (!variant.getPath().startsWith("item/"))
                variant = variant.withPrefixedPath("item/");
            if (models.containsKey(variant))
                continue;
            Map<String, Identifier> replacement = new HashMap<>();
            replacement.put(null, entry.getValue());
            put(cit, variant, textured(variant, replacement));
        }
    }

    private static boolean isBottle(Item item) {
        return item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION;
    }

    private void put(CIT<TypeItem> cit, Identifier variant, UnbakedModel model) {
        // Shared textures can have different transforms.
        String suffix = variant == null ? "base" : "variant/" + variant.getNamespace() + "/" + variant.getPath();
        Identifier id = Identifier.of("citreborn", cit.propertiesIdentifier.getNamespace() + "/" +
                cit.propertiesIdentifier.getPath() + "/" + suffix);
        entries.put(id, new Entry(cit.type, variant, model));
        if (variant != null)
            cit.type.hasVariants = true;
    }

    private JsonObject read(Identifier path) throws IOException {
        try (Reader reader = resources.openAsReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private UnbakedModel textured(Identifier model, Map<String, Identifier> overrides) throws IOException {
        Identifier path = model.withPrefixedPath("models/").withSuffixedPath(".json");
        JsonObject json = resources.getResource(path).isPresent() ? read(path) : new JsonObject();
        if (!json.has("elements") && (!json.has("textures") || !json.getAsJsonObject("textures").has("layer0"))) {
            // Parent-only block models and special items need a flat item for a PNG replacement.
            json.addProperty("parent", "minecraft:item/generated");
            json.remove("textures");
        } else if (overrides.size() == 1 && overrides.containsKey(null) && !json.has("elements")) {
            // A full replacement needs no vanilla overlays.
            json.remove("textures");
        }
        if (model.getPath().endsWith("_spawn_egg"))
            eggLayers(json, overrides);
        return deserialize(json, path, overrides);
    }

    // Keep the mob sprite for overlay-only rules.
    private static void eggLayers(JsonObject json, Map<String, Identifier> overrides) {
        var layers = json.has("textures") ? json.getAsJsonObject("textures") : new JsonObject();
        if (overrides.containsKey("spawn_egg"))
            layers.addProperty("layer0", "item/spawn_egg");
        if (overrides.containsKey("spawn_egg_overlay") || overrides.containsKey("layer1"))
            layers.addProperty("layer1", "item/spawn_egg_overlay");
        json.add("textures", layers);
    }

    private UnbakedModel deserialize(JsonObject json, Identifier path, Map<String, Identifier> overrides) {
        if (json.has("parent")) {
            String parent = json.get("parent").getAsString();
            if (!parent.startsWith("builtin/") && !parent.startsWith("minecraft:builtin/")) {
                Identifier resolved = CITType.resolveAsset(path, parent, "models", ".json", resources);
                if (path.equals(resolved)) {
                    CITReborn.logWarnLoading("Ignoring a model's reference to itself as parent: " + path);
                    json.remove("parent");
                } else if (resolved != null) {
                    Identifier id = resolved.getPath().startsWith("models/")
                            ? strip(resolved, "models/", ".json") : RebornItemModelIdentifier.pack(resolved);
                    if (RebornItemModelIdentifier.marked(id))
                        parentPaths.addLast(resolved);
                    json.addProperty("parent", id.toString());
                } else if (parent.equals("item/template_spawn_egg") || parent.equals("minecraft:item/template_spawn_egg")) {
                    json.addProperty("parent", "minecraft:item/generated");
                    eggLayers(json, overrides);
                }
            }
        }

        JsonObject layers = json.has("textures") ? json.getAsJsonObject("textures") : new JsonObject();
        Identifier fallback = overrides.get(null);
        String resolvedLayer = null;
        boolean missingParticle = false;
        Set<String> used = new HashSet<>();
        if (layers.isEmpty() && (fallback != null || overrides.containsKey("layer0")))
            layers.addProperty("layer0", "layer0");

        for (Map.Entry<String, JsonElement> layer : layers.entrySet()) {
            String raw = layer.getValue().getAsString();
            String name = raw.substring(raw.lastIndexOf('/') + 1);
            if (name.endsWith(".png"))
                name = name.substring(0, name.length() - 4);
            String key = overrides.containsKey(layer.getKey()) ? layer.getKey()
                    : overrides.containsKey(name) ? name : TypeItem.canonicalName(name);
            Identifier texture = overrides.get(key);
            if (texture != null)
                used.add(key);
            else if (raw.startsWith("#"))
                continue;
            else if (fallback != null)
                texture = fallback;
            else
                texture = CITType.resolveAsset(path, raw, "textures", ".png", resources);
            if (texture == null && raw.startsWith("./") && !raw.substring(2).contains("/")) {
                if (layer.getKey().equals("particle"))
                    missingParticle = true;
                else
                    texture = onlyLocalTexture(path, raw);
            }
            if (texture != null) {
                if (!layer.getKey().equals("particle") && (resolvedLayer == null || layer.getKey().equals("layer0")))
                    resolvedLayer = layer.getKey();
                Identifier sprite = strip(texture, "textures/", ".png");
                String png = texture.getPath();
                if (!png.startsWith("textures/item/") && !png.startsWith("textures/block/")
                        && PackParser.ROOTS.stream().noneMatch(root -> png.startsWith(root + "/cit/")))
                    extraSprites.put(sprite, texture);
                layers.addProperty(layer.getKey(), sprite.toString());
            }
        }
        overrides.keySet().removeAll(used);
        if (!layers.isEmpty()) {
            if (missingParticle && resolvedLayer != null) {
                CITReborn.logWarnLoading("Missing particle texture in " + path + ", using #" + resolvedLayer);
                layers.addProperty("particle", "#" + resolvedLayer);
            } else if (!layers.has("particle")) {
                String first = layers.has("layer0") ? "layer0" : layers.keySet().iterator().next();
                layers.addProperty("particle", "#" + first);
            }
            resolveMissingFaces(json, layers);
            json.add("textures", layers);
        }
        return JsonUnbakedModel.deserialize(new StringReader(json.toString()));
    }

    private static void resolveMissingFaces(JsonObject model, JsonObject layers) {
        // Repair #missing only for standalone models with one material.
        if (!model.has("elements") || model.has("parent") || layers.has("missing"))
            return;
        String only = null;
        for (var entry : layers.entrySet()) {
            String value = entry.getValue().getAsString();
            if (value.startsWith("#"))
                continue;
            if (only != null && !only.equals(value))
                return;
            only = value;
        }
        if (only == null)
            return;
        for (var element : model.getAsJsonArray("elements")) {
            JsonObject faces = element.getAsJsonObject().getAsJsonObject("faces");
            if (faces == null)
                continue;
            for (var face : faces.entrySet()) {
                var texture = face.getValue().getAsJsonObject().get("texture");
                if (texture != null && "#missing".equals(texture.getAsString())) {
                    layers.addProperty("missing", only);
                    return;
                }
            }
        }
    }

    private Identifier onlyLocalTexture(Identifier model, String reference) {
        int slash = model.getPath().lastIndexOf('/');
        if (slash < 1)
            return null;
        String folder = model.getPath().substring(0, slash);
        var files = resources.findResources(folder, id -> id.getNamespace().equals(model.getNamespace())
                && id.getPath().lastIndexOf('/') == slash && id.getPath().endsWith(".png"));
        if (files.size() != 1)
            return null;
        Identifier file = files.keySet().iterator().next();
        CITReborn.logWarnLoading("Missing " + reference + " in " + model + ", using " + file);
        return file;
    }

    private static Identifier strip(Identifier id, String prefix, String extension) {
        String path = id.getPath();
        return id.withPath(path.substring(path.startsWith(prefix) ? prefix.length() : 0, path.length() - extension.length()));
    }
}
