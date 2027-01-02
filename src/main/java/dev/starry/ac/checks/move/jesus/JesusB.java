package dev.starry.ac.checks.move.jesus;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Jesus (B)", desc = "水中二维物理模拟与液体移动/转向预测检测", category = Category.MOVEMENT, subCategory = SubCategory.JESUS)
public final class JesusB extends PositionCheck {
    private static final float[] SIN_TABLE = new float[65536];
    private static final float[][] KEY_COMBOS = {
            {0.0F, 0.0F},
            {1.0F, 0.0F}, {-1.0F, 0.0F},
            {0.0F, 1.0F}, {0.0F, -1.0F},
            {1.0F, 1.0F}, {1.0F, -1.0F},
            {-1.0F, 1.0F}, {-1.0F, -1.0F}
    };
    private static final boolean[] BOOLEANS = {false, true};

    static {
        for (int i = 0; i < 65536; i++) {
            SIN_TABLE[i] = (float) Math.sin((double) i * Math.PI * 2.0D / 65536.0D);
        }
    }

    private int waterTicks;

    public JesusB(PlayerData data) {
        super(data, Check.JesusB);
    }

    @Override
    public void reset() {
        super.reset();
        waterTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        if (!sample.from.liquid || !sample.to.liquid) {
            waterTicks = 0;
            decrease(0.1);
            return;
        }
        if (sample.timeGap
                || sample.from.special || sample.to.special
                || sample.from.climb || sample.to.climb
                || sample.from.inside || sample.to.inside
                || sample.from.entityCollision || sample.to.entityCollision
                || data.knockback.active()) {
            waterTicks = 0;
            decrease(0.05);
            return;
        }

        waterTicks++;
        if (waterTicks < 3) {
            return;
        }

        if (waterTicks >= 4 && !sample.from.flowingWater && !sample.to.flowingWater
                && !sample.from.serverGround && !sample.to.serverGround
                && !sample.to.surface && sample.deltaY > 0.36) {
            flag(sample, sample.deltaY, 0.36);
            return;
        }

        if (sample.deltaXZ < 0.06 && sample.lastDeltaXZ < 0.04) {
            decrease(0.03);
            return;
        }

        double leniency = getLeniency(sample);
        double lowestMatch = simulateWater(sample, leniency);

        if (lowestMatch > leniency) {
            double weight = lowestMatch > 0.065 ? 2.0 : 1.0;
            if (increase(weight) >= 3.0) {
                flag(sample, lowestMatch, leniency);
                violations = Math.min(violations, 5.0);
            }
        } else {
            decrease(0.08);
            pass(sample, lowestMatch, leniency);
        }
    }

    private double getLeniency(MoveSample sample) {
        double leniency = sample.to.legacyClient ? 0.018 : 0.014;
        if (sample.from.flowingWater || sample.to.flowingWater) {
            leniency += 0.028;
        }
        if (sample.from.serverGround || sample.to.serverGround) {
            leniency += 0.018;
        }
        if (!sample.to.legacyClient && Math.abs(sample.deltaY) > 0.04) {
            leniency += 0.018;
        }
        if (waterTicks <= 4) {
            leniency += 0.015;
        }
        return leniency;
    }

