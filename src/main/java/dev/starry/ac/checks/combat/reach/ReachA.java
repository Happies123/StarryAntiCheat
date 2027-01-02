package dev.starry.ac.checks.combat.reach;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Reach (A)", desc = "Karhu 风格三帧插值射线距离检测", category = Category.COMBAT, subCategory = SubCategory.REACH)
public final class ReachA {
    public static final class Result {
        public final double distance;
        public final double nearest;
        public final double limit;
        public final double expansion;
        public final boolean intersects;
        public final boolean lenientIntersects;

        private Result(double hitDistance, double nearestDistance, double maxLimit, double expansion, boolean lenientIntersects) {
            this.intersects = Double.isFinite(hitDistance);
            this.lenientIntersects = this.intersects || lenientIntersects;
            this.nearest = nearestDistance;
            this.distance = intersects ? hitDistance : Double.POSITIVE_INFINITY;
            this.limit = maxLimit;
            this.expansion = expansion;
        }

        public boolean excessive() {
            return intersects && distance >= limit;
        }
    }

    public static Box expandHitbox(Box baseBox, boolean newerThan8, int moveTicks) {
        if (newerThan8) {
            return baseBox.expand(0.0305);
        }
        return baseBox.expand(moveTicks <= 2 ? 0.1305 : 0.105);
    }

    public static Box expandHitboxLenient(Box baseBox, boolean newerThan8, int moveTicks) {
        if (newerThan8) {
            return baseBox.expand(0.10);
        }
        return baseBox.expand(moveTicks <= 2 ? 0.18 : 0.15);
    }

    public static Result trace(Point[] eyePositions, Point[] lookDirections,
                               Box reachBox, Box lenientBox, double baseRange, double expansionInfo) {
        double closestHit = Double.POSITIVE_INFINITY;
        double closestPoint = Double.POSITIVE_INFINITY;
        boolean lenientHit = false;
        double maxRay = baseRange + 3.0;
        double lenientRay = 7.5;

        for (Point eye : eyePositions) {
            if (eye == null) {
                continue;
            }
            double pointDist = reachBox.distance(eye);
            if (pointDist < closestPoint) {
                closestPoint = pointDist;
            }
            if (pointDist == 0.0) {
                closestHit = 0.0;
                lenientHit = true;
                continue;
            }
            if (!lenientHit && lenientBox.distance(eye) == 0.0) {
                lenientHit = true;
            }
            for (Point direction : lookDirections) {
                if (direction == null) {
                    continue;
                }
                double hit = reachBox.rayDistance(eye, direction, maxRay, 0.0);
                if (hit < closestHit) {
                    closestHit = hit;
                }
                if (!lenientHit && lenientBox.intersects(eye, direction, lenientRay, 0.0)) {
                    lenientHit = true;
                }
            }
        }
        return new Result(closestHit, closestPoint, baseRange, expansionInfo, lenientHit);
    }

    public static boolean check(Result result, boolean suspicious, PlayerData data) {
        double reportVal = result.intersects ? result.distance : result.nearest;
        if (!Double.isFinite(reportVal)) {
            return false;
        }
        return data.report(Check.ReachA, suspicious, reportVal, result.limit);
    }
}
