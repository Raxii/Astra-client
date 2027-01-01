package kaldrun.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kaldrun.common.hud.GameView;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Lo único que cambia de una versión a otra. Esta es la de Minecraft 1.21.1. */
final class VersionCompat {

    private VersionCompat() {
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("kaldrun", path);
    }

    static boolean isDebugVisible(Minecraft minecraft) {
        return minecraft.getDebugOverlay().showDebugScreen();
    }

    static GameView.Effect effect(MobEffectInstance instance) {
        MobEffect effect = instance.getEffect().value();
        return new GameView.Effect(instance.getEffect(), effect.getDisplayName().getString(), instance.getAmplifier() + 1,
                instance.isInfiniteDuration() ? -1 : instance.getDuration(), effect.isBeneficial());
    }

    @SuppressWarnings("unchecked")
    static TextureAtlasSprite effectSprite(Minecraft minecraft, Object effect) {
        return minecraft.getMobEffectTextures().get((Holder<MobEffect>) effect);
    }

    static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int red, int green, int blue,
                       int overlay, int light, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(red, green, blue, 255).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    static KeyMapping key(String name, int code) {
        return new KeyMapping(name, InputConstants.Type.KEYSYM, code, "key.categories.kaldrun");
    }

    static String gameVersion() {
        return SharedConstants.getCurrentVersion().getName();
    }

    static String biomeKey(ResourceKey<?> biome) {
        return Util.makeDescriptionId("biome", biome.location());
    }

    static MobEffectInstance speed(int ticks, int amplifier) {
        return new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, amplifier);
    }

    /** «Fabulosos» cuenta como detallados. */
    static boolean isFancy(Options options) {
        return options.graphicsMode().get() != GraphicsStatus.FAST;
    }

    static void setFancy(Options options, boolean fancy) {
        options.graphicsMode().set(fancy ? GraphicsStatus.FANCY : GraphicsStatus.FAST);
    }

    /** @param feet distancia de los pies al borde inferior del recuadro */
    static void renderEntity(GuiGraphics graphics, int x, int y, int width, int height, int feet, int scale,
                             Quaternionf rotation, LivingEntity entity) {
        InventoryScreen.renderEntityInInventory(graphics, x + width / 2, y + height - feet, scale, new Vector3f(), rotation, null, entity);
    }
}
