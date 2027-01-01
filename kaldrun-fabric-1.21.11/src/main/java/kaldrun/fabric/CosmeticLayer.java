package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kaldrun.common.cosmetic.Cosmetic;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * Dibuja los cosméticos del propio jugador. Los demás no los ven: compartirlos exige un servicio en línea que
 * todavía no existe.
 */
final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final RenderType TYPE = RenderTypes.entityCutoutNoCull(VersionCompat.id("textures/white.png"));

    private final KaldrunClientMod mod;

    CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, KaldrunClientMod mod) {
        super(parent);
        this.mod = mod;
    }

    static void register(KaldrunClientMod mod) {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> players) {
                helper.register(new CosmeticLayer(players, mod));
            }
        });
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state, float yaw, float pitch) {
        var player = Minecraft.getInstance().player;
        if (player == null || state.id != player.getId() || state.isInvisible) {
            return;
        }
        for (Cosmetic cosmetic : mod.client.wardrobe.worn()) {
            ModelPart anchor = cosmetic.slot() == Cosmetic.Slot.HEAD ? getParentModel().head : getParentModel().body;
            pose.pushPose();
            anchor.translateAndRotate(pose);
            // El modelo del jugador tiene el eje Y hacia abajo y mira hacia -Z; los nuestros, al revés.
            pose.mulPose(Axis.XP.rotationDegrees(180));
            Cosmetics.animate(cosmetic, pose, state.ageInTicks);
            nodes.submitCustomGeometry(pose, TYPE, (at, out) -> Cosmetics.draw(cosmetic.model(), at, out, light));
            pose.popPose();
        }
    }
}
