package kaldrun.common.video;

/** Opciones gráficas de Minecraft. Todas como números: las de sí o no valen 1 o 0. */
public interface VideoSettings {

    enum Option {
        RENDER_DISTANCE("renderDistance", 2, 32, 1),
        SIMULATION_DISTANCE("simulationDistance", 5, 32, 1),
        ENTITY_DISTANCE("entityDistance", 50, 300, 25),
        MAX_FPS("maxFps", 30, 260, 10),
        FANCY("fancy", 0, 1, 1),
        /** 0 sin nubes, 1 rápidas, 2 detalladas. */
        CLOUDS("clouds", 0, 2, 1),
        /** 0 todas, 1 menos, 2 mínimas. */
        PARTICLES("particles", 0, 2, 1),
        SMOOTH_LIGHTING("smoothLighting", 0, 1, 1),
        ENTITY_SHADOWS("entityShadows", 0, 1, 1),
        BIOME_BLEND("biomeBlend", 0, 7, 1),
        VSYNC("vsync", 0, 1, 1);

        /** Nombre en graphics.json y en las traducciones. */
        public final String id;
        public final int min;
        public final int max;
        public final int step;

        Option(String id, int min, int max, int step) {
            this.id = id;
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public int round(float position) {
            return Math.min(max, min + Math.round(position * (max - min) / step) * step);
        }
    }

    int get(Option option);

    void set(Option option, int value);

    /** Aplica al mundo y guarda los cambios hechos. */
    void apply();
}
