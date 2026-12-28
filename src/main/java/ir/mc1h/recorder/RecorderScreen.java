package ir.mc1h.recorder;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class RecorderScreen extends Screen {
    private static final int BUTTON_WIDTH = 200;
    private static final int WHITE = 0xFFFFFFFF;

    private String notice = "";

    RecorderScreen() {
        super(Component.literal("mc1h Recorder"));
    }

    @Override
    protected void init() {
        Recorder recorder = Recorder.INSTANCE;
        int x = width / 2 - BUTTON_WIDTH / 2;
        int y = height / 2 - 34;

        String toggle = recorder.isRecording() ? "Stop recording" : "Start recording";
        addRenderableWidget(Button.builder(Component.literal(toggle), button -> {
            if (recorder.isRecording()) {
                recorder.stop(minecraft);
                notice = "Saved: " + recorder.fileName();
                rebuildWidgets();
            } else {
                recorder.start(minecraft);
                onClose();
            }
        }).bounds(x, y, BUTTON_WIDTH, 20).build());

        Button copy = Button.builder(Component.literal("Copy report"), button -> {
            String report = recorder.report();
            minecraft.keyboardHandler.setClipboard(report);
            notice = "Copied " + report.length() + " characters";
        }).bounds(x, y + 24, BUTTON_WIDTH, 20).build();
        copy.active = !recorder.isRecording() && recorder.hasReport();
        addRenderableWidget(copy);

        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
                .bounds(x, y + 48, BUTTON_WIDTH, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 62, WHITE);
        String state = Recorder.INSTANCE.isRecording() ? "Recording..." : "Idle";
        graphics.drawCenteredString(font, state, width / 2, height / 2 - 50, WHITE);
        graphics.drawCenteredString(font, notice, width / 2, height / 2 + 42, WHITE);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (RecorderClient.menuKey.matches(event)) {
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
