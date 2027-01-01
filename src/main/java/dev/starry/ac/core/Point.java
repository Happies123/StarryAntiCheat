package dev.starry.ac.core;

public final class Point {
    private static final float[] SIN_TABLE = new float[65536];

    static {
        for (int i = 0; i < 65536; i++) {
            SIN_TABLE[i] = (float) Math.sin((double) i * Math.PI * 2.0D / 65536.0D);
        }
    }

    public final double x;
    public final double y;
    public final double z;

    public Point(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double distanceSquared(Point other) {
        double deltaX = x - other.x;
        double deltaY = y - other.y;
        double deltaZ = z - other.z;
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }

    public Point add(double deltaX, double deltaY, double deltaZ) {
        return new Point(x + deltaX, y + deltaY, z + deltaZ);
    }

    public static Point direction(float yaw, float pitch) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double horizontal = Math.cos(pitchRad);
        return new Point(-Math.sin(yawRad) * horizontal, -Math.sin(pitchRad), Math.cos(yawRad) * horizontal);
    }

    public static Point directionVanilla(float yaw, float pitch, boolean legacy) {
        if (legacy) {
            float f = mcCos(-yaw * 0.017453292F - (float) Math.PI);
            float f1 = mcSin(-yaw * 0.017453292F - (float) Math.PI);
            float f2 = -mcCos(-pitch * 0.017453292F);
            float f3 = mcSin(-pitch * 0.017453292F);
            return new Point(f1 * f2, f3, f * f2);
        }
        float f = pitch * ((float) Math.PI / 180.0F);
        float f1 = -yaw * ((float) Math.PI / 180.0F);
        float f2 = mcCos(f1);
        float f3 = mcSin(f1);
        float f4 = mcCos(f);
        float f5 = mcSin(f);
        return new Point(f3 * f4, -f5, f2 * f4);
    }

    private static float mcSin(float value) {
        return SIN_TABLE[(int) (value * 10430.378F) & 65535];
    }

    private static float mcCos(float value) {
        return SIN_TABLE[(int) (value * 10430.378F + 16384.0F) & 65535];
    }

    public boolean valid() {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Math.abs(x) <= 3.2E7 && Math.abs(z) <= 3.2E7 && Math.abs(y) <= 2.0E7;
    }
}
