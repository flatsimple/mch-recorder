package ir.mc1h.recorder.mixin;

import ir.mc1h.recorder.Recorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "handleInventoryMouseClick", at = @At("HEAD"))
    private void mc1hrec$onClick(int containerId, int slotId, int button, ClickType type, Player player,
            CallbackInfo info) {
        Recorder.INSTANCE.onClick(Minecraft.getInstance(), containerId, slotId, button, type);
    }
}
