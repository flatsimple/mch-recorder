package ir.mc1h.bamboo.mixin;

import ir.mc1h.bamboo.BambooClient;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pameska's macro playback (checked against pameska-client 3.2); skipped when Pameska is absent. */
@Pseudo
@Mixin(targets = "dev.pameska.client.module.impl.Macro", remap = false)
public abstract class MacroMixin {
    @Unique
    private boolean mc1h$held;

    @Inject(method = "onPreTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void mc1h$holdPlayback(CallbackInfo ci) {
        boolean hold = BambooClient.holdMacro(this);
        if (hold) {
            // Once, so the keys the last frame pressed do not stay down.
            if (!mc1h$held) {
                KeyMapping.releaseAll();
            }
            ci.cancel();
        }
        mc1h$held = hold;
    }
}
