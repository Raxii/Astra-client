package kaldrun.fabric.mixin;

import kaldrun.fabric.KaldrunClientMod;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Oculta la mira y los efectos originales cuando los sustituye un módulo. */
@Mixin(Hud.class)
abstract class GuiMixin {

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void kaldrun$crosshair(CallbackInfo callback) {
        if (KaldrunClientMod.get() != null && KaldrunClientMod.get().replacesCrosshair()) {
            callback.cancel();
        }
    }

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void kaldrun$effects(CallbackInfo callback) {
        KaldrunClientMod mod = KaldrunClientMod.get();
        if (mod != null && mod.client.effects.isEnabled() && mod.client.effects.hideVanilla.get()) {
            callback.cancel();
        }
    }
}
