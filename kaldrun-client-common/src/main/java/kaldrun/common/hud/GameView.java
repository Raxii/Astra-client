package kaldrun.common.hud;

import java.util.List;

/** Lo que el juego ya muestra o sabe del propio jugador. No expone datos de otros jugadores. */
public interface GameView {

    enum Key { FORWARD, LEFT, BACK, RIGHT, JUMP, ATTACK, USE }

    enum Supply { IRON, GOLD, DIAMOND, EMERALD, BLOCKS, ARROWS, GOLDEN_APPLES, ENDER_PEARLS, TNT }

    /** @param maxDamage cero si no se desgasta */
    record Item(Object stack, int count, int damage, int maxDamage) {
        public int remaining() {
            return maxDamage - damage;
        }

        public int percent() {
            return maxDamage == 0 ? 100 : Math.round(100f * remaining() / maxDamage);
        }
    }

    /** @param ticks negativo si no caduca */
    record Effect(Object icon, String name, int level, int ticks, boolean beneficial) {
    }

    /** Instante en nanosegundos, sólo útil para medir intervalos. */
    long now();

    int fps();

    /** Negativo si se desconoce, por ejemplo en un mundo local. */
    int ping();

    double x();

    double y();

    double z();

    /** 0 es sur y 90 es oeste, como en Minecraft. */
    float yaw();

    String biome();

    /** Casco, pechera, pantalones, botas, mano principal y secundaria, sin huecos. */
    List<Item> equipment();

    List<Effect> effects();

    boolean pressed(Key key);

    String keyName(Key key);

    int count(Supply supply);

    Object icon(Supply supply);

    float health();

    float maxHealth();

    float absorption();

    int food();

    int armor();

    boolean sprinting();

    /** Cierto si correr está fijado aunque el jugador esté quieto. */
    boolean sprintLocked();

    boolean sneaking();

    long usedMemory();

    long maxMemory();
}
