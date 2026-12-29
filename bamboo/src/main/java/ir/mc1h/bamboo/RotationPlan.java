package ir.mc1h.bamboo;

/** Spreads one tick's rotation over the rendered frames, in whole mouse counts. */
final class RotationPlan {
    private static final double TICK_NANOS = 50_000_000.0;

    private int totalX;
    private int totalY;
    private int doneX;
    private int doneY;
    private double carryX;
    private double carryY;
    private long start;

    void plan(double yawDegrees, double pitchDegrees, double degreesPerCount, long now) {
        double x = yawDegrees / degreesPerCount + carryX;
        double y = pitchDegrees / degreesPerCount + carryY;
        totalX = (int) Math.round(x);
        totalY = (int) Math.round(y);
        carryX = x - totalX;
        carryY = y - totalY;
        doneX = 0;
        doneY = 0;
        start = now;
    }

    /** The {x, y} counts due at this moment and not yet applied. */
    int[] advance(long now) {
        return upTo(Math.max(0.0, Math.min(1.0, (now - start) / TICK_NANOS)));
    }

    int[] flush() {
        return upTo(1.0);
    }

    void cancel() {
        totalX = 0;
        totalY = 0;
        doneX = 0;
        doneY = 0;
        carryX = 0;
        carryY = 0;
    }

    private int[] upTo(double fraction) {
        int x = (int) Math.round(totalX * fraction) - doneX;
        int y = (int) Math.round(totalY * fraction) - doneY;
        doneX += x;
        doneY += y;
        return new int[] {x, y};
    }
}
