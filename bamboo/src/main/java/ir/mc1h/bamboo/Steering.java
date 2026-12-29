package ir.mc1h.bamboo;

/** Which movement keys walk toward a world direction while looking somewhere else. */
final class Steering {
    record Keys(boolean forward, boolean back, boolean left, boolean right) {
    }

    private Steering() {
    }

    /** The {x, z} unit direction these keys move in, or {0, 0}. */
    static double[] heading(double yaw, Keys keys) {
        double radians = Math.toRadians(yaw);
        int ahead = (keys.forward() ? 1 : 0) - (keys.back() ? 1 : 0);
        int right = (keys.right() ? 1 : 0) - (keys.left() ? 1 : 0);
        double x = -Math.sin(radians) * ahead - Math.cos(radians) * right;
        double z = Math.cos(radians) * ahead - Math.sin(radians) * right;
        double length = Math.hypot(x, z);
        return length < 1e-9 ? new double[] {0, 0} : new double[] {x / length, z / length};
    }

    static Keys toward(double yaw, double dx, double dz) {
        double relative = AimModel.wrap(AimModel.yawTo(dx, dz) - yaw);
        double side = Math.abs(relative);
        return new Keys(side < 67.5, side > 112.5,
                relative < -22.5 && relative > -157.5, relative > 22.5 && relative < 157.5);
    }
}
