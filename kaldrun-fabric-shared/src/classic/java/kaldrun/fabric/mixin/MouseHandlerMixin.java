package kaldrun.fabric.mixin;

import kaldrun.fabric.KaldrunClientMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cuenta los clics del jugador. Sólo escucha: no cambia ni repite la pulsación. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {

    @Inject(method = "onPress", at = @At("HEAD"))
    private void kaldrun$count(long window, int button, int action, int modifiers, CallbackInfo callback) {
        KaldrunClientMod mod = KaldrunClientMod.get();
        if (mod != null && action == GLFW.GLFW_PRESS && window == Minecraft.getInstance().getWindow().getWindow()) {
            mod.countClick(button);
        }
    }
}
