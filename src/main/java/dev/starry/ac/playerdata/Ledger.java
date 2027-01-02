package dev.starry.ac.playerdata;

import dev.starry.ac.checks.api.Check;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Ledger {
    public static final class Rule {
        public final boolean enabled;
        public final int buffer;
        public final boolean setback;
        public final int setbackVl;
        public final Map<Integer, List<String>> commands;

        public Rule(boolean enabled, int buffer, boolean setback, int setbackVl, Map<Integer, List<String>> commands) {
            this.enabled = enabled;
            this.buffer = buffer;
            this.setback = setback;
            this.setbackVl = Math.max(1, setbackVl);
            this.commands = commands == null ? Collections.emptyMap() : commands;
        }
    }

    public static final class Record {
        private double score;
        private long lastViolationTime;
        private long lastFlagTime;
        private long lastAlertTime;
        private long lastDecayTime;
        private long lastCommandTime;
        private int lastCommandVl;
        private int violationLevel;

        public int level(long now, long decayMs) {
            if (violationLevel > 0 && now - lastDecayTime >= decayMs) {
                long decaySteps = (now - lastDecayTime) / decayMs;
                violationLevel = (int) Math.max(0L, violationLevel - decaySteps);
                lastDecayTime += decaySteps * decayMs;
            }
            return violationLevel;
        }
    }

    public static final class Result {
        public final int vl;
        public final boolean prevent;
        public final boolean announce;
        public final List<String> commands;

        Result(int vl, boolean prevent, boolean announce, List<String> commands) {
            this.vl = vl;
            this.prevent = prevent;
            this.announce = announce;
            this.commands = commands == null ? Collections.emptyList() : commands;
        }
    }

    private final Map<Check, Record> records = new EnumMap<>(Check.class);

    public int level(Check check, long now, long decayMs) {
        Record record = records.get(check);
        return record == null ? 0 : record.level(now, decayMs);
    }

    public void clearBuffers() {
        for (Record record : records.values()) {
            record.score = 0.0;
        }
    }

    public boolean wouldPrevent(Check check, Rule rule, long now) {
        if (!rule.enabled || !rule.setback || !check.supportsMitigate()) {
            return false;
        }
        Record record = records.get(check);
        double score = record != null && now - record.lastViolationTime <= 8000L ? record.score : 0.0;
        return score + 1.0 >= rule.buffer;
    }

    public Result sample(Check check, Rule rule, boolean suspicious, long now, long decayMs, long alertIntervalMs, long cooldownMs, boolean monitorOnly) {
        if (!rule.enabled) {
            return null;
        }
        Record record = records.get(check);
        if (!suspicious) {
            if (record != null) {
                record.score = Math.max(0.0, record.score - 0.45);
            }
            return null;
        }
        if (record == null) {
            record = new Record();
            records.put(check, record);
        }
        if (now - record.lastViolationTime > 8000L) {
            record.score = 0.0;
        }
        record.lastViolationTime = now;
        record.score = Math.min(rule.buffer, record.score + 1.0);
        if (record.score < rule.buffer) {
            return null;
        }
        int currentVl = record.level(now, decayMs);
        boolean isNewFlag = currentVl == 0 || now - record.lastFlagTime >= 250L;
        if (isNewFlag) {
            record.lastFlagTime = now;
            record.lastDecayTime = now;
            currentVl = ++record.violationLevel;
        }
        boolean shouldAnnounce = isNewFlag && (currentVl == 1 || now - record.lastAlertTime >= alertIntervalMs);
        if (shouldAnnounce) {
            record.lastAlertTime = now;
        }
        boolean enforce = !monitorOnly;
        List<String> matchedCommands = Collections.emptyList();
        if (enforce && isNewFlag && !rule.commands.isEmpty()) {
            List<String> configured = rule.commands.get(currentVl);
            if (configured != null && !configured.isEmpty()
                    && (currentVl != record.lastCommandVl || now - record.lastCommandTime >= cooldownMs)) {
                record.lastCommandVl = currentVl;
                record.lastCommandTime = now;
                matchedCommands = configured;
            }
        }
        return new Result(
                currentVl,
                enforce && rule.setback && check.supportsMitigate() && currentVl >= rule.setbackVl,
                shouldAnnounce || !matchedCommands.isEmpty(),
                matchedCommands
        );
    }
}
