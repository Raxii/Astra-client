package kaldrun.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kaldrun.fabric.EmotePose;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Salto y giro del cuerpo entero durante un emote. Quien llama ya guarda y restaura la posición. */
@Mixin(AvatarRenderer.class)
abstract class PlayerRendererMixin {

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("HEAD"))
    private void kaldrun$root(AvatarRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo callback) {
        EmotePose.root(state.id, pose);
    }
}
