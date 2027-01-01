package kaldrun.fabric;

import kaldrun.common.hud.GameView;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/** Lee el estado del propio jugador. Sólo se usa con un mundo abierto. */
final class LiveGameView implements GameView {

    private static final Map<Supply, net.minecraft.world.item.Item> ICONS = Map.of(
            Supply.IRON, Items.IRON_INGOT, Supply.GOLD, Items.GOLD_INGOT, Supply.DIAMOND, Items.DIAMOND,
            Supply.EMERALD, Items.EMERALD, Supply.BLOCKS, GameAccess.whiteWool(), Supply.ARROWS, Items.ARROW,
            Supply.GOLDEN_APPLES, Items.GOLDEN_APPLE, Supply.ENDER_PEARLS, Items.ENDER_PEARL, Supply.TNT, Items.TNT);
    private static final List<EquipmentSlot> ARMOR =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final Map<Supply, ItemStack> STACKS = new EnumMap<>(Supply.class);

    static Object supplyIcon(Supply supply) {
        return STACKS.computeIfAbsent(supply, s -> new ItemStack(ICONS.get(s)));
    }

    private static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    private static LocalPlayer player() {
        return minecraft().player;
    }

    @Override
    public long now() {
        return System.nanoTime();
    }

    @Override
    public int fps() {
        return minecraft().getFps();
    }

    @Override
    public int ping() {
        if (minecraft().hasSingleplayerServer() || minecraft().getConnection() == null) {
            return -1;
        }
        PlayerInfo info = minecraft().getConnection().getPlayerInfo(player().getUUID());
        int latency = info == null ? -1 : info.getLatency();
        ServerData server = minecraft().getCurrentServer();
        // Algunas redes envían siempre 0 o 1. Entonces vale más la medida de la lista de servidores.
        return latency <= 1 && server != null && server.ping > 1 ? (int) server.ping : latency;
    }

    @Override
    public double x() {
        return player().getX();
    }

    @Override
    public double y() {
        return player().getY();
    }

    @Override
    public double z() {
        return player().getZ();
    }

    @Override
    public float yaw() {
        return player().getYRot();
    }

    @Override
    public String biome() {
        return player().level().getBiome(player().blockPosition()).unwrapKey()
                .map(k -> net.minecraft.client.resources.language.I18n.get(VersionCompat.biomeKey(k)))
                .orElse("");
    }

    @Override
    public List<Item> equipment() {
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR) {
            stacks.add(player().getItemBySlot(slot));
        }
        stacks.add(player().getMainHandItem());
        stacks.add(player().getOffhandItem());
        return stacks.stream().filter(s -> !s.isEmpty()).map(LiveGameView::item).toList();
    }

    static Item item(ItemStack stack) {
        return new Item(stack, stack.getCount(), stack.getDamageValue(), stack.getMaxDamage());
    }

    @Override
    public List<Effect> effects() {
        return player().getActiveEffects().stream().filter(MobEffectInstance::showIcon)
                .map(VersionCompat::effect).sorted(Comparator.comparing(Effect::name)).toList();
    }

    private static KeyMapping mapping(Key key) {
        Options options = minecraft().options;
        return switch (key) {
            case FORWARD -> options.keyUp;
            case LEFT -> options.keyLeft;
            case BACK -> options.keyDown;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case ATTACK -> options.keyAttack;
            case USE -> options.keyUse;
        };
    }

    @Override
    public boolean pressed(Key key) {
        return mapping(key).isDown();
    }

    @Override
    public String keyName(Key key) {
        return mapping(key).getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
    }

    private static Predicate<ItemStack> matcher(Supply supply) {
        return switch (supply) {
            case BLOCKS -> s -> s.getItem() instanceof BlockItem && !s.is(Items.TNT);
            case ARROWS -> s -> s.is(Items.ARROW) || s.is(Items.TIPPED_ARROW) || s.is(Items.SPECTRAL_ARROW);
            case GOLDEN_APPLES -> s -> s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE);
            default -> s -> s.is(ICONS.get(supply));
        };
    }

    @Override
    public int count(Supply supply) {
        Predicate<ItemStack> matches = matcher(supply);
        int count = 0;
        for (int i = 0; i < player().getInventory().getContainerSize(); i++) {
            ItemStack stack = player().getInventory().getItem(i);
            if (!stack.isEmpty() && matches.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    @Override
    public Object icon(Supply supply) {
        return supplyIcon(supply);
    }

    @Override
    public float health() {
        return player().getHealth();
    }

    @Override
    public float maxHealth() {
        return player().getMaxHealth();
    }

    @Override
    public float absorption() {
        return player().getAbsorptionAmount();
    }

    @Override
    public int food() {
        return player().getFoodData().getFoodLevel();
    }

    @Override
    public int armor() {
        return player().getArmorValue();
    }

    @Override
    public boolean sprinting() {
        return player().isSprinting();
    }

    @Override
    public boolean sprintLocked() {
        return minecraft().options.toggleSprint().get() && minecraft().options.keySprint.isDown();
    }

    @Override
    public boolean sneaking() {
        return player().isShiftKeyDown();
    }

    @Override
    public long usedMemory() {
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    @Override
    public long maxMemory() {
        return Runtime.getRuntime().maxMemory();
    }
}
