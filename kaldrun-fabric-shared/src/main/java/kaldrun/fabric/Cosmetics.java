package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kaldrun.common.cosmetic.Cosmetic;
import kaldrun.common.cosmetic.CosmeticModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

/** Movimiento, geometría y estela de los cosméticos. {@code CosmeticLayer} los coloca sobre el jugador. */
final class Cosmetics {

    private static final float DEGREES_PER_TICK = 1.6f;

    private Cosmetics() {
    }

    static void animate(Cosmetic cosmetic, PoseStack pose, float age) {
        switch (cosmetic.id()) {
            case "orbital_halo" -> {
                pose.translate(0, Math.sin(age * 0.08) * 0.015, 0);
                pose.mulPose(Axis.YP.rotationDegrees(age * DEGREES_PER_TICK));
            }
            case "ringed_companion" -> pose.translate(0, Math.sin(age * 0.07) * 0.06, 0);
            default -> { }
        }
    }

    static void draw(CosmeticModel model, PoseStack.Pose pose, VertexConsumer out, int light) {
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
