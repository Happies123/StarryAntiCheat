package dev.starry.ac.checks.move.strafe;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(
        name = "Strafe (A)",
        desc = "2D 物理预测移动转向检测 (AirStrafe / TargetStrafe / Bhop)",
        category = Category.MOVEMENT,
        subCategory = SubCategory.STRAFE,
        experimental = false
)
public final class StrafeA extends PositionCheck {
    private static final float[] SIN_TABLE = new float[65536];
    private static final float[][] KEY_COMBOS = {
            {0.0F, 0.0F},
            {1.0F, 0.0F}, {-1.0F, 0.0F},
            {0.0F, 1.0F}, {0.0F, -1.0F},
            {1.0F, 1.0F}, {1.0F, -1.0F},
            {-1.0F, 1.0F}, {-1.0F, -1.0F}
    };
    private static final boolean[] BOOLEANS_REVERSED = {false, true};
    private static final float DEFAULT_BLOCK_FRICTION = 0.6F;
    private static final float GROUND_DRAG = DEFAULT_BLOCK_FRICTION * AIR_FRICTION;

    static {
        for (int i = 0; i < 65536; i++) {
            SIN_TABLE[i] = (float) Math.sin((double) i * Math.PI * 2.0D / 65536.0D);
        }
    }

    private boolean lastLastGround = true;
    private int moveTicks;

    public StrafeA(PlayerData data) {
        super(data, Check.StrafeA);
    }

    @Override
    public void reset() {
        super.reset();
        lastLastGround = true;
        moveTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        boolean prevGround = sample.from.serverGround || sample.from.clientGround;
        boolean curGround = sample.to.serverGround || sample.to.clientGround;

        if (sample.timeGap
                || sample.from.inside || sample.to.inside
                || sample.from.ceiling || sample.to.ceiling
                || sample.from.special || sample.to.special
                || sample.from.liquid || sample.to.liquid
                || sample.from.climb || sample.to.climb) {
            decrease(0.05);
            moveTicks = 0;
            lastLastGround = prevGround;
            return;
        }

        if (sample.deltaXZ < 0.08 || sample.lastDeltaXZ < 0.04) {
            decrease(0.02);
            if (sample.deltaXZ < 0.03) {
                moveTicks = 0;
            }
            lastLastGround = prevGround;
            return;
        }
        moveTicks++;

        double threshold = 0.0035;
        double leniency = getLeniency(sample, threshold);
        double lowestMatch = simulateMovement(sample, prevGround, curGround, leniency);

        if (lowestMatch > leniency) {
            double weight = lowestMatch > 0.05 ? 2.0 : 1.0;
            if (increase(weight) >= 3.0) {
                flag(sample, lowestMatch, leniency);
                if (lowestMatch > 0.075) {
                    flag(sample, lowestMatch, leniency);
                }
                violations = Math.min(violations, 5.0);
            }
        } else {
            decrease(0.075);
            pass(sample, lowestMatch, leniency);
        }

        lastLastGround = prevGround;
    }

    private double getLeniency(MoveSample sample, double threshold) {
        double leniency = threshold;
        if (moveTicks <= 2) {
            leniency += sample.to.legacyClient ? 0.035 : 0.015;
        }
        if (sample.from.serverGround != sample.from.clientGround || sample.to.serverGround != sample.to.clientGround) {
            leniency += 0.015;
        }
        if (sample.from.serverGround) {
            leniency += 0.006;
        }
        if (sample.from.entityCollision || sample.to.entityCollision) {
            leniency += 0.085;
        }
        return leniency;
    }

