package ir.mc1h.bamboo;

import java.util.Random;

/**
 * Mouse-like aiming with limited speed and acceleration. Angles are Minecraft degrees: yaw 0 faces
 * +Z and grows when turning right, pitch is positive looking down.
 */
final class AimModel {
    static final double MAX_SPEED = 40.0;
    static final double MAX_ACCELERATION = 18.0;
    private static final double SPEED_NOISE = 0.08;
    private static final double TREMOR = 0.15;

    private final Random random;
    private double gain = 0.7;
    private double yawSpeed;
    private double pitchSpeed;

    AimModel(Random random) {
        this.random = random;
    }

    static double wrap(double degrees) {
        double wrapped = degrees % 360.0;
        if (wrapped >= 180.0) {
            wrapped -= 360.0;
        }
        if (wrapped < -180.0) {
            wrapped += 360.0;
        }
        return wrapped;
    }

    static double yawTo(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    static double pitchTo(double dx, double dy, double dz) {
        return -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
    }

    /** Each new target is approached a little faster or slower than the last. */
    void newTarget() {
        gain = 0.55 + random.nextDouble() * 0.3;
    }

    void stop() {
        yawSpeed = 0;
        pitchSpeed = 0;
    }

    /** The {yaw, pitch} rotation for the next tick, given the error to the aim point. */
    double[] step(double yawError, double pitchError) {
        double yawChange = yawError * gain * (1 + random.nextGaussian() * SPEED_NOISE) - yawSpeed;
        double pitchChange = pitchError * gain * (1 + random.nextGaussian() * SPEED_NOISE) - pitchSpeed;
        double change = Math.hypot(yawChange, pitchChange);
        if (change > MAX_ACCELERATION) {
            yawChange *= MAX_ACCELERATION / change;
            pitchChange *= MAX_ACCELERATION / change;
        }
        yawSpeed += yawChange;
        pitchSpeed += pitchChange;
        double speed = Math.hypot(yawSpeed, pitchSpeed);
        if (speed > MAX_SPEED) {
            yawSpeed *= MAX_SPEED / speed;
            pitchSpeed *= MAX_SPEED / speed;
        }
        return new double[] {
            yawSpeed + random.nextGaussian() * TREMOR,
            pitchSpeed + random.nextGaussian() * TREMOR
        };
    }
}
