package dev.starry.ac.playerdata.tracker;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
 public final class ViewerTracker {
    private static final int MAX_TRACKED_ENTITIES = 512;
    private final Map<Integer, EntityTrack> trackedEntities = new LinkedHashMap<>();
    private static final class EntityTrack {
        final UUID entityUuid;
        final EntityHistory history = new EntityHistory();
        Point lastFeet;
        EntityTrack(UUID entityUuid) {
            this.entityUuid = entityUuid;
        }
        void record(Point feet, long now) {
            lastFeet = feet;
            history.add(new Box(feet.x, feet.y, feet.z, feet.x, feet.y, feet.z), now);
        }
    }
    public static final class Snapshot {
        public final Box feet;
        public final boolean unstable;
        Snapshot(Box feet, boolean unstable) {
            this.feet = feet;
            this.unstable = unstable;
        }
        public Box boundingBox(double width, double height) {
            double halfWidth = width * 0.5;
            return new Box( feet.x0 - halfWidth, feet.y0, feet.z0 - halfWidth, feet.x1 + halfWidth, feet.y1 + height, feet.z1 + halfWidth );
        }
        public Box body(double scale) {
            return boundingBox(0.6F * scale, 1.8 * scale);
        }
    }
    public synchronized void spawn(int entityId, UUID entityUuid, Point feet, long now) {
        if (feet == null || !feet.valid() || entityUuid == null) {
            return;
        }
        if (trackedEntities.size() >= MAX_TRACKED_ENTITIES) {
            trackedEntities.remove(trackedEntities.keySet().iterator().next());
        }
        EntityTrack track = new EntityTrack(entityUuid);
        track.record(feet, now);
        trackedEntities.put(entityId, track);
    }
    public synchronized void remove(int entityId) {
        trackedEntities.remove(entityId);
    }
    public synchronized void clear() {
        trackedEntities.clear();
    }
    public synchronized void absolute(int entityId, Point feet, long now) {
        EntityTrack track = trackedEntities.get(entityId);
        if (track != null && feet != null && feet.valid()) {
            track.record(feet, now);
        }
    }
    public synchronized void relative(int entityId, double deltaX, double deltaY, double deltaZ, long now) {
        EntityTrack track = trackedEntities.get(entityId);
        if (track == null || track.lastFeet == null) {
            return;
        }
        Point next = track.lastFeet.add(deltaX, deltaY, deltaZ);
        if (next.valid()) {
            track.record(next, now);
        }
    }
    public synchronized Snapshot snapshot(int entityId, UUID expectedUuid, long now, int pingMs) {
        EntityTrack track = trackedEntities.get(entityId);
        if (track == null || !track.entityUuid.equals(expectedUuid)) {
            return null;
        }
        Box feet = track.history.possible(now, pingMs);
        return feet == null ? null : new Snapshot(feet, track.history.unstable(now, pingMs));
    }
}
