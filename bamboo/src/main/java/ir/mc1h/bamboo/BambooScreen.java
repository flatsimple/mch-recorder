package ir.mc1h.bamboo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class BambooScreen extends Screen {
    private static final int BUTTON_WIDTH = 200;
    private static final int WHITE = 0xFFFFFFFF;

    private final Converter converter;
    private final BambooMiner miner;
    private final McGame game;
    private final Settings settings;
    private final RunLog log;
    private String notice = "";

    BambooScreen(Converter converter, BambooMiner miner, McGame game, Settings settings, RunLog log) {
        super(Component.literal("mc1h Bamboo"));
        this.converter = converter;
        this.miner = miner;
        this.game = game;
        this.settings = settings;
        this.log = log;
    }

    @Override
    protected void init() {
        int x = width / 2 - BUTTON_WIDTH / 2;
        int y = height / 2 - 40;

        String toggle = converter.auto() ? "Auto: ON" : "Auto: OFF";
        addRenderableWidget(Button.builder(Component.literal(toggle), button -> {
            converter.setAuto(!converter.auto());
            settings.setAuto(converter.auto());
            rebuildWidgets();
        }).bounds(x, y, BUTTON_WIDTH, 20).build());

        String mining = miner.enabled() ? "Bamboo miner: ON" : "Bamboo miner: OFF";
        addRenderableWidget(Button.builder(Component.literal(mining), button -> {
            miner.setEnabled(!miner.enabled());
            settings.setMiner(miner.enabled());
            rebuildWidgets();
        }).bounds(x, y + 24, BUTTON_WIDTH, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Convert now"), button -> {
            converter.requestRun();
            onClose();
        }).bounds(x, y + 48, BUTTON_WIDTH, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Copy log"), button -> {
            minecraft.keyboardHandler.setClipboard(log.text());
            notice = "Log copied";
        }).bounds(x, y + 72, BUTTON_WIDTH, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
                .bounds(x, y + 96, BUTTON_WIDTH, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 68, WHITE);
        if (minecraft.player != null) {
            String counts = "Bamboo " + game.rawBamboo() + " | Compressed " + game.compressed()
                    + " | Essence " + game.essence();
            graphics.drawCenteredString(font, counts, width / 2, height / 2 - 54, WHITE);
        }
        graphics.drawCenteredString(font, notice, width / 2, height / 2 + 82, WHITE);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (BambooClient.menuKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
