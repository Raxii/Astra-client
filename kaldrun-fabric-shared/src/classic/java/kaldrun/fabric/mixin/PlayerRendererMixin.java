package kaldrun.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kaldrun.fabric.EmotePose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Salto y giro del cuerpo entero durante un emote. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {

    private static final String RENDER = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FF"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void kaldrun$push(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose,
                              MultiBufferSource buffers, int light, CallbackInfo callback) {
        pose.pushPose();
        EmotePose.root(player.getId(), pose);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void kaldrun$pop(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose,
                             MultiBufferSource buffers, int light, CallbackInfo callback) {
        pose.popPose();
    }
}
