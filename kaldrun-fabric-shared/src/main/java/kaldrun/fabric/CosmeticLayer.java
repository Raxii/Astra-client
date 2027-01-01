package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kaldrun.common.cosmetic.Cosmetic;
import kaldrun.common.cosmetic.CosmeticModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Dibuja los cosméticos del propio jugador. Los demás no los ven: compartirlos exige un servicio en línea que
 * todavía no existe.
 */
final class CosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final RenderType TYPE = RenderType.entityCutoutNoCull(VersionCompat.id("textures/white.png"));
    private static final float DEGREES_PER_TICK = 1.6f;

    private final KaldrunClientMod mod;

    CosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, KaldrunClientMod mod) {
        super(parent);
        this.mod = mod;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (player != Minecraft.getInstance().player || player.isInvisible() || mod.client.wardrobe.worn().isEmpty()) {
            return;
        }
        VertexConsumer out = buffers.getBuffer(TYPE);
        for (Cosmetic cosmetic : mod.client.wardrobe.worn()) {
            ModelPart anchor = cosmetic.slot() == Cosmetic.Slot.HEAD ? getParentModel().head : getParentModel().body;
            pose.pushPose();
            anchor.translateAndRotate(pose);
            // El modelo del jugador tiene el eje Y hacia abajo y mira hacia -Z; los nuestros, al revés.
            pose.mulPose(Axis.XP.rotationDegrees(180));
            animate(cosmetic, pose, age);
            draw(cosmetic.model(), pose.last(), out, light);
            pose.popPose();
        }
    }

    private static void animate(Cosmetic cosmetic, PoseStack pose, float age) {
        switch (cosmetic.id()) {
            case "orbital_halo" -> {
                pose.translate(0, Math.sin(age * 0.08) * 0.015, 0);
                pose.mulPose(Axis.YP.rotationDegrees(age * DEGREES_PER_TICK));
            }
            case "ringed_companion" -> pose.translate(0, Math.sin(age * 0.07) * 0.06, 0);
            default -> { }
        }
    }

    private static void draw(CosmeticModel model, PoseStack.Pose pose, VertexConsumer out, int light) {
        for (CosmeticModel.Part part : model.parts()) {
            int brightness = part.glows() ? LightTexture.FULL_BRIGHT : light;
            float[] v = part.vertices();
            for (int i = 0; i < v.length; i += 18) {
                for (int corner = 0; corner < 4; corner++) { // Minecraft dibuja cuadriláteros: se repite el último vértice
                    int at = i + Math.min(corner, 2) * 6;
                    VersionCompat.vertex(out, pose, v[at], v[at + 1], v[at + 2], part.red(), part.green(), part.blue(),
                            OverlayTexture.NO_OVERLAY, brightness, v[at + 3], v[at + 4], v[at + 5]);
                }
            }
        }
    }

    static void tickTrail(String trail, LocalPlayer player) {
        ParticleOptions particle = switch (trail) {
            case "stars" -> ParticleTypes.END_ROD;
            case "amethyst" -> ParticleTypes.WITCH;
            case "snow" -> ParticleTypes.SNOWFLAKE;
            case "notes" -> ParticleTypes.NOTE;
            default -> null;
        };
        double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
        if (particle != null && player.tickCount % 3 == 0 && speed > 0.05 && !player.isInvisible()
                && !Minecraft.getInstance().isPaused()) {
            player.level().addParticle(particle, player.getRandomX(0.4), player.getY() + 0.12, player.getRandomZ(0.4),
                    0, 0.01, 0);
        }
    }
}
