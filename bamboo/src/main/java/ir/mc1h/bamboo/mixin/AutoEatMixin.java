package ir.mc1h.bamboo.mixin;

import ir.mc1h.bamboo.BambooClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pameska's Auto Eat (checked against pameska-client 3.2); skipped when Pameska is absent. */
@Pseudo
@Mixin(targets = "dev.pameska.client.module.impl.AutoEat", remap = false)
public abstract class AutoEatMixin {
    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void mc1h$waitForBaritone(CallbackInfo ci) {
        if (BambooClient.holdAutoEat()) {
            ci.cancel();
        }
    }
}
