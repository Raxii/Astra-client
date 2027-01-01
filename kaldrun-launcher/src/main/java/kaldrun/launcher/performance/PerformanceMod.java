package kaldrun.launcher.performance;

import java.util.List;

/**
 * Mod de optimización conocido. El launcher no incluye ninguno: los descarga de Modrinth, donde los publican sus
 * autores, y cada uno conserva su licencia.
 *
 * @param project     identificador permanente en Modrinth
 * @param recommended si se usa salvo que el jugador lo quite
 */
public record PerformanceMod(String project, String slug, String name, String license, String purpose,
                             boolean recommended) {

    public static final String SODIUM = "AANobbMI";
    public static final String IRIS = "YL57xq9U";
    public static final String FABRIC_API = "P7dR8mSH";

    private static final String MORE_CULLING = "51shyZVL";
    private static final String CLOTH_CONFIG = "9s6osm5g";

    /** Bibliotecas que necesita aunque su autor no siempre lo indique en Modrinth. */
    List<String> undeclared() {
        return project.equals(MORE_CULLING) ? List.of(CLOTH_CONFIG) : List.of();
    }

    public static final List<PerformanceMod> ALL = List.of(
            new PerformanceMod(SODIUM, "sodium", "Sodium", "Polyform Shield 1.0.0",
                    "Sustituye el motor gráfico. Es el que más FPS aporta.", true),
            new PerformanceMod("gvQqBUqZ", "lithium", "Lithium", "LGPL 3.0",
                    "Aligera la lógica del juego sin cambiar su comportamiento.", true),
            new PerformanceMod("uXXizFIs", "ferrite-core", "FerriteCore", "MIT",
                    "Reduce la memoria que ocupan los bloques y modelos.", true),
            new PerformanceMod("5ZwdcRci", "immediatelyfast", "ImmediatelyFast", "LGPL 3.0",
                    "Acelera el dibujo de textos, HUD y entidades.", true),
            new PerformanceMod("NNAgCjsB", "entityculling", "Entity Culling", "tr7zw Protective License",
                    "No dibuja jugadores ni cofres ocultos tras una pared.", true),
            new PerformanceMod(MORE_CULLING, "moreculling", "More Culling", "GPL 3.0",
                    "No dibuja caras de bloques que no se ven.", true),
            new PerformanceMod("nmDcB62a", "modernfix", "ModernFix", "LGPL 3.0",
                    "Abre antes el juego y ahorra memoria.", true),
            new PerformanceMod("LQ3K71Q1", "dynamic-fps", "Dynamic FPS", "MIT",
                    "Baja el consumo cuando la ventana está en segundo plano.", true),
            new PerformanceMod("g96Z4WVZ", "badoptimizations", "BadOptimizations", "ISC",
                    "Evita repetir cálculos de luz y cielo que no han cambiado.", true),
            new PerformanceMod("fQEb0iXm", "krypton", "Krypton", "LGPL 3.0",
                    "Aligera las comunicaciones con el servidor.", true),
            new PerformanceMod("PtjYWJkn", "sodium-extra", "Sodium Extra", "LGPL 3.0",
                    "Añade opciones para apagar animaciones y partículas concretas.", true),
            new PerformanceMod(IRIS, "iris", "Iris", "LGPL 3.0",
                    "Permite usar shaders. Reduce los FPS cuando están activos.", false));
}
