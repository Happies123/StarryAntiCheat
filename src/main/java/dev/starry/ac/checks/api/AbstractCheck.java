package dev.starry.ac.checks.api;

import dev.starry.ac.playerdata.PlayerData;

public abstract class AbstractCheck {
    protected final PlayerData data;
    protected final Check checkType;
    protected final String name;
    protected final String desc;
    protected final Category category;
    protected final SubCategory subCategory;
    protected final boolean experimental;

    protected double violations;
    protected double subVl;
    protected double buffer;

    protected AbstractCheck(PlayerData data, Check checkType) {
        this.data = data;
        this.checkType = checkType;
        CheckInfo info = getClass().getAnnotation(CheckInfo.class);
        if (info != null) {
            this.name = info.name();
            this.desc = info.desc();
            this.category = info.category();
            this.subCategory = info.subCategory();
            this.experimental = info.experimental();
        } else {
            this.name = checkType.name();
            this.desc = checkType.description;
            this.category = Category.MOVEMENT;
            this.subCategory = SubCategory.SPEED;
            this.experimental = false;
        }
    }

    public Check getCheckType() { return checkType; }
    public String getName() { return name; }
    public String getDesc() { return desc; }
    public Category getCategory() { return category; }
    public SubCategory getSubCategory() { return subCategory; }
    public boolean isExperimental() { return experimental; }

    protected double increase(double amount) {
        violations = Math.min(20.0, violations + amount);
        return violations;
    }

    protected void decrease(double amount) {
        violations = Math.max(0.0, violations - amount);
    }

    protected double increaseSub(double amount) {
        subVl = Math.min(20.0, subVl + amount);
        return subVl;
    }

    protected void decreaseSub(double amount) {
        subVl = Math.max(0.0, subVl - amount);
    }

    protected double increaseBuffer(double amount) {
        buffer = Math.min(20.0, buffer + amount);
        return buffer;
    }

    protected void decreaseBuffer(double amount) {
        buffer = Math.max(0.0, buffer - amount);
    }

    protected boolean flag(double actualValue, double maxLimit) {
        return data.flag(checkType, actualValue, maxLimit);
    }

    protected boolean fail(double actualValue, double maxLimit) {
        return flag(actualValue, maxLimit);
    }

    protected void pass(double actualValue, double maxLimit) {
        data.pass(checkType, actualValue, maxLimit);
    }

    protected boolean report(boolean suspicious, double actualValue, double maxLimit) {
        return suspicious ? flag(actualValue, maxLimit) : reportPass(actualValue, maxLimit);
    }

    private boolean reportPass(double actualValue, double maxLimit) {
        pass(actualValue, maxLimit);
        return false;
    }

    public void disallowMove(boolean glide) {
        data.disallowMove(glide);
    }

    public void pullback() {
        data.pullback();
    }

    public void reset() {
        violations = 0.0;
        subVl = 0.0;
        buffer = 0.0;
    }
}
