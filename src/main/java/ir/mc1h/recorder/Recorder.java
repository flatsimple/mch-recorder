package ir.mc1h.recorder;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class Recorder {
    public static final Recorder INSTANCE = new Recorder();

    private static final int MAX_LINES = 20_000;

    /** Either a packet or an already formatted line, kept in arrival order. */
    private record Pending(long atMillis, Packet<?> packet, String text) {
    }

    private final Queue<Pending> queue = new ConcurrentLinkedQueue<>();
    private final StringBuilder report = new StringBuilder();
    private final List<ItemStack> seenSlots = new ArrayList<>();

    private volatile boolean recording;
    private long startMillis;
    private int lineCount;
    private String lastText = "";
    private int repeats;
    private Writer file;
    private Path filePath;
    private AbstractContainerMenu watchedMenu;
    private ItemStack seenCursor = ItemStack.EMPTY;
    private boolean inventoryWasFull;

    private Recorder() {
    }

    public boolean isRecording() {
        return recording;
    }

    boolean hasReport() {
        return !report.isEmpty();
    }

    String report() {
        return report.toString();
    }

    String fileName() {
        return filePath == null ? "(file not written, use Copy)" : "mc1h-recorder/" + filePath.getFileName();
    }

    void start(Minecraft client) {
        queue.clear();
        report.setLength(0);
        seenSlots.clear();
        watchedMenu = null;
        seenCursor = ItemStack.EMPTY;
        inventoryWasFull = false;
        lineCount = 0;
        lastText = "";
        repeats = 0;
        startMillis = System.currentTimeMillis();
        openFile();

        String server = client.getCurrentServer() == null ? "singleplayer" : client.getCurrentServer().ip;
        String version = FabricLoader.getInstance().getModContainer("minecraft")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
        write("mc1h-recorder 1.0.0 | minecraft " + version + " | server " + server + " | " + LocalDateTime.now());
        recording = true;
        tell(client, "Recording started");
    }

    void stop(Minecraft client) {
        drain(client);
        recording = false;
        flushRepeats();
        write("END");
        closeFile();
        tell(client, "Recording stopped");
    }

    /** Called from the network thread and from the client thread. */
    public void onPacket(Packet<?> packet) {
        if (!recording) {
            return;
        }
        if (packet instanceof BundlePacket<?> bundle) {
            bundle.subPackets().forEach(this::onPacket);
            return;
        }
        queue.add(new Pending(System.currentTimeMillis(), packet, null));
    }

    /** Called before the client applies the click, so the slot still holds what was clicked. */
    public void onClick(Minecraft client, int containerId, int slotId, int button, ClickType type) {
        LocalPlayer player = client.player;
        if (!recording || player == null) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        String target = "outside";
        if (menu.containerId == containerId && slotId >= 0 && slotId < menu.slots.size()) {
            Slot slot = menu.slots.get(slotId);
            target = owner(slot) + " " + ItemText.describe(slot.getItem());
        }
        queue.add(new Pending(System.currentTimeMillis(), null,
                "CLICK container=" + containerId + " slot=" + slotId + " button=" + button
                        + " type=" + type.name() + " on " + target));
    }

    void tick(Minecraft client) {
        if (!recording) {
            return;
        }
        drain(client);
        watchMenu(client);
        flushFile();
    }

    private void drain(Minecraft client) {
        Pending pending;
        while ((pending = queue.poll()) != null) {
            String text = pending.text();
            if (text == null) {
                try {
                    text = PacketText.describe(client, pending.packet());
                } catch (RuntimeException e) {
                    text = "ERROR describing " + pending.packet().type() + ": " + e;
                }
            }
            if (text != null) {
                line(pending.atMillis(), text);
            }
        }
    }

    private void watchMenu(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        AbstractContainerMenu menu = player.containerMenu;
        boolean ownInventory = menu == player.inventoryMenu;
        boolean isNew = menu != watchedMenu;
        if (isNew) {
            watchedMenu = menu;
            seenSlots.clear();
            seenCursor = ItemStack.EMPTY;
            if (ownInventory) {
                line(now, "MENU own inventory");
            } else {
                String title = client.screen instanceof AbstractContainerScreen<?> screen
                        ? screen.getTitle().getString() : "-";
                line(now, "MENU container=" + menu.containerId + " type=" + menuType(menu)
                        + " title=\"" + title + "\" slots=" + menu.slots.size());
            }
        }

        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            ItemStack current = slot.getItem();
            ItemStack before = i < seenSlots.size() ? seenSlots.get(i) : ItemStack.EMPTY;
            boolean changed = !ItemStack.matches(before, current);
            if (changed) {
                // Count-only changes while mining would flood the report.
                boolean countOnly = ItemStack.isSameItemSameComponents(before, current);
                if (isNew || !ownInventory || !countOnly) {
                    line(now, "  SLOT " + i + " " + owner(slot) + " " + ItemText.describe(current));
                }
            }
            if (i < seenSlots.size()) {
                if (changed) {
                    seenSlots.set(i, current.copy());
                }
            } else {
                seenSlots.add(current.copy());
            }
        }

        ItemStack cursor = menu.getCarried();
        if (!ItemStack.matches(seenCursor, cursor)) {
            seenCursor = cursor.copy();
            line(now, "  CURSOR " + ItemText.describe(cursor));
        }

        boolean full = player.getInventory().getFreeSlot() == -1;
        if (full != inventoryWasFull) {
            inventoryWasFull = full;
            line(now, full ? "INVENTORY has no empty slot" : "INVENTORY has an empty slot again");
        }
    }

    private static String owner(Slot slot) {
        return slot.container instanceof Inventory ? "[inv " + slot.getContainerSlot() + "]" : "[menu]";
    }

    private static String menuType(AbstractContainerMenu menu) {
        try {
            return String.valueOf(BuiltInRegistries.MENU.getKey(menu.getType()));
        } catch (UnsupportedOperationException e) {
            return "untyped";
        }
    }

    private void line(long atMillis, String text) {
        if (text.equals(lastText)) {
            repeats++;
            return;
        }
        flushRepeats();
        lastText = text;
        if (lineCount < MAX_LINES) {
            write(String.format(Locale.ROOT, "+%.3f %s", (atMillis - startMillis) / 1000.0, text));
            if (++lineCount == MAX_LINES) {
                write("LIMIT reached, later events are not recorded");
            }
        }
    }

    private void flushRepeats() {
        if (repeats > 0 && lineCount < MAX_LINES) {
            write("  (previous line repeated " + repeats + " more times)");
        }
        repeats = 0;
    }

    private void write(String text) {
        report.append(text).append('\n');
        if (file != null) {
            try {
                file.write(text);
                file.write('\n');
            } catch (IOException e) {
                closeFile();
                filePath = null;
            }
        }
    }

    private void openFile() {
        closeFile();
        try {
            Path directory = FabricLoader.getInstance().getGameDir().resolve("mc1h-recorder");
            Files.createDirectories(directory);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            filePath = directory.resolve("report-" + stamp + ".txt");
            file = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            filePath = null;
        }
    }

    private void flushFile() {
        if (file != null) {
            try {
                file.flush();
            } catch (IOException e) {
                closeFile();
                filePath = null;
            }
        }
    }

    private void closeFile() {
        if (file == null) {
            return;
        }
        Writer closing = file;
        file = null;
        try {
            closing.close();
        } catch (IOException e) {
            filePath = null;
        }
    }

    private static void tell(Minecraft client, String message) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("[mc1h] " + message), true);
        }
    }
}
