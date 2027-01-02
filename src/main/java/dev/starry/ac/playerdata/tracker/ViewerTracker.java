package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ViewerTracker {
    private static final int MAX_TRACKED_ENTITIES = 2048;
    private final Map<Integer, EntityData> trackedEntities = new LinkedHashMap<>();

    public static final class EntityData {
        public final int entityId;
        public final UUID entityUuid;
        public double minX, minY, minZ;
        public double maxX, maxY, maxZ;
        public double lastMinX, lastMinY, lastMinZ;
        public double lastMaxX, lastMaxY, lastMaxZ;
        public double newX, newY, newZ;
        public boolean uncertainBox;
        public int posIncrements;
        public final List<Point> newLocations = new ArrayList<>();
        public final long creationTime;

        EntityData(int entityId, UUID entityUuid, Point start, long now) {
            this.entityId = entityId;
            this.entityUuid = entityUuid;
            this.newX = start.x;
            this.newY = start.y;
            this.newZ = start.z;
            this.newLocations.add(start);
            this.minX = start.x;
            this.minY = start.y;
            this.minZ = start.z;
            this.maxX = start.x;
            this.maxY = start.y;
            this.maxZ = start.z;
            this.lastMinX = start.x;
            this.lastMinY = start.y;
            this.lastMinZ = start.z;
            this.lastMaxX = start.x;
            this.lastMaxY = start.y;
            this.lastMaxZ = start.z;
            this.posIncrements = 0;
            this.creationTime = now;
        }

        public void interpolate() {
            if (posIncrements > 0 && !newLocations.isEmpty()) {
                double nMinX = Double.MAX_VALUE;
                double nMinY = Double.MAX_VALUE;
                double nMinZ = Double.MAX_VALUE;
                double nMaxX = -Double.MAX_VALUE;
                double nMaxY = -Double.MAX_VALUE;
                double nMaxZ = -Double.MAX_VALUE;
                for (Point v : newLocations) {
                    if (v.x < nMinX) nMinX = v.x;
                    if (v.y < nMinY) nMinY = v.y;
                    if (v.z < nMinZ) nMinZ = v.z;
                    if (v.x > nMaxX) nMaxX = v.x;
                    if (v.y > nMaxY) nMaxY = v.y;
                    if (v.z > nMaxZ) nMaxZ = v.z;
                }
                updateLast();
                double div = posIncrements;
                minX += (nMinX - minX) / div;
                maxX += (nMaxX - maxX) / div;
                minY += (nMinY - minY) / div;
                maxY += (nMaxY - maxY) / div;
                minZ += (nMinZ - minZ) / div;
                maxZ += (nMaxZ - maxZ) / div;
            }
            if (posIncrements > 0) {
                posIncrements--;
            }
        }

        public void postTransaction() {
            if (newLocations.size() > 1) {
                newLocations.remove(0);
            }
            uncertainBox = newLocations.size() > 1;
        }

        private void updateLast() {
            lastMinX = minX;
            lastMaxX = maxX;
            lastMinY = minY;
            lastMaxY = maxY;
            lastMinZ = minZ;
            lastMaxZ = maxZ;
        }

        public void lenientBox(double x, double y, double z) {
            if (x > maxX) maxX = x;
            if (x < minX) minX = x;
            if (y > maxY) maxY = y;
            if (y < minY) minY = y;
            if (z > maxZ) maxZ = z;
            if (z < minZ) minZ = z;
        }

        public Box boundingBox(double width, double height) {
            double half = width * 0.5;
            return new Box(minX - half, minY, minZ - half, maxX + half, maxY + height, maxZ + half);
        }

        public Box lastBoundingBox(double width, double height) {
            double half = width * 0.5;
            return new Box(lastMinX - half, lastMinY, lastMinZ - half, lastMaxX + half, lastMaxY + height, lastMaxZ + half);
        }

        public EntityData snapshotCopy() {
            EntityData copy = new EntityData(entityId, entityUuid, new Point(newX, newY, newZ), creationTime);
            copy.minX = minX;
            copy.minY = minY;
            copy.minZ = minZ;
            copy.maxX = maxX;
            copy.maxY = maxY;
            copy.maxZ = maxZ;
            copy.lastMinX = lastMinX;
            copy.lastMinY = lastMinY;
            copy.lastMinZ = lastMinZ;
            copy.lastMaxX = lastMaxX;
            copy.lastMaxY = lastMaxY;
            copy.lastMaxZ = lastMaxZ;
            copy.uncertainBox = uncertainBox;
            copy.posIncrements = posIncrements;
            return copy;
        }
    }

    public synchronized void spawn(int entityId, UUID entityUuid, Point feet, long now) {
        if (feet == null || !feet.valid()) {
            return;
        }
        if (trackedEntities.size() >= MAX_TRACKED_ENTITIES) {
            trackedEntities.remove(trackedEntities.keySet().iterator().next());
        }
        trackedEntities.put(entityId, new EntityData(entityId, entityUuid, feet, now));
    }

    public synchronized void remove(int entityId) {
        trackedEntities.remove(entityId);
    }

    public synchronized void clear() {
        trackedEntities.clear();
    }

    public synchronized void look(int entityId) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata != null) {
            edata.posIncrements = 3;
        }
    }

    public synchronized void absolute(int entityId, Point feet, boolean newerThan8) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata == null || feet == null || !feet.valid()) {
            return;
        }
        edata.newX = feet.x;
        edata.newY = feet.y;
        edata.newZ = feet.z;
        edata.newLocations.add(feet);
        if (edata.newLocations.size() > 8) {
            edata.newLocations.remove(0);
        }
        if (newerThan8) {
            edata.lenientBox(feet.x, feet.y, feet.z);
        }
        edata.uncertainBox = edata.newLocations.size() > 1;
        edata.posIncrements = 3;
    }

    public synchronized void relative(int entityId, double deltaX, double deltaY, double deltaZ, boolean newerThan8) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata == null) {
            return;
        }
        double nx = edata.newX + deltaX;
        double ny = edata.newY + deltaY;
        double nz = edata.newZ + deltaZ;
        Point next = new Point(nx, ny, nz);
        if (!next.valid()) {
            return;
        }
        edata.newX = nx;
        edata.newY = ny;
        edata.newZ = nz;
        edata.newLocations.add(next);
        if (edata.newLocations.size() > 8) {
            edata.newLocations.remove(0);
        }
        if (newerThan8) {
            edata.lenientBox(nx, ny, nz);
        }
        edata.uncertainBox = edata.newLocations.size() > 1;
        edata.posIncrements = 3;
    }

    public synchronized void postTransaction(int entityId) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata != null) {
            edata.postTransaction();
        }
    }

    public synchronized void interpolateAll() {
        for (EntityData edata : trackedEntities.values()) {
            edata.interpolate();
        }
    }

    public synchronized EntityData snapshot(int entityId, UUID expectedUuid) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata == null || (expectedUuid != null && edata.entityUuid != null && !expectedUuid.equals(edata.entityUuid))) {
            return null;
        }
        return edata.snapshotCopy();
    }

    public synchronized EntityData ensureTracked(int entityId, UUID entityUuid, Point feet, long now) {
        EntityData edata = trackedEntities.get(entityId);
        if (edata != null) {
            if (entityUuid == null || edata.entityUuid == null || entityUuid.equals(edata.entityUuid)) {
                return edata.snapshotCopy();
            }
        }
        if (feet == null || !feet.valid()) {
            return null;
        }
        if (trackedEntities.size() >= MAX_TRACKED_ENTITIES) {
            trackedEntities.remove(trackedEntities.keySet().iterator().next());
        }
        EntityData created = new EntityData(entityId, entityUuid, feet, now);
        trackedEntities.put(entityId, created);
        return created.snapshotCopy();
    }
}