    private double simulateMovement(MoveSample sample, boolean prevGround, boolean curGround, double leniency) {
        boolean legacy = sample.to.legacyClient;
        double clamp = legacy ? 0.005 : 0.003;
        boolean canAttack = sample.to.attackedRecently || sample.from.attackedRecently;
        boolean canJump = prevGround && sample.deltaY > 0.15 && !curGround;
        double baseSpeed = 0.1 * sample.speedScale;

        float[] drags;
        if (prevGround || lastLastGround || sample.airTicks <= 2) {
            drags = new float[]{lastLastGround ? GROUND_DRAG : AIR_FRICTION, lastLastGround ? AIR_FRICTION : GROUND_DRAG};
        } else {
            drags = new float[]{AIR_FRICTION};
        }

        float curYaw = sample.to.yaw;
        float prevYaw = sample.from.yaw;
        float[] yaws = (Math.abs(curYaw - prevYaw) > 0.01F)
                ? new float[]{curYaw, prevYaw}
                : new float[]{curYaw};

        boolean[] groundStates = (sample.from.serverGround != sample.from.clientGround)
                ? new boolean[]{prevGround, !prevGround}
                : new boolean[]{prevGround};

        double lowestMatch = Double.MAX_VALUE;
        for (float drag : drags) {
            for (boolean onGround : groundStates) {
                for (float yaw : yaws) {
                    for (float[] combo : KEY_COMBOS) {
                        for (boolean sprint : BOOLEANS_REVERSED) {
                            for (boolean sneak : BOOLEANS_REVERSED) {
                                if (sneak && !sample.to.sneaking && !sample.from.sneaking) {
                                    continue;
                                }
                                for (boolean using : BOOLEANS_REVERSED) {
                                    if (using && !sample.to.usingItem && !sample.from.usingItem) {
                                        continue;
                                    }
                                    for (boolean jump : BOOLEANS_REVERSED) {
                                        if (jump && !canJump) {
                                            continue;
                                        }
                                        for (boolean attack : BOOLEANS_REVERSED) {
                                            if (attack && !canAttack) {
                                                continue;
                                            }
                                            double err = evaluateScenario(
                                                    sample, combo[1], combo[0],
                                                    drag, onGround, yaw, baseSpeed, clamp,
                                                    sprint, sneak, using, jump, attack, leniency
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
        }
        return lowestMatch;
    }

    private static double evaluateScenario(MoveSample sample, float moveForward, float moveStrafe,
                                           float drag, boolean onGround, float yaw,
                                           double baseSpeed, double clamp,
                                           boolean sprint, boolean sneak, boolean using,
                                           boolean jump, boolean attack, double leniency) {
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
        if (Math.abs(predX) < clamp) predX = 0.0;
        if (Math.abs(predZ) < clamp) predZ = 0.0;

        double moveSpeed = sprint ? baseSpeed * SPRINT_BOOST : baseSpeed;
        float f5;
        if (onGround) {
            float friction = DEFAULT_BLOCK_FRICTION * AIR_FRICTION;
            f5 = (float) moveSpeed * (LAND_MOVEMENT_FACTOR / (friction * friction * friction));
            if (jump && sprint) {
                float radians = yaw * ((float) Math.PI / 180.0F);
                predX -= mcSin(radians) * JUMP_BOOST;
                predZ += mcCos(radians) * JUMP_BOOST;
            }
        } else {
            f5 = sprint ? JUMP_MOVEMENT_FACTOR : 0.02F;
        }

        float distSq = strafe * strafe + forward * forward;
        if (distSq >= 1.0E-4F) {
            float dist = (float) Math.sqrt(distSq);
            if (dist < 1.0F) dist = 1.0F;
            dist = f5 / dist;
            float s = strafe * dist;
            float f = forward * dist;
            float sin = mcSin(yaw * (float) Math.PI / 180.0F);
            float cos = mcCos(yaw * (float) Math.PI / 180.0F);
            predX += s * cos - f * sin;
            predZ += f * cos + s * sin;
        }

        double diffX = sample.deltaX - predX;
        double diffZ = sample.deltaZ - predZ;
        if (Math.abs(sample.deltaX) < 0.008 && Math.abs(predX) > 0.025 && Math.abs(diffZ) <= leniency) {
            return 0.0;
        }
        if (Math.abs(sample.deltaZ) < 0.008 && Math.abs(predZ) > 0.025 && Math.abs(diffX) <= leniency) {
            return 0.0;
        }
        return Math.hypot(diffX, diffZ);
    }

    private static float mcSin(float value) {
        return SIN_TABLE[(int) (value * 10430.378F) & 65535];
    }

    private static float mcCos(float value) {
        return SIN_TABLE[(int) (value * 10430.378F + 16384.0F) & 65535];
    }
}
