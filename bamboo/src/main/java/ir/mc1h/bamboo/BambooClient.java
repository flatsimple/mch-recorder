package ir.mc1h.bamboo;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class BambooClient implements ClientModInitializer {
    static KeyMapping menuKey;

    private final RunLog log = new RunLog();
    private Settings settings;
    private Converter converter;
    private McGame game;
    private LocalPlayer player;
    private Companions companions;
    private BambooMiner miner;
    private static BambooClient instance;

    /** Asked by the Auto Eat mixin: keep it from starting until everything else has stopped. */
    public static boolean holdAutoEat() {
        BambooClient self = instance;
        return self != null && self.converter != null
                && self.companions.holdAutoEat(self.converter.running());
    }

    /** Asked by the macro mixin: hold this playback tick while converting or eating. */
    public static boolean holdMacro(Object module) {
        BambooClient self = instance;
        return self != null && self.converter != null
                && self.companions.holdMacro(module, self.converter.running());
    }

    /** Called every rendered frame by the mouse mixin. */
    public static void onFrame() {
        BambooClient self = instance;
        if (self != null && self.miner != null) {
            self.miner.frame();
        }
    }

    @Override
    public void onInitializeClient() {
        instance = this;
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("mc1hbamboo", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.mc1hbamboo.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        settings = new Settings(log);

        ClientTickEvents.START_CLIENT_TICK.register(minecraft -> {
            if (miner != null) {
                miner.startTick();
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && converter != null && converter.running()) {
                String text = ChatFormatting.stripFormatting(message.getString());
                if (text.contains("Tabdil") || text.contains("Pishniyaz") || text.startsWith("- ")) {
                    log.add("server: " + text);
                }
            }
        });
    }

    private void tick(Minecraft client) {
        if (converter == null) {
            companions = new Companions(client, log);
            game = new McGame(client, log, settings, companions);
            converter = new Converter(game);
            converter.setAuto(settings.loadAuto());
            miner = new BambooMiner(client, log, companions.baritone());
            miner.setEnabled(settings.loadMiner());
        }
        if (client.player == null || client.gameMode == null) {
            player = null;
            converter.reset();
            miner.reset();
            companions.reset();
            return;
        }
        if (client.player != player) {
            player = client.player;
            converter.reset();
            miner.reset();
            companions.reset();
        }
        while (menuKey.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new BambooScreen(converter, miner, game, settings, log));
            }
        }
        companions.beforeConverter(converter.running());
        converter.tick();
        miner.endTick(converter.running() || companions.eating());
        companions.afterConverter(converter.running(), miner.engaged());
    }
}
