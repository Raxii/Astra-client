package kaldrun.fabric.mixin;

import kaldrun.fabric.EmotePose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El propio juego restaura el modelo en cada cuadro, y mangas y chaqueta siguen solas al cuerpo. */
@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void kaldrun$emote(AvatarRenderState state, CallbackInfo callback) {
        EmotePose.model(state.id, (PlayerModel) (Object) this);
    }
}
