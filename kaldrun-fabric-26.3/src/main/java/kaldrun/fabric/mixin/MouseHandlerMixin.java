package kaldrun.fabric.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import kaldrun.fabric.Input;
import kaldrun.fabric.KaldrunClientMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cuenta los clics del jugador. Sólo escucha: no cambia ni repite la pulsación. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {

    @Inject(method = "onButton", at = @At("HEAD"))
    private void kaldrun$count(long window, MouseButtonInfo button, int action, CallbackInfo callback) {
        KaldrunClientMod mod = KaldrunClientMod.get();
        if (mod != null && action == InputConstants.PRESS && window == Minecraft.getInstance().getWindow().handle()) {
            mod.countClick(Input.button(button.button()));
        }
    }
}
