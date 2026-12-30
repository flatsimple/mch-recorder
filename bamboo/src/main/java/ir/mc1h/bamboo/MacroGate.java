package ir.mc1h.bamboo;

/**
 * Decides, once per macro playback tick, whether that tick is held back. A held tick is not
 * consumed, so playback continues from the same frame afterwards.
 */
final class MacroGate {
    /** Longest wait for a jump or fall to finish before holding anyway. */
    static final int LANDING_TIMEOUT_TICKS = 40;
    private static final int SEEN_TICKS = 2;

    private boolean held;
    private int airTicks;
    private int seen;

    /** @param wanted something needs the player still; @param grounded not mid jump or fall */
    boolean hold(boolean wanted, boolean grounded) {
        seen = SEEN_TICKS;
        if (!wanted) {
            held = false;
            airTicks = 0;
        } else if (!held) {
            held = grounded || ++airTicks > LANDING_TIMEOUT_TICKS;
        }
        return held;
    }

    /** Once per client tick, so a stopped macro is forgotten. */
    void tick() {
        if (seen > 0 && --seen == 0) {
            held = false;
            airTicks = 0;
        }
    }

    /** A macro is running and has not been held back yet. */
    boolean moving() {
        return seen > 0 && !held;
    }

    void reset() {
        held = false;
        airTicks = 0;
        seen = 0;
    }
}
