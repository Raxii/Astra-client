package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kaldrun.common.cosmetic.Cosmetic;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * Dibuja los cosméticos del propio jugador. Los demás no los ven: compartirlos exige un servicio en línea que
 * todavía no existe.
 */
final class CosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final RenderType TYPE = RenderType.entityCutoutNoCull(VersionCompat.id("textures/white.png"));

    private final KaldrunClientMod mod;

    CosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, KaldrunClientMod mod) {
        super(parent);
        this.mod = mod;
    }

    static void register(KaldrunClientMod mod) {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer players) {
                helper.register(new CosmeticLayer(players, mod));
            }
        });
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
            Cosmetics.animate(cosmetic, pose, age);
            Cosmetics.draw(cosmetic.model(), pose.last(), out, light);
            pose.popPose();
        }
    }
}
