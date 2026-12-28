package ir.mc1h.recorder;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.phys.EntityHitResult;

/** Turns the packets worth recording into one report line; null means "skip". */
final class PacketText {
    private PacketText() {
    }

    static String describe(Minecraft client, Packet<?> packet) {
        if (packet instanceof ServerboundChatCommandPacket p) {
            return "SEND command " + Redactor.command(p.command());
        }
        if (packet instanceof ServerboundChatCommandSignedPacket p) {
            return "SEND command " + Redactor.command(p.command());
        }
        if (packet instanceof ServerboundChatPacket p) {
            String message = p.message();
            return "SEND chat " + (message.startsWith("/") ? Redactor.command(message) : message);
        }
        if (packet instanceof ServerboundContainerClosePacket p) {
            return "SEND close container=" + p.getContainerId();
        }
        if (packet instanceof ServerboundContainerButtonClickPacket p) {
            return "SEND menu-button container=" + p.containerId() + " button=" + p.buttonId();
        }
        if (packet instanceof ServerboundUseItemPacket p) {
            return "SEND use-item hand=" + p.getHand();
        }
        if (packet instanceof ServerboundUseItemOnPacket p) {
            BlockPos pos = p.getHitResult().getBlockPos();
            String block = client.level == null ? "?"
                    : BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(pos).getBlock()).toString();
            return "SEND use-on-block hand=" + p.getHand() + " block=" + block + " pos=" + pos.toShortString();
        }
        if (packet instanceof ServerboundInteractPacket) {
            if (client.hitResult instanceof EntityHitResult hit) {
                return "SEND entity-interact type="
                        + BuiltInRegistries.ENTITY_TYPE.getKey(hit.getEntity().getType())
                        + " name=\"" + hit.getEntity().getName().getString() + '"';
            }
            return "SEND entity-interact";
        }
        if (packet instanceof ServerboundPlayerActionPacket p) {
            return switch (p.getAction()) {
                case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND -> "SEND player-action " + p.getAction();
                default -> null;
            };
        }
        if (packet instanceof ServerboundSetCarriedItemPacket p) {
            return "SEND hotbar-slot " + p.getSlot();
        }
        if (packet instanceof ServerboundRenameItemPacket p) {
            return "SEND anvil-text " + p.getName();
        }
        if (packet instanceof ServerboundSignUpdatePacket p) {
            return "SEND sign-text " + String.join(" | ", p.getLines());
        }
        if (packet instanceof ServerboundCustomClickActionPacket p) {
            String id = p.id().toString();
            String payload = String.valueOf(p.payload());
            if (Redactor.looksLikeAuth(id) || Redactor.looksLikeAuth(payload)) {
                payload = "<redacted>";
            }
            return "SEND dialog-action id=" + id + " payload=" + ItemText.clip(payload);
        }

        if (packet instanceof ClientboundOpenScreenPacket p) {
            return "RECV open-screen container=" + p.getContainerId()
                    + " type=" + BuiltInRegistries.MENU.getKey(p.getType())
                    + " title=\"" + p.getTitle().getString() + '"';
        }
        if (packet instanceof ClientboundContainerClosePacket p) {
            return "RECV close-screen container=" + p.getContainerId();
        }
        if (packet instanceof ClientboundSystemChatPacket p) {
            return (p.overlay() ? "RECV actionbar " : "RECV message ")
                    + p.content().getString() + clickCommands(p.content());
        }
        if (packet instanceof ClientboundSetActionBarTextPacket p) {
            return "RECV actionbar " + p.text().getString();
        }
        if (packet instanceof ClientboundSetTitleTextPacket p) {
            return "RECV title " + p.text().getString();
        }
        if (packet instanceof ClientboundSetSubtitleTextPacket p) {
            return "RECV subtitle " + p.text().getString();
        }
        if (packet instanceof ClientboundShowDialogPacket p) {
            return "RECV dialog " + ItemText.clip(String.valueOf(p.dialog()));
        }
        return null;
    }

    private static String clickCommands(Component message) {
        StringBuilder commands = new StringBuilder();
        for (Component part : message.toFlatList()) {
            if (part.getStyle().getClickEvent() instanceof ClickEvent.RunCommand run) {
                commands.append(" [click runs ").append(Redactor.command(run.command())).append(']');
            }
        }
        return commands.toString();
    }
}
