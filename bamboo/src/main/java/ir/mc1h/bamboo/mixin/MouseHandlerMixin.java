package ir.mc1h.bamboo.mixin;

import ir.mc1h.bamboo.BambooClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns the miner's aim between ticks, at the same point the real mouse does. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"), require = 0)
    private void mc1h$aimFrame(CallbackInfo ci) {
        BambooClient.onFrame();
    }
}
