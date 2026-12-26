package com.ponuing.cit;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.profiler.Profiler;
import com.ponuing.api.CITDisposable;
import com.ponuing.api.CITTypeContainer;
import com.ponuing.cit.builtin.conditions.core.*;
import com.ponuing.config.CITRebornConfig;
import com.ponuing.pack.GlobalProperties;
import com.ponuing.pack.PackParser;

import java.util.*;

/**
 * Holds and manages the currently loaded CITs.
 * @see #getActive()
 */
public class ActiveCITs { private ActiveCITs() {}
	/**
	 * @see #load(ResourceManager, Profiler)
	 * @see #getActive()
	 * @see #isActive()
	 */
    private static volatile ActiveCITs active = null;

	/**
	 * @see #isActive()
	 * @return the current active CITs manager or null if none are loaded
	 */
    public static ActiveCITs getActive() {
        return active;
    }
	
	/**
	 * @see #getActive()
	 * @return whether there are active; loaded CITs
	 */
    public static boolean isActive() {
        ActiveCITs current = active;
        return current != null && !current.cits.isEmpty();
    }

	/**
	 * Currently effective global properties merged from all loaded packs.
	 */
    public final GlobalProperties globalProperties = new GlobalProperties();

	/**
	 * All loaded CITs ordered by their type's class and their weight.
	 */
    public final Map<Class<? extends CITType>, List<CIT<?>>> cits = new IdentityHashMap<>();

	/**
	 * Attempts to load/activate CITs from packs in the given resource manager, disposing of any previously loaded CITs if present.
	 * @see PackParser#loadGlobalProperties(ResourceManager, GlobalProperties)
	 * @see GlobalProperties#callHandlers()
	 * @see PackParser#parseCITs(ResourceManager)
	 * @param resourceManager manager containing resourcepacks with possible CITs
     * @param profiler loading profiler
	 */
    public static void load(ResourceManager resourceManager, Profiler profiler) {
        CITCache.invalidateAll();
        profiler.push("citresewn:disposing");
        for (CITDisposable disposable : FabricLoader.getInstance().getEntrypoints(CITDisposable.ENTRYPOINT, CITDisposable.class))
            disposable.dispose();

        for (CITTypeContainer<? extends CITType> typeContainer : CITRegistry.TYPES.values())
            typeContainer.unload();

        if (active != null) {
            active.globalProperties.properties.replaceAll((key, value) -> Set.of());
            active.globalProperties.callHandlers();

            active = null;
        }

        if (!CITRebornConfig.INSTANCE.enabled) {
            profiler.pop();
            return;
        }

        ActiveCITs active = new ActiveCITs();

        profiler.swap("citresewn:load_global_properties");
        PackParser.loadGlobalProperties(resourceManager, active.globalProperties).callHandlers();

        profiler.swap("citresewn:load_cits");
        List<CIT<?>> cits = PackParser.parseCITs(resourceManager);

        FallbackCondition.apply(cits);

        for (CIT<?> cit : cits)
            active.cits.computeIfAbsent(cit.type.getClass(), type -> new ArrayList<>()).add(cit);

        for (Map.Entry<Class<? extends CITType>, List<CIT<?>>> entry : active.cits.entrySet()) {
            WeightCondition.apply(entry.getValue());

            for (CITTypeContainer<? extends CITType> typeContainer : CITRegistry.TYPES.values())
                if (typeContainer.type == entry.getKey()) {
                    typeContainer.loadUntyped(entry.getValue());
                    break;
                }
        }

        profiler.pop();

        // Even a pack with only cit.properties needs its handlers reset on the next reload.
        if (!cits.isEmpty() || !active.globalProperties.properties.isEmpty())
            ActiveCITs.active = active;
    }
}
