package kaldrun.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kaldrun.common.hud.GameView;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** Lo que cambia de una versión a otra. Esta es la de Minecraft 1.21.11. */
final class VersionCompat {

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(id("main"));

    private VersionCompat() {
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("kaldrun", path);
    }

    static boolean isDebugVisible(Minecraft minecraft) {
        return minecraft.getDebugOverlay().showDebugScreen();
    }

    static GameView.Effect effect(MobEffectInstance instance) {
        MobEffect effect = instance.getEffect().value();
        return new GameView.Effect(instance.getEffect(), effect.getDisplayName().getString(), instance.getAmplifier() + 1,
                instance.isInfiniteDuration() ? -1 : instance.getDuration(), effect.isBeneficial());
    }

    static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int red, int green, int blue,
                       int overlay, int light, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(red, green, blue, 255).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    static KeyMapping key(String name, int code) {
        return new KeyMapping(name, InputConstants.Type.KEYSYM, code, KEYS);
    }

    static String gameVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    static String biomeKey(ResourceKey<?> biome) {
        return Util.makeDescriptionId("biome", biome.identifier());
    }

    static MobEffectInstance speed(int ticks, int amplifier) {
        return new MobEffectInstance(MobEffects.SPEED, ticks, amplifier);
    }

    /** El antiguo modo de gráficos se repartió en varias opciones. Estas son las dos que más se notan. */
    static boolean isFancy(Options options) {
        return options.cutoutLeaves().get();
    }

    static void setFancy(Options options, boolean fancy) {
        options.cutoutLeaves().set(fancy);
        options.vignette().set(fancy);
    }

    /**
     * Minecraft dibuja la entidad en una imagen aparte e ignora la escala de la interfaz: se aplica aquí.
     *
     * @param feet distancia de los pies al borde inferior del recuadro
     */
    static void renderEntity(GuiGraphics graphics, int x, int y, int width, int height, int feet, int scale,
                             Quaternionf rotation, LivingEntity entity) {
        EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity)
                .createRenderState(entity, 1);
        state.lightCoords = LightTexture.FULL_BRIGHT;
        state.shadowPieces.clear();
        state.outlineColor = EntityRenderState.NO_OUTLINE;
        Vector2f from = graphics.pose().transformPosition(x, y, new Vector2f());
        Vector2f to = graphics.pose().transformPosition(x + width, y + height, new Vector2f());
        // El origen es el centro del recuadro.
        Vector3f position = new Vector3f(0, (height / 2f - feet) / scale, 0);
        graphics.submitEntityRenderState(state, scale * graphics.pose().m00(), position, rotation, null,
                Math.round(from.x), Math.round(from.y), Math.round(to.x), Math.round(to.y));
    }
}
