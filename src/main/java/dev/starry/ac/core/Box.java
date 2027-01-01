package dev.starry.ac.core;
 public final class Box {
    public final double x0, y0, z0, x1, y1, z1;
    public Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.x0 = minX;
        this.y0 = minY;
        this.z0 = minZ;
        this.x1 = maxX;
        this.y1 = maxY;
        this.z1 = maxZ;
    }
    public static Box block(int blockX, int blockY, int blockZ) {
        return new Box(blockX, blockY, blockZ, blockX + 1.0, blockY + 1.0, blockZ + 1.0);
    }
    public Point center() {
        return new Point((x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5);
    }
    public double distance(Point point) {
        double dx = Math.max(0.0, Math.max(x0 - point.x, point.x - x1));
        double dy = Math.max(0.0, Math.max(y0 - point.y, point.y - y1));
        double dz = Math.max(0.0, Math.max(z0 - point.z, point.z - z1));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    public boolean intersects(Point origin, Point direction, double maxReach, double expandAmount) {
        return rayDistance(origin, direction, maxReach, expandAmount) <= maxReach;
    }
     public double rayDistance(Point origin, Point direction, double maxReach, double expandAmount) {
        double tMin = 0.0;
        double tMax = maxReach;
        for (int axis = 0;
        axis < 3;
        axis++) {
            double minBound = (axis == 0 ? x0 : axis == 1 ? y0 : z0) - expandAmount;
            double maxBound = (axis == 0 ? x1 : axis == 1 ? y1 : z1) + expandAmount;
            double start = axis == 0 ? origin.x : axis == 1 ? origin.y : origin.z;
            double dir = axis == 0 ? direction.x : axis == 1 ? direction.y : direction.z;
            if (Math.abs(dir) < 1e-10) {
                if (start < minBound || start > maxBound) {
                    return Double.POSITIVE_INFINITY;
                }
            }
            else {
                double near = (minBound - start) / dir;
                double far = (maxBound - start) / dir;
                tMin = Math.max(tMin, Math.min(near, far));
                tMax = Math.min(tMax, Math.max(near, far));
                if (tMin > tMax) {
                    return Double.POSITIVE_INFINITY;
                }
            }
        }
        return tMin;
    }
    public Box union(Box other) {
        return new Box( Math.min(x0, other.x0), Math.min(y0, other.y0), Math.min(z0, other.z0), Math.max(x1, other.x1), Math.max(y1, other.y1), Math.max(z1, other.z1) );
    }
    public Box expand(double amount) {
        return new Box(x0 - amount, y0 - amount, z0 - amount, x1 + amount, y1 + amount, z1 + amount);
    }
}
