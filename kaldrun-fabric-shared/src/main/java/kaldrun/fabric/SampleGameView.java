package kaldrun.fabric;

import kaldrun.common.hud.GameView;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.stream.Stream;

/** Ejemplo para el editor del HUD. Nunca se usa al jugar. */
final class SampleGameView implements GameView {

    private final List<Item> equipment = Stream.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS,
            Items.IRON_BOOTS, Items.IRON_SWORD).map(ItemStack::new).map(LiveGameView::item).toList();
    private final List<Effect> effects = List.of(
            VersionCompat.effect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1800, 1)),
            VersionCompat.effect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0)));

    @Override
    public long now() {
        return System.nanoTime();
    }

    @Override
    public int fps() {
        return 144;
    }

    @Override
    public int ping() {
        return 42;
    }

    @Override
    public double x() {
        return 128;
    }

    @Override
    public double y() {
        return 64;
    }

    @Override
    public double z() {
        return -256;
    }

    @Override
    public float yaw() {
        return 180;
    }

    @Override
    public String biome() {
        return "";
    }

    @Override
    public List<Item> equipment() {
        return equipment;
    }

    @Override
    public List<Effect> effects() {
        return effects;
    }

    @Override
    public boolean pressed(Key key) {
        return false;
    }

    @Override
    public String keyName(Key key) {
        return "";
    }

    @Override
    public int count(Supply supply) {
        return 16;
    }

    @Override
    public Object icon(Supply supply) {
        return LiveGameView.supplyIcon(supply);
    }

    @Override
    public float health() {
        return 20;
    }

    @Override
    public float maxHealth() {
        return 20;
    }

    @Override
    public float absorption() {
        return 4;
    }

    @Override
    public int food() {
        return 20;
    }

    @Override
    public int armor() {
        return 15;
    }

    @Override
    public boolean sprinting() {
        return true;
    }

    @Override
    public boolean sprintLocked() {
        return true;
    }

    @Override
    public boolean sneaking() {
        return false;
    }

    @Override
    public long usedMemory() {
        return 1L << 30;
    }

    @Override
    public long maxMemory() {
        return 3L << 30;
    }
}
