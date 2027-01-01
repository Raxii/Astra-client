package kaldrun.fabric;

import kaldrun.common.video.VideoSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

/** Las mismas opciones que el menú de vídeo de Minecraft. */
final class GameVideoSettings implements VideoSettings {

    private boolean rebuild;

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    @Override
    public int get(Option option) {
        Options o = options();
        return switch (option) {
            case RENDER_DISTANCE -> o.renderDistance().get();
            case SIMULATION_DISTANCE -> o.simulationDistance().get();
            case ENTITY_DISTANCE -> (int) Math.round(o.entityDistanceScaling().get() * 100);
            case MAX_FPS -> o.framerateLimit().get();
            case FANCY -> Math.min(1, o.graphicsMode().get().ordinal()); // «Fabulosos» cuenta como detallados
            case CLOUDS -> o.cloudStatus().get().ordinal();
            case PARTICLES -> ((Enum<?>) o.particles().get()).ordinal();
            case SMOOTH_LIGHTING -> o.ambientOcclusion().get() ? 1 : 0;
            case ENTITY_SHADOWS -> o.entityShadows().get() ? 1 : 0;
            case BIOME_BLEND -> o.biomeBlendRadius().get();
            case VSYNC -> o.enableVsync().get() ? 1 : 0;
        };
    }

    @Override
    public void set(Option option, int value) {
        if (get(option) == value) {
            return;
        }
        Options o = options();
        switch (option) {
            case RENDER_DISTANCE -> o.renderDistance().set(value);
            case SIMULATION_DISTANCE -> o.simulationDistance().set(value);
            case ENTITY_DISTANCE -> o.entityDistanceScaling().set(value / 100.0);
            case MAX_FPS -> o.framerateLimit().set(value);
            case FANCY -> choose(o.graphicsMode(), value);
            case CLOUDS -> choose(o.cloudStatus(), value);
            case PARTICLES -> choose(o.particles(), value);
            case SMOOTH_LIGHTING -> o.ambientOcclusion().set(value == 1);
            case ENTITY_SHADOWS -> o.entityShadows().set(value == 1);
            case BIOME_BLEND -> o.biomeBlendRadius().set(value);
            case VSYNC -> o.enableVsync().set(value == 1);
        }
        rebuild |= option == Option.FANCY;
    }

    /** Las clases de estas opciones cambian de paquete entre versiones; su orden no. */
    @SuppressWarnings("unchecked")
    private static <E> void choose(OptionInstance<E> option, int index) {
        option.set((E) ((Enum<?>) option.get()).getDeclaringClass().getEnumConstants()[index]);
    }

    @Override
    public void apply() {
        if (rebuild && Minecraft.getInstance().level != null) {
            Minecraft.getInstance().levelRenderer.allChanged(); // las hojas ya dibujadas no cambian solas
        }
        rebuild = false;
        options().save();
    }
}
