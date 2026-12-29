package ir.mc1h.bamboo;

import static ir.mc1h.bamboo.SkyMineExchange.*;

/** The /tabdil automation as a tick-driven state machine. It reaches the game only through Game. */
final class Converter {
    interface Game {
        boolean screenOpen();

        /** Ticks the player has stood still and stopped breaking blocks. */
        int stillTicks();

        /** Auto Eat is eating or about to. */
        boolean eating();

        /** Title of the open server menu, or null when none is open. */
        String menuTitle();

        /** Slot of the Compress button in the open menu, or -1. */
        int findCompressButton();

        /** Slot of the recipe icon with this item id in the open menu, or -1. */
        int findRecipe(String itemId);

        int freeSlots();

        int rawBamboo();

        int compressed();

        int essence();

        void runExchangeCommand();

        void click(int slot, boolean shift);

        void closeMenu();

        void message(String text);

        void log(String text);

        void autoDisabled();
    }

    private enum State { IDLE, WAIT_STILL, WAIT_MAIN, WAIT_COMPRESSOR, NEXT, WAIT_RESULT }

    private enum Stage {
        COMPRESS(COMPRESSED_ID, RAW_PER_COMPRESSED),
        ESSENCE(ESSENCE_ID, COMPRESSED_PER_ESSENCE);

        final String recipeId;
        final int needed;

        Stage(String recipeId, int needed) {
            this.recipeId = recipeId;
            this.needed = needed;
        }
    }

    static final int SETTLE_TICKS = 5;
    /** The server kicks for inventory use while moving or mining, so wait this long after stopping. */
    static final int STILL_TICKS = 12;
    static final int STILL_TIMEOUT_TICKS = 200;
    static final int MENU_TIMEOUT_TICKS = 80;
    static final int RESULT_TIMEOUT_TICKS = 30;
    static final int COOLDOWN_TICKS = 100;
    static final int CANCEL_COOLDOWN_TICKS = 200;
    static final int MAX_MISSES = 3;
    static final int MAX_FAILED_RUNS = 3;
    static final int MAX_CLICKS_PER_RUN = 200;

    private final Game game;
    private State state = State.IDLE;
    private Stage stage;
    private boolean auto;
    private boolean manualRequested;
    private boolean useShift;
    private int ticks;
    private int stableTicks;
    private int cooldown;
    private int countBeforeClick;
    private int misses;
    private int clicks;
    private int failedRuns;
    private int essenceAtStart;

    Converter(Game game) {
        this.game = game;
    }

    boolean running() {
        return state != State.IDLE;
    }

    boolean auto() {
        return auto;
    }

    void setAuto(boolean on) {
        auto = on;
        failedRuns = 0;
        cooldown = 0;
    }

    void requestRun() {
        manualRequested = true;
    }

    /** Forget the current run without touching the game: the world or player changed. */
    void reset() {
        state = State.IDLE;
        manualRequested = false;
        cooldown = 0;
        failedRuns = 0;
    }

    void tick() {
        ticks++;
        switch (state) {
            case IDLE -> idle();
            case WAIT_STILL -> waitStill();
            case WAIT_MAIN -> waitMain();
            case WAIT_COMPRESSOR -> waitCompressor();
            case NEXT -> next();
            case WAIT_RESULT -> waitResult();
        }
    }

    private void idle() {
        if (cooldown > 0) {
            cooldown--;
            if (!manualRequested) {
                return;
            }
        }
        if (game.screenOpen() || game.eating()) {
            return;
        }
        boolean convertible = nextStage() != null;
        if (manualRequested) {
            manualRequested = false;
            if (convertible) {
                start("manual");
            } else {
                game.message("Nothing to convert (need " + RAW_PER_COMPRESSED + " bamboo or "
                        + COMPRESSED_PER_ESSENCE + " compressed)");
            }
        } else if (auto && convertible && game.freeSlots() == 0) {
            start("inventory full");
        }
    }

    private void start(String why) {
        useShift = true;
        misses = 0;
        clicks = 0;
        stage = null;
        essenceAtStart = game.essence();
        game.log("run start (" + why + ") " + counts());
        game.message("Pausing, then converting...");
        enter(State.WAIT_STILL);
    }

    private void waitStill() {
        if (!game.screenOpen() && game.stillTicks() >= STILL_TICKS) {
            game.log("standing still, sending /" + COMMAND);
            game.runExchangeCommand();
            enter(State.WAIT_MAIN);
        } else if (ticks > STILL_TIMEOUT_TICKS) {
            fail("could not stand still");
        }
    }

