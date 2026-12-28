package ir.mc1h.recorder.mixin;

import io.netty.channel.ChannelHandlerContext;
import ir.mc1h.recorder.Recorder;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class ConnectionMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void mc1hrec$onSend(Packet<?> packet, CallbackInfo info) {
        Recorder.INSTANCE.onPacket(packet);
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"))
    private void mc1hrec$onReceive(ChannelHandlerContext context, Packet<?> packet, CallbackInfo info) {
        Recorder.INSTANCE.onPacket(packet);
    }
}