    private double simulateWater(MoveSample sample, double leniency) {
        double clamp = sample.to.legacyClient ? 0.005 : 0.003;
        boolean canAttack = sample.to.attackedRecently || sample.from.attackedRecently;
        int maxDepth = Math.min(3, Math.max(sample.from.depthStrider, sample.to.depthStrider));
        double baseSpeed = 0.1 * sample.speedScale;

        float[] baseDrags = sample.to.legacyClient
                ? new float[]{0.80F, 0.50F}
                : new float[]{0.80F, 0.90F, 0.50F};

        float curYaw = sample.to.yaw;
        float prevYaw = sample.from.yaw;
        float[] yaws = (Math.abs(curYaw - prevYaw) > 0.01F)
                ? new float[]{curYaw, prevYaw}
                : new float[]{curYaw};

        double lowestMatch = Double.MAX_VALUE;
        for (float baseDrag : baseDrags) {
            for (int depthMode = 0; depthMode <= (maxDepth > 0 ? 2 : 0); depthMode++) {
                float effDepth = depthMode == 0 ? 0.0F : (depthMode == 1 ? maxDepth * 0.5F : (float) maxDepth);
                if (effDepth > 3.0F) {
                    effDepth = 3.0F;
                }
                float drag = baseDrag;
                if (effDepth > 0.0F && baseDrag >= 0.79F) {
                    drag = baseDrag + (0.54600006F - baseDrag) * effDepth / 3.0F;
                }

                for (boolean sprint : BOOLEANS) {
                    if (sprint && baseDrag == 0.50F) {
                        continue;
                    }
                    double moveSpeed = sprint ? baseSpeed * SPRINT_BOOST : baseSpeed;
                    float accel = 0.02F;
                    if (effDepth > 0.0F && baseDrag >= 0.79F) {
                        accel = (float) (0.02 + (moveSpeed - 0.02) * (effDepth / 3.0));
                    }

                    for (float yaw : yaws) {
                        float sin = mcSin(yaw * (float) Math.PI / 180.0F);
                        float cos = mcCos(yaw * (float) Math.PI / 180.0F);
                        for (float[] combo : KEY_COMBOS) {
                            for (boolean sneak : BOOLEANS) {
                                if (sneak && !sample.to.sneaking && !sample.from.sneaking) {
                                    continue;
                                }
                                for (boolean using : BOOLEANS) {
                                    if (using && !sample.to.usingItem && !sample.from.usingItem) {
                                        continue;
                                    }
                                    for (boolean attack : BOOLEANS) {
                                        if (attack && !canAttack) {
                                            continue;
                                        }
                                        double err = evaluateWaterStep(
                                                sample, combo[1], combo[0], drag, accel,
                                                sin, cos, clamp, sneak, using, attack, leniency
                                        );
                                        if (err < lowestMatch) {
                                            lowestMatch = err;
                                            if (lowestMatch <= leniency) {
                                                return lowestMatch;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return lowestMatch;
    }

    private static double evaluateWaterStep(MoveSample sample, float moveForward, float moveStrafe,
                                            float drag, float accel, float sin, float cos,
                                            double clamp, boolean sneak, boolean using,
                                            boolean attack, double leniency) {
        float forward = moveForward;
        float strafe = moveStrafe;
        if (sneak) {
            forward *= 0.3F;
            strafe *= 0.3F;
        }
        if (using) {
            forward *= 0.2F;
            strafe *= 0.2F;
        }
        forward *= 0.98F;
        strafe *= 0.98F;

        double predX = sample.lastDeltaX * drag;
        double predZ = sample.lastDeltaZ * drag;
        if (attack) {
            predX *= 0.6;
            predZ *= 0.6;
        }
        if (Math.abs(predX) < clamp) {
            predX = 0.0;
        }
        if (Math.abs(predZ) < clamp) {
            predZ = 0.0;
        }

        float distSq = strafe * strafe + forward * forward;
        if (distSq >= 1.0E-4F) {
            float dist = (float) Math.sqrt(distSq);
            if (dist < 1.0F) {
                dist = 1.0F;
            }
            float scale = accel / dist;
            float s = strafe * scale;
            float f = forward * scale;
            predX += s * cos - f * sin;
            predZ += f * cos + s * sin;
        }

        double diffX = sample.deltaX - predX;
        double diffZ = sample.deltaZ - predZ;
        if (Math.abs(sample.deltaX) < 0.008 && Math.abs(predX) > 0.02 && Math.abs(diffZ) <= leniency) {
            return 0.0;
        }
        if (Math.abs(sample.deltaZ) < 0.008 && Math.abs(predZ) > 0.02 && Math.abs(diffX) <= leniency) {
            return 0.0;
        }
        return Math.sqrt(diffX * diffX + diffZ * diffZ);
    }

    private static float mcSin(float value) {
        return SIN_TABLE[(int) (value * 10430.378F) & 65535];
    }

    private static float mcCos(float value) {
        return SIN_TABLE[(int) (value * 10430.378F + 16384.0F) & 65535];
    }
}
