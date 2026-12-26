package com.ponuing.defaults.cit.types;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.*;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.TriState;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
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
import java.util.function.Consumer;

import static com.mojang.blaze3d.systems.RenderSystem.*;
import static org.lwjgl.opengl.GL11.*;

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

            // Buffer order sets draw order. Weight breaks ties within a layer.
            var buffers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers().layerBuffers;
            for (var layer : layers.values())
                for (CIT<TypeEnchantment> cit : layer)
                    for (GlintRenderLayer glintLayer : GlintRenderLayer.values()) {
                        RenderLayer renderLayer = glintLayer.build(cit.type, cit.propertiesIdentifier);
                        cit.type.renderLayers.put(glintLayer, renderLayer);
                        buffers.put(renderLayer, new BufferAllocator(renderLayer.getExpectedBufferSize()));
                    }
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

            for (CIT<TypeEnchantment> cit : loaded)
                for (RenderLayer renderLayer : cit.type.renderLayers.values()) {
                    BufferAllocator buffer = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers().layerBuffers.remove(renderLayer);
                    if (buffer != null)
                        buffer.close();
                }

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
    
    public enum GlintRenderLayer {
        ARMOR_ENTITY_GLINT("armor_entity_glint", 0.16f, layer -> layer
                .program(RenderPhaseAccessor.ARMOR_ENTITY_GLINT_SHADER())
                .writeMaskState(RenderPhaseAccessor.COLOR_MASK())
                .cull(RenderPhaseAccessor.DISABLE_CULLING())
                .depthTest(RenderPhaseAccessor.EQUAL_DEPTH_TEST())
                .layering(RenderPhaseAccessor.VIEW_OFFSET_Z_LAYERING())),
        GLINT_TRANSLUCENT("glint_translucent", 8f, layer -> layer
                .program(RenderPhaseAccessor.TRANSLUCENT_GLINT_SHADER())
                .writeMaskState(RenderPhaseAccessor.COLOR_MASK())
                .cull(RenderPhaseAccessor.DISABLE_CULLING())
                .depthTest(RenderPhaseAccessor.EQUAL_DEPTH_TEST())
                .target(RenderPhaseAccessor.ITEM_ENTITY_TARGET())),
        GLINT("glint", 8f, layer -> layer
                .program(RenderPhaseAccessor.GLINT_SHADER())
                .writeMaskState(RenderPhaseAccessor.COLOR_MASK())
                .cull(RenderPhaseAccessor.DISABLE_CULLING())
                .depthTest(RenderPhaseAccessor.EQUAL_DEPTH_TEST())),
        ENTITY_GLINT("entity_glint", 0.16f, layer -> layer
                .program(RenderPhaseAccessor.ENTITY_GLINT_SHADER())
                .writeMaskState(RenderPhaseAccessor.COLOR_MASK())
                .cull(RenderPhaseAccessor.DISABLE_CULLING())
                .depthTest(RenderPhaseAccessor.EQUAL_DEPTH_TEST())
                .target(RenderPhaseAccessor.ITEM_ENTITY_TARGET())),
        DIRECT_ENTITY_GLINT("entity_glint_direct", 0.16f, layer -> layer
                .program(RenderPhaseAccessor.DIRECT_ENTITY_GLINT_SHADER())
                .writeMaskState(RenderPhaseAccessor.COLOR_MASK())
                .cull(RenderPhaseAccessor.DISABLE_CULLING())
                .depthTest(RenderPhaseAccessor.EQUAL_DEPTH_TEST()));

        public final String name;
        private final Consumer<RenderLayer.MultiPhaseParameters.Builder> setup;
        private final float scale;

        GlintRenderLayer(String name, float scale, Consumer<RenderLayer.MultiPhaseParameters.Builder> setup) {
            this.name = name;
            this.scale = scale;
            this.setup = setup;
        }

        public RenderLayer build(TypeEnchantment enchantment, Identifier propertiesIdentifier) {
            class Texturing implements Runnable {
                private final float speed, rotation, r, g, b, a;
                private final MergeMethodIntensity methodIntensity;

                Texturing(float speed, float rotation, float r, float g, float b, float a, MergeMethodIntensity methodIntensity) {
                    this.speed = speed;
                    this.rotation = rotation;
                    this.r = r;
                    this.g = g;
                    this.b = b;
                    this.a = a;
                    this.methodIntensity = methodIntensity;
                }

                @Override
                public void run() {
                    float l = Util.getMeasuringTimeMs() * CITRebornDefaultsConfig.INSTANCE.type_enchantment_scroll_multiplier * speed;
                    float x = (l % 110000f) / 110000f;
                    float y = (l % 30000f) / 30000f;
                    setTextureMatrix(new Matrix4f()
                            .translation(-x, y, 0.0f)
                            .rotateZ(rotation)
                            .scale(scale));

                    setShaderColor(r, g, b, a * methodIntensity.intensity);
                }
            }

            RenderLayer.MultiPhaseParameters.Builder layer = RenderLayer.MultiPhaseParameters.builder()
                    .texture(new RenderPhase.Texture(enchantment.texture, enchantment.blur ? TriState.TRUE : TriState.FALSE, false))
                    .texturing(new RenderPhase.Texturing("CITReborn_glint_texturing", new Texturing(enchantment.speed, enchantment.rotation, enchantment.r, enchantment.g, enchantment.b, enchantment.a, enchantment.methodIntensity), () -> {
                        RenderSystem.resetTextureMatrix();

                        setShaderColor(1f, 1f, 1f, 1f);
                    }))
                    .transparency(enchantment.blend);

            this.setup.accept(layer);

            return RenderLayer.of("citresewn:enchantment_" + this.name + ":" + propertiesIdentifier.toString(),
                    VertexFormats.POSITION_TEXTURE,
                    VertexFormat.DrawMode.QUADS,
                    256,
                    layer.build(false));
        }

        public VertexConsumer tryApply(VertexConsumer base, RenderLayer baseLayer, VertexConsumerProvider provider) {
            if (!CONTAINER.apply || CONTAINER.appliedContext == null || CONTAINER.appliedContext.isEmpty())
                return null;

            VertexConsumer[] layers = new VertexConsumer[CONTAINER.appliedContext.size()];

            for (int i = 0; i < layers.length; i++)
                layers[i] = provider.getBuffer(CONTAINER.appliedContext.get(i).type.renderLayers.get(GlintRenderLayer.this));

            provider.getBuffer(baseLayer); // refresh base layer for armor consumer

            return base == null ? VertexConsumers.union(layers) : VertexConsumers.union(VertexConsumers.union(layers), base);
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

    public static class Blend extends RenderPhase.Transparency {
        private final int src, dst, srcAlpha, dstAlpha;

        private Blend(String name, int src, int dst, int srcAlpha, int dstAlpha) {
            super(name + "_glint_transparency", null, null);
            this.src = src;
            this.dst = dst;
            this.srcAlpha = srcAlpha;
            this.dstAlpha = dstAlpha;
        }

        private Blend(String name, int src, int dst) {
            this(name, src, dst, GL_ZERO, GL_ONE);
        }

        @Override
        public void startDrawing() {
            enableBlend();
            blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        }

        @Override
        public void endDrawing() {
            defaultBlendFunc();
            disableBlend();
        }

        public static Blend getBlend(String blendString) throws Exception {
            try { //check named blending function
                return Named.valueOf(blendString.toUpperCase(Locale.ENGLISH)).blend;
            } catch (IllegalArgumentException ignored) { // create custom blending function
                String[] split = blendString.strip().split("[\\s\\p{Zs}]+");
                int src, dst, srcAlpha, dstAlpha;
                if (split.length == 2) {
                    src = parseGLConstant(split[0]);
                    dst = parseGLConstant(split[1]);
                    srcAlpha = GL_ZERO;
                    dstAlpha = GL_ONE;
                } else if (split.length == 4) {
                    src = parseGLConstant(split[0]);
                    dst = parseGLConstant(split[1]);
                    srcAlpha = parseGLConstant(split[2]);
                    dstAlpha = parseGLConstant(split[3]);
                } else
                    throw new Exception();

                return new Blend("custom_" + src + "_" + dst + "_" + srcAlpha + "_" + dstAlpha, src, dst, srcAlpha, dstAlpha);
            }
        }

        private enum Named {
            REPLACE(new Blend("replace", 0, 0) {
                @Override
                public void startDrawing() {
                    disableBlend();
                }
            }),
            GLINT(new Blend("glint", GL_SRC_COLOR, GL_ONE)),
            ALPHA(new Blend("alpha", GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)),
            ADD(new Blend("add", GL_SRC_ALPHA, GL_ONE)),
            SUBTRACT(new Blend("subtract", GL_ONE_MINUS_DST_COLOR, GL_ZERO)),
            MULTIPLY(new Blend("multiply", GL_DST_COLOR, GL_ONE_MINUS_SRC_ALPHA)),
            DODGE(new Blend("dodge", GL_ONE, GL_ONE)),
            BURN(new Blend("burn", GL_ZERO, GL_ONE_MINUS_SRC_COLOR)),
            SCREEN(new Blend("screen", GL_ONE, GL_ONE_MINUS_SRC_COLOR)),
            OVERLAY(new Blend("overlay", GL_DST_COLOR, GL_SRC_COLOR));

            public final Blend blend;

            Named(Blend blend) {
                this.blend = blend;
            }
        }

        private static int parseGLConstant(String s) throws Exception {
            try {
                return GL11.class.getDeclaredField(s).getInt(null);
            } catch (NoSuchFieldException ignored) { }

            return s.startsWith("0x") ? Integer.parseInt(s.substring(2), 16) : Integer.parseInt(s);
        }
    }

    public interface CITCacheEnchantment {
        CITCache.MultiList<TypeEnchantment> CITReborn$getCacheTypeEnchantment();
    }

    public interface RenderState {
        void CITReborn$setGlintContext(CITContext context);
    }
}
