package dev.xylonity.knightlib.api.registrar;

import dev.xylonity.knightlib.KnightLib;
import net.minecraft.core.Registry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ResourceDispatcher {

    private static final List<ResourceRegistry<?>> REGISTRIES = new CopyOnWriteArrayList<>();

    /**
     * Creates a ResourceRegistry for a given type and modid
     */
    public static <T> ResourceRegistry<T> create(Registry<T> type, String modid) {
        ResourceRegistry<T> reg = KnightLib.REGISTRAR.create(type, modid);
        REGISTRIES.add(reg);
        return reg;
    }

    public static void init() {
        for (ResourceRegistry<?> reg : REGISTRIES) {
            reg.init();
        }

    }

}