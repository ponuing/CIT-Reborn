package com.ponuing.api;

import com.ponuing.cit.ActiveCITs;
import com.ponuing.cit.CIT;
import com.ponuing.cit.CITType;
import com.ponuing.cit.CITRegistry;
import com.ponuing.config.CITRebornConfig;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wrapper to facilitate metadata, registry and creation of CIT types.
 * @see #ENTRYPOINT
 * @see CITRegistry
 */
public abstract class CITTypeContainer<T extends CITType> implements CITDisposable {
    /**
     * Entrypoint for container singletons, usually kept as a static final field in the type's class.
     */
	public static final String ENTRYPOINT = "citresewn:type";

    /**
     * Associated type's class.
     */
    public final Class<T> type;

    /**
     * Method reference to the type's constructor or any other supplier of new CIT type instances.
     */
    public final Supplier<T> createType;

    /**
     * Identifier for this type to be used in the "type=" property.<br>
	 * When used in property groups the type's modid must be added to avoid conflicts with other 
	 * 3rd party types(formatted as "modid:id").
     */
    public final String id;

    /**
     * True when the container should not have any CITs loaded.
     */
    protected boolean empty = true;

    public CITTypeContainer(Class<T> type, Supplier<T> createType, String id) {
        this.type = type;
        this.createType = createType;
        this.id = id;
    }

    /** Load rules sorted by weight, then path. */
    protected abstract void load(List<CIT<T>> parsedCITs);

    /** Collect rules encoded by filenames rather than .properties files. */
    public void collectImplicitCITs(ResourceManager resources, Consumer<CIT<T>> register) { }

    /** Register (sprite ID, PNG path) pairs outside the standard atlas folders. */
    public void collectItemSprites(ResourceManager resources, BiConsumer<Identifier, Identifier> register) { }

    /** Register models before vanilla resolves dependencies. */
    public void loadModels(ResourceManager resources, ModelLoadingPlugin.Context models) { }

    /** Pass the registry's untyped list to {@link #load(List)}. */
    @SuppressWarnings("unchecked")
    public final void loadUntyped(List<?> parsedCITs) {
        if (!parsedCITs.isEmpty())
            empty = false;
        load((List<CIT<T>>) parsedCITs);
    }

    /**
     * Unloads CITs from this container.<br>
	 * Override dispose() to add more logic.
	 * @see CITDisposable#dispose()
     */
    public final void unload() {
        dispose();
        empty = true;
    }

    /**
	 * @see #empty
	 * @see CITRebornConfig#enabled
	 * @see ActiveCITs#isActive()
     * @return whether this container's associated type should work or not
     */
    public boolean active() {
        return !empty && CITRebornConfig.INSTANCE.enabled && ActiveCITs.isActive();
    }
}
