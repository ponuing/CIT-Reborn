package com.ponuing.defaults.cit.types;

import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.*;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import com.ponuing.api.CITGlobalProperties;
import com.ponuing.api.CITTypeContainer;
import com.ponuing.cit.*;
import com.ponuing.defaults.cit.conditions.ConditionEnchantments;
import com.ponuing.defaults.config.CITRebornDefaultsConfig;
import com.ponuing.defaults.mixin.types.enchantment.RenderPhaseAccessor;
import com.ponuing.pack.format.PropertyGroup;
import com.ponuing.pack.format.PropertyKey;
import com.ponuing.pack.format.PropertyValue;
import com.ponuing.util.logic.Loops;

import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class TypeEnchantment extends CITType {
    public static final Container CONTAINER = new Container();

    @Override
    public Set<PropertyKey> typeProperties() {
        return Set.of(
                PropertyKey.of("texture"),
                PropertyKey.of("tile"),
                PropertyKey.of("tiles"),
                PropertyKey.of("layer"),
                PropertyKey.of("speed"),
                PropertyKey.of("rotation"),
                PropertyKey.of("duration"),
                PropertyKey.of("r"),
                PropertyKey.of("g"),
                PropertyKey.of("b"),
                PropertyKey.of("a"),
                PropertyKey.of("useGlint"),
                PropertyKey.of("blur"),
                PropertyKey.of("blend"));
    }

    public Identifier texture;
    public int layer;
    public float speed, rotation, duration, r, g, b, a;
    public boolean useGlint, blur;
    public Blend blend;

    public final Map<GlintRenderLayer, RenderLayer> renderLayers = new EnumMap<>(GlintRenderLayer.class);
    private final Map<GlintRenderLayer, List<RenderLayer>> variants = new EnumMap<>(GlintRenderLayer.class);
    private final MergeMethodIntensity methodIntensity = new MergeMethodIntensity();
    private Set<Identifier> enchantmentChecks = null;

    @Override
    public void load(List<CITCondition> conditions, PropertyGroup properties, ResourceManager resourceManager) throws CITParsingException {
        PropertyValue textureProp = properties.getLastWithoutMetadata("citresewn", "texture");
        this.texture = resolveTexture(properties, resourceManager);
        if (this.texture == null)
            throw textureProp == null ? new CITParsingException("No texture specified", properties, -1) : new CITParsingException("Could not resolve texture", properties, textureProp.position());

        PropertyValue layerProp = properties.getLastWithoutMetadataOrDefault("0", "citresewn", "layer");
        try {
            this.layer = Integer.parseInt(layerProp.value());
        } catch (Exception e) {
            throw new CITParsingException("Could not parse integer", properties, layerProp.position(), e);
        }

        this.speed = readFloat(0f, "speed", properties);
        this.rotation = (float) Math.toRadians(readFloat(0f, "rotation", properties));
        this.duration = Math.max(0f, readFloat(1f, "duration", properties));
        this.r = Math.max(0f, readFloat(1f, "r", properties));
        this.g = Math.max(0f, readFloat(1f, "g", properties));
        this.b = Math.max(0f, readFloat(1f, "b", properties));
        this.a = Math.max(0f, readFloat(1f, "a", properties));

        this.useGlint = readBoolean(false, "useGlint", properties);
        this.blur = readBoolean(true, "blur", properties);

        PropertyValue blendProp = properties.getLastWithoutMetadataOrDefault("add", "citresewn", "blend");
        try {
            this.blend = Blend.getBlend(blendProp.value());
        } catch (Exception e) {
            throw new CITParsingException("Could not parse blending method", properties, blendProp.position(), e);
        }

        for (CITCondition condition : conditions)
            if (condition instanceof ConditionEnchantments enchantments) {
                if (enchantmentChecks == null)
                    enchantmentChecks = new LinkedHashSet<>();

                enchantmentChecks.addAll(Arrays.asList(enchantments.getEnchantments()));
            }
    }

    private static boolean readBoolean(boolean defaultValue, String name, PropertyGroup properties) throws CITParsingException {
        var property = properties.getLastWithoutMetadata("citresewn", name);
        if (property == null)
            return defaultValue;
        if (!"true".equalsIgnoreCase(property.value()) && !"false".equalsIgnoreCase(property.value()))
            throw new CITParsingException("Could not parse boolean", properties, property.position());
        return Boolean.parseBoolean(property.value());
    }

    private float readFloat(float defaultValue, String propertyName, PropertyGroup properties) throws CITParsingException {
        PropertyValue property = properties.getLastWithoutMetadata("citresewn", propertyName);
        if (property == null)
            return defaultValue;
        try {
            float parsed = Float.parseFloat(property.value());
            if (!Float.isFinite(parsed))
                throw new NumberFormatException("Expected a finite value");
            return parsed;
        } catch (Exception e) {
            throw new CITParsingException("Could not parse float", properties, property.position(), e);
        }
    }

    public static class Container extends CITTypeContainer<TypeEnchantment> implements CITGlobalProperties {
        public Container() {
            super(TypeEnchantment.class, TypeEnchantment::new, "enchantment");
        }

        public boolean globalUseGlint = true;
        public int globalCap = Integer.MAX_VALUE;
        public MergeMethodIntensity.MergeMethod globalMergeMethod = MergeMethodIntensity.MergeMethod.AVERAGE;
        public float globalFade = 0.5f;

        public List<CIT<TypeEnchantment>> loaded = new ArrayList<>();
        public final List<List<CIT<TypeEnchantment>>> loadedLayered = new ArrayList<>();

        private List<CIT<TypeEnchantment>> appliedContext = null;
        private boolean apply = false, defaultGlint = false;

        @Override
        public void load(List<CIT<TypeEnchantment>> parsedCITs) {
            loaded.addAll(parsedCITs);

            Map<Integer, List<CIT<TypeEnchantment>>> layers = new TreeMap<>();
            for (CIT<TypeEnchantment> cit : loaded)
                layers.computeIfAbsent(cit.type.layer, i -> new ArrayList<>()).add(cit);
            synchronized (loadedLayered) {
                loadedLayered.clear();
                loadedLayered.addAll(layers.values());
            }

            for (var cit : loaded)
                for (var kind : GlintRenderLayer.values())
                    cit.type.renderLayers.put(kind, kind.build(cit.type, cit.propertiesIdentifier));
            syncBuffers(false);
        }

        // Preserve pack layer order when a new opacity needs its own buffer.
        private void syncBuffers(boolean release) {
            var client = MinecraftClient.getInstance();
            if (client == null)
                return;
            var buffers = client.getBufferBuilders().getEntityVertexConsumers().layerBuffers;
            for (var group : loadedLayered)
                for (var cit : group)
                    cit.type.forEachLayer(layer -> {
                        var buffer = buffers.remove(layer);
                        if (!release)
                            buffers.put(layer, buffer != null ? buffer : new BufferAllocator(layer.getExpectedBufferSize()));
                        else if (buffer != null)
                            buffer.close();
                    });
        }

        @Override
        public void globalProperty(String key, PropertyValue value) throws Exception {
            switch (key) {
                case "useGlint" -> {
                    if (value != null && !"true".equalsIgnoreCase(value.value()) && !"false".equalsIgnoreCase(value.value()))
                        throw new Exception("Could not parse boolean");
                    globalUseGlint = value == null || Boolean.parseBoolean(value.value());
                }
                case "cap" -> {
                    int cap = value == null ? Integer.MAX_VALUE : Integer.parseInt(value.value());
                    if (cap <= 0)
                        throw new IllegalArgumentException("Expected a positive layer cap");
                    globalCap = cap;
                }
                case "method" -> {
                    globalMergeMethod = value == null ? MergeMethodIntensity.MergeMethod.AVERAGE : MergeMethodIntensity.MergeMethod.parse(value.value());
                }
                case "fade" -> {
                    float fade = value == null ? 0.5f : Float.parseFloat(value.value());
                    if (!Float.isFinite(fade) || fade < 0)
                        throw new IllegalArgumentException("Expected a non-negative fade");
                    globalFade = fade;
                }
            }
        }

        @Override
        public void dispose() {
            appliedContext = null;
            apply = false;

            syncBuffers(true);
            loaded.clear();
            synchronized (loadedLayered) {
                loadedLayered.clear();
            }
        }

        public void apply() {
            if (appliedContext != null)
                apply = true;
        }

        public boolean shouldApply() {
            return apply && active();
        }

        public void markGlint(ItemRenderState state) {
            if (!shouldApply())
                return;
            state.markAnimated();
            for (var cit : appliedContext) {
                state.addModelKey(cit.type);
                if (globalMergeMethod != MergeMethodIntensity.MergeMethod.CYCLE)
                    state.addModelKey(cit.type.methodIntensity.intensity);
            }
        }

        public boolean shouldNotApplyDefaultGlint() {
            return !globalUseGlint || (apply && !defaultGlint);
        }

        /** Restore the outer glint after nested draws. */
        public void withContext(CITContext context, Runnable draw) {
            if (!active()) {
                draw.run();
                return;
            }
            var previous = appliedContext;
            boolean previousApply = apply, previousGlint = defaultGlint;
            try {
                setContext(context).apply();
                draw.run();
            } finally {
                appliedContext = previous;
                apply = previousApply;
                defaultGlint = previousGlint;
            }
        }

        public Container setContext(CITContext context) {
            apply = false;
            defaultGlint = false;
            appliedContext = null;
            if (context == null)
                return this;

            List<WeakReference<CIT<TypeEnchantment>>> cits = ((CITCacheEnchantment) (Object) context.stack).CITReborn$getCacheTypeEnchantment().get(context);

            appliedContext = new ArrayList<>();
            if (cits != null)
                for (WeakReference<CIT<TypeEnchantment>> citRef : cits)
                    if (citRef != null) {
                        CIT<TypeEnchantment> cit = citRef.get();
                        if (cit != null) {
                            appliedContext.add(cit);
                            if (cit.type.useGlint)
                                defaultGlint = true;
                        }
                    }
            
            if (appliedContext.isEmpty())
                appliedContext = null;
            else
                globalMergeMethod.applyMethod(appliedContext, context);

            return this;
        }

        public List<CIT<TypeEnchantment>> getRealTimeCIT(CITContext context) {
            synchronized (loadedLayered) {
                List<CIT<TypeEnchantment>> cits = new ArrayList<>();
                for (List<CIT<TypeEnchantment>> layer : loadedLayered)
                    for (CIT<TypeEnchantment> cit : layer)
                        if (cit.test(context)) {
                            cits.add(cit);
                            break;
                        }

                if (cits.size() > globalCap && (globalMergeMethod == MergeMethodIntensity.MergeMethod.AVERAGE
                        || globalMergeMethod == MergeMethodIntensity.MergeMethod.LAYERED))
                    cits.subList(0, cits.size() - globalCap).clear();
                return cits;
            }
        }
    }
    
    private void forEachLayer(Consumer<RenderLayer> action) {
        renderLayers.values().forEach(action);
        variants.values().forEach(list -> list.forEach(action));
    }

    public Vector4f color() {
        return new Vector4f(r, g, b, a * methodIntensity.intensity);
    }

    public interface GlintLayer {
        boolean CITReborn$bind(Vector4f color, int tick);
    }

    public enum GlintRenderLayer {
        ARMOR_ENTITY_GLINT("armor_entity_glint", 0.16f),
        GLINT_TRANSLUCENT("glint_translucent", 8f),
        GLINT("glint", 8f),
        ENTITY_GLINT("entity_glint", 0.16f);

        public final String name;
        private final float scale;

        GlintRenderLayer(String name, float scale) {
            this.name = name;
            this.scale = scale;
        }

        public RenderLayer build(TypeEnchantment effect, Identifier id) {
            var texture = new RenderPhase.Texture(effect.texture, false);
            var texturing = new RenderPhase.Texturing("citreborn_glint", () -> {
                MinecraftClient.getInstance().getTextureManager().getTexture(effect.texture).setFilter(effect.blur, false);
                float time = Util.getMeasuringTimeMs() * CITRebornDefaultsConfig.INSTANCE.type_enchantment_scroll_multiplier * effect.speed;
                float x = time % 110000f / 110000f;
                float y = time % 30000f / 30000f;
                RenderSystem.setTextureMatrix(new Matrix4f().translation(-x, y, 0).rotateZ(effect.rotation).scale(scale));
            }, RenderSystem::resetTextureMatrix);

            var layer = RenderLayer.MultiPhaseParameters.builder().texture(texture).texturing(texturing);
            if (this == ARMOR_ENTITY_GLINT)
                layer.layering(RenderPhaseAccessor.VIEW_OFFSET_Z_LAYERING());
            if (this == GLINT_TRANSLUCENT)
                layer.target(RenderPhaseAccessor.ITEM_ENTITY_TARGET());
            return RenderLayer.of("citresewn:enchantment_" + name + ":" + id, 1536, effect.blend.pipeline(), layer.build(false));
        }

        public static GlintRenderLayer item(RenderLayer layer, boolean solid) {
            if (MinecraftClient.isFabulousGraphicsOrBetter() && layer == TexturedRenderLayers.getItemEntityTranslucentCull())
                return GLINT_TRANSLUCENT;
            return solid ? GLINT : ENTITY_GLINT;
        }

        public void submit(Consumer<RenderLayer> draw) {
            for (var cit : CONTAINER.appliedContext) {
                if (cit.type.methodIntensity.intensity > 0)
                    draw.accept(pass(cit));
            }
        }

        private RenderLayer pass(CIT<TypeEnchantment> cit) {
            var effect = cit.type;
            var color = effect.color();
            int tick = MergeMethodIntensity.MergeMethod.ticks;
            var base = effect.renderLayers.get(this);
            if (((GlintLayer) base).CITReborn$bind(color, tick))
                return base;

            var variants = effect.variants.computeIfAbsent(this, key -> new ArrayList<>());
            for (var layer : variants)
                if (((GlintLayer) layer).CITReborn$bind(color, tick))
                    return layer;

            var layer = build(effect, cit.propertiesIdentifier);
            ((GlintLayer) layer).CITReborn$bind(color, tick);
            variants.add(layer);
            CONTAINER.syncBuffers(false);
            return layer;
        }
    }

    public static class MergeMethodIntensity {
        public float intensity = 1f;

        public enum MergeMethod {
            NONE,
            AVERAGE {
                @Override
                public void applyIntensity(Map<Identifier, Integer> stackEnchantments, CIT<TypeEnchantment> cit) {
                    Identifier enchantment = null;
                    for (Identifier enchantmentMatch : cit.type.enchantmentChecks)
                        if (stackEnchantments.containsKey(enchantmentMatch)) {
                            enchantment = enchantmentMatch;
                            break;
                        }

                    if (enchantment == null) {
                        cit.type.methodIntensity.intensity = 0f;
                    } else {
                        float sum = 0f;
                        for (Integer value : stackEnchantments.values())
                            sum += value;

                        cit.type.methodIntensity.intensity = (float) stackEnchantments.get(enchantment) / sum;
                    }
                }
            },
            LAYERED {
                @Override
                public void applyIntensity(Map<Identifier, Integer> stackEnchantments, CIT<TypeEnchantment> cit) {
                    Identifier enchantment = null;
                    for (Identifier enchantmentMatch : cit.type.enchantmentChecks)
                        if (stackEnchantments.containsKey(enchantmentMatch)) {
                            enchantment = enchantmentMatch;
                            break;
                        }
                    if (enchantment == null) {
                        cit.type.methodIntensity.intensity = 0f;
                        return;
                    }

                    float max = 0f;
                    for (Integer value : stackEnchantments.values())
                        if (value > max)
                            max = value;

                    cit.type.methodIntensity.intensity = (float) stackEnchantments.get(enchantment) / max;
                }
            },
            CYCLE {
                @Override
                public void applyMethod(List<CIT<TypeEnchantment>> citEnchantments, CITContext context) {
                    List<Map.Entry<CIT<TypeEnchantment>, Float>> durations = new ArrayList<>();
                    for (CIT<TypeEnchantment> cit : citEnchantments)
                        durations.add(new HashMap.SimpleEntry<>(cit, cit.type.duration));

                    for (Map.Entry<CIT<TypeEnchantment>, Float> intensity : Loops.statelessFadingLoop(durations, CONTAINER.globalFade, ticks, 20).entrySet())
                        intensity.getKey().type.methodIntensity.intensity = intensity.getValue();
                }
            };

            public static int ticks = 0;

            public void applyIntensity(Map<Identifier, Integer> stackEnchantments, CIT<TypeEnchantment> cit) {
                cit.type.methodIntensity.intensity = 1f;
            }

            public void applyMethod(List<CIT<TypeEnchantment>> citEnchantments, CITContext context) {
                Map<Identifier, Integer> stackEnchantments = context.enchantments();

                for (CIT<TypeEnchantment> cit : citEnchantments)
                    if (cit.type.enchantmentChecks != null)
                        applyIntensity(stackEnchantments, cit);
            }

            public static MergeMethod parse(String value) {
                return switch (value.toLowerCase(Locale.ROOT)) {
                    case "none" -> NONE;
                    case "average" -> AVERAGE;
                    case "layered" -> LAYERED;
                    case "cycle" -> CYCLE;
                    default -> throw new IllegalArgumentException("Unknown merge method");
                };
            }
        }
    }

    public record Blend(BlendFunction function) {
        private static final Map<Blend, RenderPipeline> PIPELINES = new ConcurrentHashMap<>();
        private static final Map<String, Blend> NAMED = Map.of(
                "replace", new Blend(null),
                "glint", new Blend(SourceFactor.SRC_COLOR, DestFactor.ONE),
                "alpha", new Blend(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA),
                "add", new Blend(SourceFactor.SRC_ALPHA, DestFactor.ONE),
                "subtract", new Blend(SourceFactor.ONE_MINUS_DST_COLOR, DestFactor.ZERO),
                "multiply", new Blend(SourceFactor.DST_COLOR, DestFactor.ONE_MINUS_SRC_ALPHA),
                "dodge", new Blend(SourceFactor.ONE, DestFactor.ONE),
                "burn", new Blend(SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_COLOR),
                "screen", new Blend(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR),
                "overlay", new Blend(SourceFactor.DST_COLOR, DestFactor.SRC_COLOR));

        private Blend(SourceFactor src, DestFactor dst) {
            this(new BlendFunction(src, dst, SourceFactor.ZERO, DestFactor.ONE));
        }

        public static Blend getBlend(String value) {
            Blend named = NAMED.get(value.strip().toLowerCase(Locale.ROOT));
            if (named != null)
                return named;

            String[] parts = value.strip().split("[\\s\\p{Zs}]+");
            if (parts.length != 2 && parts.length != 4)
                throw new IllegalArgumentException("Expected two or four blend factors");
            SourceFactor src = SourceFactor.valueOf(factor(parts[0]));
            DestFactor dst = DestFactor.valueOf(factor(parts[1]));
            if (parts.length == 2)
                return new Blend(src, dst);
            return new Blend(new BlendFunction(src, dst,
                    SourceFactor.valueOf(factor(parts[2])), DestFactor.valueOf(factor(parts[3]))));
        }

        private static String factor(String value) {
            if (value.startsWith("GL_"))
                return value.substring(3);
            int code = value.startsWith("0x") ? Integer.parseInt(value.substring(2), 16) : Integer.parseInt(value);
            for (var factor : SourceFactor.values())
                if (GlConst.toGl(factor) == code)
                    return factor.name();
            throw new IllegalArgumentException("Unknown blend factor " + value);
        }

        RenderPipeline pipeline() {
            return PIPELINES.computeIfAbsent(this, Blend::build);
        }

        private RenderPipeline build() {
            var glint = RenderPipelines.GLINT;
            String name = function == null ? "replace" : GlConst.toGl(function.sourceColor()) + "_"
                    + GlConst.toGl(function.destColor()) + "_" + GlConst.toGl(function.sourceAlpha()) + "_"
                    + GlConst.toGl(function.destAlpha());
            var builder = RenderPipeline.builder()
                    .withLocation(Identifier.of("citreborn", "pipeline/glint/" + name))
                    .withVertexShader(glint.getVertexShader())
                    .withFragmentShader(glint.getFragmentShader())
                    .withVertexFormat(glint.getVertexFormat(), glint.getVertexFormatMode())
                    .withDepthTestFunction(glint.getDepthTestFunction())
                    .withDepthWrite(glint.isWriteDepth())
                    .withCull(glint.isCull());
            glint.getSamplers().forEach(builder::withSampler);
            glint.getUniforms().forEach(uniform -> builder.withUniform(uniform.name(), uniform.type()));
            if (function != null)
                builder.withBlend(function);
            return builder.build();
        }
    }

    public interface CITCacheEnchantment {
        CITCache.MultiList<TypeEnchantment> CITReborn$getCacheTypeEnchantment();
    }

    public interface RenderState {
        void CITReborn$setGlintContext(CITContext context);
    }
}
