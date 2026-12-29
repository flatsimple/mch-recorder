package ir.mc1h.bamboo;

import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Converter.Game on the live client. Counts cover the 36 hotbar and main inventory slots. */
final class McGame implements Converter.Game {
    private static final int PLAYER_SLOTS = 36;

    private final Minecraft client;
    private final RunLog log;
    private final Settings settings;

    private final Companions companions;

    McGame(Minecraft client, RunLog log, Settings settings, Companions companions) {
        this.client = client;
        this.log = log;
        this.settings = settings;
        this.companions = companions;
    }

    private AbstractContainerScreen<?> serverMenuScreen() {
        if (client.screen instanceof AbstractContainerScreen<?> screen
                && !(screen instanceof InventoryScreen)
                && !(screen instanceof CreativeModeInventoryScreen)) {
            return screen;
        }
        return null;
    }

    @Override
    public boolean screenOpen() {
        return client.screen != null;
    }

    @Override
    public int stillTicks() {
        return companions.stillTicks();
    }

    @Override
    public boolean eating() {
        return companions.eating();
    }

    @Override
    public String menuTitle() {
        AbstractContainerScreen<?> screen = serverMenuScreen();
        return screen == null ? null : ChatFormatting.stripFormatting(screen.getTitle().getString());
    }

    @Override
    public int findCompressButton() {
        return findMenuSlot(stack -> stack.is(Items.ANVIL) && SkyMineExchange.COMPRESS_BUTTON_NAME.equals(
                ChatFormatting.stripFormatting(stack.getHoverName().getString())));
    }

    @Override
    public int findRecipe(String itemId) {
        return findMenuSlot(stack -> itemId.equals(itemId(stack)));
    }

    /** Searches the menu's own slots, not the player inventory that follows them. */
    private int findMenuSlot(Predicate<ItemStack> wanted) {
        AbstractContainerScreen<?> screen = serverMenuScreen();
        if (screen == null) {
            return -1;
        }
        AbstractContainerMenu menu = screen.getMenu();
        for (int slot = 0; slot < menu.slots.size() - PLAYER_SLOTS; slot++) {
            ItemStack stack = menu.slots.get(slot).getItem();
            if (!stack.isEmpty() && wanted.test(stack)) {
                return slot;
            }
        }
        return -1;
    }

    private static String itemId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return "";
        }
        return data.copyTag()
                .getCompoundOrEmpty(SkyMineExchange.DATA_ROOT)
                .getStringOr(SkyMineExchange.ITEM_ID_KEY, "");
    }

    private int count(Predicate<ItemStack> wanted) {
        Inventory inventory = client.player.getInventory();
        int total = 0;
        for (int slot = 0; slot < PLAYER_SLOTS; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && wanted.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Override
    public int freeSlots() {
        Inventory inventory = client.player.getInventory();
        int free = 0;
        for (int slot = 0; slot < PLAYER_SLOTS; slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                free++;
            }
        }
        return free;
    }

    @Override
    public int rawBamboo() {
        // The compressed item is also a bamboo block; only the plain one carries no server item id.
        return count(stack -> stack.is(Items.BAMBOO_BLOCK) && itemId(stack).isEmpty());
    }

    @Override
    public int compressed() {
        return count(stack -> SkyMineExchange.COMPRESSED_ID.equals(itemId(stack)));
    }

    @Override
    public int essence() {
        return count(stack -> SkyMineExchange.ESSENCE_ID.equals(itemId(stack)));
    }

    @Override
    public void runExchangeCommand() {
        client.player.connection.sendCommand(SkyMineExchange.COMMAND);
    }

    @Override
    public void click(int slot, boolean shift) {
        AbstractContainerScreen<?> screen = serverMenuScreen();
        if (screen != null) {
            client.gameMode.handleInventoryMouseClick(screen.getMenu().containerId, slot, 0,
                    shift ? ClickType.QUICK_MOVE : ClickType.PICKUP, client.player);
        }
    }

    @Override
    public void closeMenu() {
        if (serverMenuScreen() != null) {
            client.player.closeContainer();
        }
    }

    @Override
    public void message(String text) {
        client.player.displayClientMessage(Component.literal("[mc1h] " + text), true);
    }

    @Override
    public void log(String text) {
        log.add(text);
    }

    @Override
    public void autoDisabled() {
        settings.setAuto(false);
    }
}
