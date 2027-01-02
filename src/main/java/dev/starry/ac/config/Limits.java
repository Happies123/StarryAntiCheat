package dev.starry.ac.config;
public final class Limits {
    public final double speed;
    public final double reachMargin;
    public final double blockMargin;
    public final int timerLead;
    public final int cps;
    public final int placeRate;
    public final int breakRate;
    public final int inventoryRate;
    public Limits(double speed, double reachMargin, double blockMargin, int timerLead, int cps, int placeRate, int breakRate, int inventoryRate) {
        this.speed = speed;
        this.reachMargin = reachMargin;
        this.blockMargin = blockMargin;
        this.timerLead = timerLead;
        this.cps = cps;
        this.placeRate = placeRate;
        this.breakRate = breakRate;
        this.inventoryRate = inventoryRate;
    }
}
