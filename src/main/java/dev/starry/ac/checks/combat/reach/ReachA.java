package dev.starry.ac.checks.combat.reach;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;

@CheckInfo(name = "Reach (A)", desc = "Karhu 风格射线攻击距离检测", category = Category.COMBAT, subCategory = SubCategory.REACH)
public final class ReachA {

    private static final double KARHU_EXTRA_EXPANSION = 0.008;

    public static final class Result {
        public final double distance;
        public final double nearest;
        public final double limit;
        public final double expansion;
        public final boolean intersects;
        public final boolean hitboxIntersects;

        private Result(double hitDistance, double nearestDistance, double maxLimit, double expansion, boolean hitboxIntersects) {
            this.intersects = Double.isFinite(hitDistance);
            this.hitboxIntersects = this.intersects || hitboxIntersects;
            this.nearest = nearestDistance;
            this.distance = intersects ? hitDistance : nearestDistance;
            this.limit = maxLimit;
            this.expansion = expansion;
        }

        public boolean excessive() {
            if (!Double.isFinite(distance)) {
                return false;
            }

            if (!intersects) {
                return nearest > limit + 0.20;
            }
            return distance > limit;
        }
    }

    public static double movementMargin(int protocolVersion, boolean includedPosition) {
        if (includedPosition && (protocolVersion <= 47 || protocolVersion >= 768)) {
            return 0.0;
        }
        return protocolVersion >= 758 ? 0.002 : 0.0305;
    }

    public static Result trace(Point[] eyePositions, Point[] lookDirections, Box targetBox,
                               boolean legacyClient, double uncertainty, double baseRange, double epsilon) {
        double expansion = (legacyClient ? 0.1F : 0.0) + uncertainty + KARHU_EXTRA_EXPANSION;
        Box selectableBox = targetBox.expand(expansion);
        double closestHit = Double.POSITIVE_INFINITY;
        double closestPoint = Double.POSITIVE_INFINITY;
        boolean hitboxHit = false;
        double maxRay = baseRange + 3.0;

        for (Point eye : eyePositions) {
            if (eye == null) {
                continue;
            }
            double pointDist = selectableBox.distance(eye);
            if (pointDist < closestPoint) {
                closestPoint = pointDist;
            }
            if (pointDist == 0.0) {
                closestHit = 0.0;
                hitboxHit = true;
                continue;
            }
            for (Point direction : lookDirections) {
                if (direction == null) {
                    continue;
                }
                double hit = selectableBox.rayDistance(eye, direction, maxRay, 0.0);
                if (hit < closestHit) {
                    closestHit = hit;
                }
                if (!hitboxHit && selectableBox.intersects(eye, direction, maxRay, 0.08)) {
                    hitboxHit = true;
                }
            }
        }
        return new Result(closestHit, closestPoint, baseRange + epsilon, expansion, hitboxHit);
    }

    public static boolean check(Result result, PlayerData data) {
        return check(result, result.excessive(), data);
    }

    public static boolean check(Result result, boolean suspicious, PlayerData data) {
        if (!Double.isFinite(result.distance)) {
            return false;
        }
        return data.report(Check.ReachA, suspicious, result.distance, result.limit);
    }
}
