package com.ponuing.defaults.cit.types;

import com.ponuing.CITReborn;
import com.ponuing.api.CITTypeContainer;
import com.ponuing.cit.*;
import com.ponuing.defaults.cit.conditions.ConditionItems;
import com.ponuing.defaults.cit.conditions.ConditionPotion;
import com.ponuing.pack.PackParser;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.render.item.model.ItemModel;
import net.minecraft.client.render.item.tint.TintSource;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class TypeItem extends CITType {
    public static final Container CONTAINER = new Container();

    private Item referenceItem;
    boolean potionTexture;
    private final Map<Identifier, Identifier> models = new LinkedHashMap<>();
    private final Map<String, Identifier> textures = new LinkedHashMap<>();

    boolean hasVariants;
    private volatile CitItemModel bakedModel;
    private final Map<Identifier, CitItemModel> variants = new ConcurrentHashMap<>();

    @Override
    public Set<PropertyKey> typeProperties() {
        return Set.of(PropertyKey.of("model"), PropertyKey.of("texture"), PropertyKey.of("tile"), PropertyKey.of("tiles"));
    }

    @Override
    public void load(List<CITCondition> conditions, PropertyGroup properties, ResourceManager resources) throws CITParsingException {
        for (CITCondition condition : conditions) {
            if (condition instanceof ConditionItems items && items.items.length != 0) {
                referenceItem = items.items[0];
                break;
            }
        }
        if (referenceItem == null) {
            referenceItem = ConditionItems.resolveItem(Identifier.tryParse(properties.stripName()));
            if (referenceItem == null)
                throw new CITParsingException("Not targeting any item type", properties, -1);
            conditions.add(new ConditionItems(referenceItem));
        }

        PropertyValue model = properties.getLastWithoutMetadata("citresewn", "model");
        var textureProperties = properties.get("citresewn", "texture", "tile", "tiles");
        if (model != null || textureProperties.isEmpty()) {
            Identifier base = resolveAsset(properties.identifier, model, "models", ".json", resources);
            if (base != null)
                models.put(null, base);
            else if (model != null)
                throw new CITParsingException("Cannot resolve model", properties, model.position());
        }
        for (PropertyValue property : properties.get("citresewn", "model")) {
            if (property.keyMetadata() == null)
                continue;
            Identifier asset = resolveAsset(properties.identifier, property, "models", ".json", resources);
            if (asset == null)
                throw new CITParsingException("Cannot resolve model", properties, property.position());
            models.put(variantId(property, properties), asset);
        }

        PropertyValue texture = properties.getLastWithoutMetadata("citresewn", "texture", "tiles", "tile");
        if (texture != null || models.isEmpty()) {
            Identifier base = resolveTexture(properties, resources);
            if (base != null)
                textures.put(null, base);
            else if (texture != null)
                throw new CITParsingException("Cannot resolve texture", properties, texture.position());
        }
        for (PropertyValue property : textureProperties) {
            if (property.keyMetadata() == null)
                continue;
            Identifier asset = resolveAsset(properties.identifier, property, "textures", ".png", resources);
            if (asset == null)
                throw new CITParsingException("Cannot resolve texture", properties, property.position());
            String key = property.keyMetadata();
            textures.put(models.containsKey(null) ? key : canonicalName(key), asset);
        }
        if (models.isEmpty() && textures.isEmpty())
            throw new CITParsingException("Could not resolve a replacement model/texture", properties, -1);
    }

    static String canonicalName(String name) {
        return switch (name) {
            case "bow_standby" -> "bow";
            case "crossbow_standby" -> "crossbow";
            case "broken_elytra" -> "elytra_broken";
            case "fishing_rod_uncast" -> "fishing_rod";
            case "potion_bottle_drinkable" -> "potion";
            case "potion_bottle_splash" -> "splash_potion";
            case "potion_bottle_lingering" -> "lingering_potion";
            default -> name;
        };
    }

    private static Identifier variantId(PropertyValue property, PropertyGroup properties) throws CITParsingException {
        Identifier id = Identifier.tryParse(canonicalName(property.keyMetadata()));
        if (id == null || id.getPath().isEmpty())
            throw new CITParsingException("Invalid model name", properties, property.position());
        return id.getPath().startsWith("item/") ? id : id.withPrefixedPath("item/");
    }

    public Item getReferenceItem() {
        return referenceItem;
    }

    public boolean isTexture() {
        return models.isEmpty();
    }

    public ItemModel getItemModel() {
        return variants.isEmpty() ? bakedModel : null;
    }

    public ItemModel selectVariant(Identifier id, List<TintSource> tints, ItemModel original) {
        CitItemModel model = variants.getOrDefault(id, bakedModel);
        return model == null ? original : model.withTints(tints);
    }

    CitItemModel link(Identifier variant, CitItemModel baked) {
        if (variant == null)
            bakedModel = baked;
        else
            variants.put(variant, baked);
        return baked;
    }

    public static class Container extends CITTypeContainer<TypeItem> {
        public Container() {
            super(TypeItem.class, TypeItem::new, "item");
        }

        public final Set<CIT<TypeItem>> loaded = new LinkedHashSet<>();
        public final Map<Item, Set<CIT<TypeItem>>> loadedTyped = new IdentityHashMap<>();
        private final Set<Item> variantItems = Collections.newSetFromMap(new IdentityHashMap<>());
        private Map<Identifier, UnbakedModel> unbaked = Map.of();
        private CitItemModels prepared;
        private Map<Identifier, Identifier> extraSprites;

        @Override
        public void collectImplicitCITs(ResourceManager resources, Consumer<CIT<TypeItem>> register) {
            for (String root : PackParser.ROOTS) {
                String prefix = root + "/cit/potion/";
                var images = resources.findResources(root + "/cit/potion", id -> id.getPath().endsWith(".png"));
                images.forEach((image, resource) -> {
                    String path = image.getPath();
                    if (!path.startsWith(prefix) || path.length() <= prefix.length() + 4)
                        return;
                    String[] parts = path.substring(prefix.length(), path.length() - 4).split("/", -1);
                    if (parts.length != 2 || parts[1].isEmpty())
                        return;
                    String name = parts[1];
                    Item item = switch (parts[0]) {
                        case "normal" -> name.equals("empty") ? Items.GLASS_BOTTLE : Items.POTION;
                        case "splash" -> Items.SPLASH_POTION;
                        case "linger" -> Items.LINGERING_POTION;
                        default -> null;
                    };
                    Identifier rule = image.withPath(path.substring(0, path.length() - 4) + ".properties");
                    if (item == null || resources.getResource(rule).isPresent())
                        return;

                    TypeItem type = new TypeItem();
                    type.referenceItem = item;
                    type.potionTexture = true;
                    type.textures.put(null, image);
                    var target = new ConditionItems(item);
                    CITCondition[] conditions = item == Items.GLASS_BOTTLE ? new CITCondition[]{target}
                            : new CITCondition[]{target, ConditionPotion.forTexture(name)};
                    // Priority: explicit rule, potion name, then "other".
                    int weight = name.equals("other") ? Integer.MIN_VALUE : Integer.MIN_VALUE + 1;
                    register.accept(new CIT<>(rule, resource.getPackId(), type, conditions, weight, null));
                });
            }
        }

        @Override
        public void load(List<CIT<TypeItem>> parsedCITs) {
            loaded.addAll(parsedCITs);
            for (CIT<TypeItem> cit : parsedCITs)
                for (CITCondition condition : cit.conditions)
                    if (condition instanceof ConditionItems items)
                        for (Item item : items.items)
                            loadedTyped.computeIfAbsent(item, i -> new LinkedHashSet<>()).add(cit);
        }

        // Model and atlas loading can run concurrently.
        private CitItemModels prepareModels(ResourceManager resources) {
            if (prepared != null)
                return prepared;
            CitItemModels loader = new CitItemModels(resources);
            for (CIT<TypeItem> cit : loaded) {
                try {
                    loader.add(cit, cit.type.models, cit.type.textures);
                } catch (Exception e) {
                    CITReborn.logErrorLoading("Cannot load model in " + cit.propertiesIdentifier + " from " + cit.packName + ": " + e);
                }
            }
            loader.resolveParents();
            extraSprites = loader.extraSprites;
            return prepared = loader;
        }

        @Override
        public synchronized void collectItemSprites(ResourceManager resources, BiConsumer<Identifier, Identifier> register) {
            if (extraSprites == null)
                prepareModels(resources);
            extraSprites.forEach(register);
        }

        @Override
        public synchronized void loadModels(ResourceManager resources, ModelLoadingPlugin.Context context) {
            unbaked = prepareModels(resources).register(context);
            loadedTyped.forEach((item, rules) -> {
                if (rules.stream().anyMatch(rule -> rule.type.hasVariants))
                    variantItems.add(item);
            });
            prepared = null;
        }

        @Override
        public synchronized void dispose() {
            prepared = null;
            extraSprites = null;
            loaded.clear();
            loadedTyped.clear();
            unbaked = Map.of();
            variantItems.clear();
        }

        // Fabric skips models outside models/.
        public synchronized Map<Identifier, UnbakedModel> withModels(Map<Identifier, UnbakedModel> vanilla) {
            if (unbaked.isEmpty())
                return vanilla;
            var models = new HashMap<>(vanilla);
            models.putAll(unbaked);
            unbaked = Map.of();
            return models;
        }

        public ItemModel wrapVariant(Identifier id, List<TintSource> tints, ItemModel original) {
            if (variantItems.isEmpty())
                return original;
            return (state, stack, manager, mode, world, entity, seed) -> {
                ItemModel model = original;
                if (active() && variantItems.contains(stack.getItem())) {
                    var rule = getCIT(new CITContext(stack, world, entity, mode), seed);
                    if (rule != null)
                        model = rule.type.selectVariant(id, tints, original);
                }
                model.update(state, stack, manager, mode, world, entity, seed);
            };
        }

        public CIT<TypeItem> getCIT(CITContext context, int seed) {
            return ((CITCacheItem) (Object) context.stack).CITReborn$getCacheTypeItem().get(context).get();
        }

        public CIT<TypeItem> getRealTimeCIT(CITContext context) {
            Set<CIT<TypeItem>> candidates = loadedTyped.get(context.stack.getItem());
            if (candidates != null)
                for (CIT<TypeItem> cit : candidates)
                    if ((cit.type.bakedModel != null || !cit.type.variants.isEmpty()) && cit.test(context))
                        return cit;
            return null;
        }
    }

    public interface CITCacheItem {
        CITCache.Single<TypeItem> CITReborn$getCacheTypeItem();
    }
}