    private void waitMain() {
        int slot = MAIN_TITLE.equals(game.menuTitle()) ? game.findCompressButton() : -1;
        if (slot < 0 || game.stillTicks() < STILL_TICKS) {
            stableTicks = 0;
            if (ticks > MENU_TIMEOUT_TICKS) {
                fail("main menu or Compress button not found");
            }
        } else if (++stableTicks >= SETTLE_TICKS) {
            game.log("click Compress, slot " + slot);
            game.click(slot, false);
            enter(State.WAIT_COMPRESSOR);
        }
    }

    private void waitCompressor() {
        boolean ready = COMPRESSOR_TITLE.equals(game.menuTitle()) && game.findRecipe(COMPRESSED_ID) >= 0
                && game.stillTicks() >= STILL_TICKS;
        if (!ready) {
            stableTicks = 0;
            if (ticks > MENU_TIMEOUT_TICKS) {
                fail("compressor menu or bamboo recipe not found");
            }
        } else if (++stableTicks >= SETTLE_TICKS) {
            enter(State.NEXT);
        }
    }

    private void next() {
        if (!COMPRESSOR_TITLE.equals(game.menuTitle())) {
            cancel("menu was closed");
            return;
        }
        if (game.stillTicks() < STILL_TICKS) {
            stableTicks = 0;
            if (ticks > STILL_TIMEOUT_TICKS) {
                fail("player moved while the menu was open");
            }
            return;
        }
        // The server's inventory updates for the previous click must land before counting.
        if (++stableTicks < SETTLE_TICKS) {
            return;
        }
        Stage wanted = nextStage();
        if (wanted == null) {
            finish();
            return;
        }
        if (wanted != stage) {
            stage = wanted;
            misses = 0;
        }
        int slot = game.findRecipe(stage.recipeId);
        if (slot < 0) {
            if (ticks > MENU_TIMEOUT_TICKS) {
                fail("recipe icon missing: " + stage.recipeId);
            }
            return;
        }
        if (++clicks > MAX_CLICKS_PER_RUN) {
            fail("too many clicks");
            return;
        }
        countBeforeClick = input();
        game.log((useShift ? "shift-click " : "click ") + stage + ", slot " + slot + " " + counts());
        game.click(slot, useShift);
        enter(State.WAIT_RESULT);
    }

    private void waitResult() {
        if (!COMPRESSOR_TITLE.equals(game.menuTitle())) {
            cancel("menu was closed");
            return;
        }
        if (input() < countBeforeClick) {
            misses = 0;
            enter(State.NEXT);
        } else if (ticks > RESULT_TIMEOUT_TICKS) {
            if (useShift) {
                useShift = false;
                game.log("shift-click changed nothing, switching to single clicks");
                enter(State.NEXT);
            } else if (++misses >= MAX_MISSES) {
                fail("server did not convert " + stage);
            } else {
                enter(State.NEXT);
            }
        }
    }

    private Stage nextStage() {
        if (game.rawBamboo() >= Stage.COMPRESS.needed) {
            return Stage.COMPRESS;
        }
        return game.compressed() >= Stage.ESSENCE.needed ? Stage.ESSENCE : null;
    }

    private int input() {
        return stage == Stage.COMPRESS ? game.rawBamboo() : game.compressed();
    }

    private String counts() {
        return "[raw=" + game.rawBamboo() + " compressed=" + game.compressed()
                + " essence=" + game.essence() + " free=" + game.freeSlots() + "]";
    }

    private void enter(State newState) {
        state = newState;
        ticks = 0;
        stableTicks = 0;
    }

    private void finish() {
        game.closeMenu();
        failedRuns = 0;
        cooldown = COOLDOWN_TICKS;
        game.log("run done " + counts());
        game.message("Done: +" + (game.essence() - essenceAtStart) + " essence, "
                + game.compressed() + " compressed left");
        enter(State.IDLE);
    }

    private void cancel(String reason) {
        cooldown = CANCEL_COOLDOWN_TICKS;
        game.log("run cancelled: " + reason + " " + counts());
        game.message("Stopped: " + reason);
        enter(State.IDLE);
    }

    private void fail(String reason) {
        String title = game.menuTitle();
        if (MAIN_TITLE.equals(title) || COMPRESSOR_TITLE.equals(title)) {
            game.closeMenu();
        }
        cooldown = COOLDOWN_TICKS;
        game.log("run failed: " + reason + " " + counts());
        game.message("Failed: " + reason);
        enter(State.IDLE);
        if (++failedRuns >= MAX_FAILED_RUNS && auto) {
            auto = false;
            game.log("auto turned off after " + MAX_FAILED_RUNS + " failed runs");
            game.message("Auto turned OFF after " + MAX_FAILED_RUNS + " failures - send me the log");
            game.autoDisabled();
        }
    }
}
