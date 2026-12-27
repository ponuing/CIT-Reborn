package com.ponuing.cit;

import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.HeldItemContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.Arm;
import net.minecraft.world.World;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Holds momentary information to be used for CITs' condition matching and type effects.
 */
public class CITContext {
    /**
     * The main item stack to check for the CIT.
     */
    public final ItemStack stack;

    /**
     * The item's containing world(defaults to {@link MinecraftClient#world} if null)
     */
    public final World world;

    /**
     * The item's associated living entity if present. (null if not relevant)
     */
    public final LivingEntity entity;
    public final boolean offHand;

    /**
     * Cached enchantment map from {@link #stack}.
     * @see #enchantments()
     */
    private Map<Identifier, Integer> enchantments = null;
    private Map<Function<CITContext, NbtCompound>, NbtCompound> nbtViews;
    private int stackRevision;

    public CITContext(ItemStack stack, World world, LivingEntity entity) {
        this(stack, world, entity, null);
    }

    public CITContext(ItemStack stack, World world, HeldItemContext holder, ItemDisplayContext mode) {
        this(stack, world, holder == null ? null : holder.getEntity(), mode);
    }

    public CITContext(ItemStack stack, World world, LivingEntity entity, ItemDisplayContext mode) {
        this.stack = stack;
        MinecraftClient client = world == null ? MinecraftClient.getInstance() : null;
        this.world = client == null ? world : client.world;
        this.entity = entity;
        this.offHand = entity != null && (mode == null ? entity.getOffHandStack() == stack : switch (mode) {
            case FIRST_PERSON_LEFT_HAND, THIRD_PERSON_LEFT_HAND -> entity.getMainArm() == Arm.RIGHT;
            case FIRST_PERSON_RIGHT_HAND, THIRD_PERSON_RIGHT_HAND -> entity.getMainArm() == Arm.LEFT;
            default -> false; // GUI, ground and item frames count as main hand.
        });
    }

    /** Share a read-only NBT view across rules for this evaluation only. */
    public NbtCompound nbt(Function<CITContext, NbtCompound> view) {
        revision();
        if (nbtViews == null)
            nbtViews = new IdentityHashMap<>();
        return nbtViews.computeIfAbsent(view, factory -> factory.apply(this));
    }

    int revision() {
        int current = ((CITCache.StackRevision) (Object) stack).CITReborn$getRevision();
        if (stackRevision != current) {
            stackRevision = current;
            nbtViews = null;
            enchantments = null;
        }
        return current;
    }

    /**
     * @see #enchantments
     * @return a map of this context item's enchantments
     */
    public Map<Identifier, Integer> enchantments() {
        revision();
        if (this.enchantments == null) {
            this.enchantments = new LinkedHashMap<>();
            for (Map.Entry<RegistryEntry<Enchantment>, Integer> entry : EnchantmentHelper.getEnchantments(stack).getEnchantmentEntries())
                this.enchantments.put(entry.getKey().getKey().map(RegistryKey::getValue).orElseGet(() -> Identifier.of("unregistered")), entry.getValue());
        }
        return this.enchantments;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof CITContext that &&
                Objects.equals(this.stack, that.stack) &&
                Objects.equals(this.world, that.world) &&
                Objects.equals(this.entity, that.entity) && this.offHand == that.offHand;
    }

    @Override
    public int hashCode() {
        return Objects.hash(stack, world, entity, offHand);
    }
}
