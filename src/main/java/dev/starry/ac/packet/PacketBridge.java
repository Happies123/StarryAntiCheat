package dev.starry.ac.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.teleport.RelativeFlag;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.client.*;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import dev.starry.ac.core.Point;
import dev.starry.ac.core.Time;
import dev.starry.ac.playerdata.tracker.TransactionTracker;
import dev.starry.ac.playerdata.tracker.ViewerTracker;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import static com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Client.*;

public final class PacketBridge extends PacketListenerAbstract {
    public enum Type {
        MOVE, SWING, ATTACK, DIG, RELEASE, USE_ITEM, BLOCK_PLACE, SLOT,
        START_SPRINT, STOP_SPRINT, START_SNEAK, STOP_SNEAK, TICK_END,
        VELOCITY_CONFIRM, TELEPORT_CONFIRM
    }

    public static final class Input {
        public final Type type;
        public final long time = Time.now();
        public int value;
        public Point position;
        public boolean onGround;
        public boolean hasRotation;
        public float yaw;
        public float pitch;
        public double vx;
        public double vy;
        public double vz;

        Input(Type type, int value) {
            this.type = type;
            this.value = value;
        }
    }

    public static final class Inbox {
        public static final int CAPACITY = 180;
        public final ArrayBlockingQueue<Input> queue = new ArrayBlockingQueue<>(CAPACITY);
        public final AtomicInteger dropped = new AtomicInteger();
        public final ViewerTracker viewerTracker = new ViewerTracker();
        public final TransactionTracker transactions = new TransactionTracker();
        private volatile Input lastMove;
        private volatile Input lastAttack;
        public volatile float lastServerTeleportYaw = Float.NaN;
        public volatile long lastServerTeleportTime;

        private void offer(Input input) {
            if (input.type == Type.MOVE) {
                lastMove = input;
            }
            if (input.type == Type.ATTACK) {
                Input move = lastMove;
                if (move != null && input.time - move.time <= 150L) {
                    input.position = move.position;
                }
                lastAttack = input;
            }
            if (!queue.offer(input)) {
                dropped.incrementAndGet();
            }
        }

        public Input recentAttack(int entityId, long now) {
            Input attack = lastAttack;
            return attack != null && attack.value == entityId && now - attack.time <= 150L ? attack : null;
        }

        public void clear() {
            queue.clear();
            dropped.set(0);
            lastMove = null;
            lastAttack = null;
            lastServerTeleportYaw = Float.NaN;
            lastServerTeleportTime = 0L;
            transactions.clear();
        }
    }

    public final ConcurrentMap<UUID, Inbox> inboxes = new ConcurrentHashMap<>();
    private final Logger logger;
    private Constructor<?> modernAttackConstructor;
    private Method modernAttackEntityId;
    private volatile boolean warned;

    public PacketBridge(Logger logger) {
        super(PacketListenerPriority.MONITOR);
        this.logger = logger;
        try {
            Class<?> type = Class.forName("com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack");
            modernAttackConstructor = type.getConstructor(PacketReceiveEvent.class);
            modernAttackEntityId = type.getMethod("getEntityId");
        } catch (ReflectiveOperationException ignored) {
            modernAttackConstructor = null;
        }
    }

    public void start() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void stop() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        inboxes.clear();
    }

    private void sendAfter(PacketSendEvent event, User user, PacketWrapper<?> packet) {
        if (packet == null || user == null) {
            return;
        }
        event.getTasksAfterSend().add(() -> {
            try {
                user.sendPacketSilently(packet);
            } catch (RuntimeException ignored) {
            }
        });
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || !(event.getPacketType() instanceof PacketType.Play.Client)) {
            return;
        }
        UUID playerId = event.getUser().getUUID();
        Inbox inbox = playerId == null ? null : inboxes.get(playerId);
        if (inbox == null) {
            return;
        }
        try {
            PacketTypeCommon type = event.getPacketType();
            if (type == KEEP_ALIVE) {
                inbox.transactions.onKeepAliveConfirm(new WrapperPlayClientKeepAlive(event).getId(), Time.now());
                return;
            }
            if (type == PONG) {
                int id = new WrapperPlayClientPong(event).getId();
                handleTransactionConfirm(inbox, id, Time.now());
                return;
            }
            if (type == WINDOW_CONFIRMATION) {
                WrapperPlayClientWindowConfirmation packet = new WrapperPlayClientWindowConfirmation(event);
                if (packet.getWindowId() == 0) {
                    handleTransactionConfirm(inbox, packet.getActionId(), Time.now());
                }
                return;
            }
            Input input = decodeClientPacket(event);
            if (input != null) {
                if (input.type == Type.MOVE) {
                    inbox.transactions.onClientMove(input.time);
                } else if (input.type == Type.ATTACK) {
                    inbox.transactions.markCombat(input.time);
                }
                inbox.offer(input);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if (!warned) {
                warned = true;
                logger.warning("无法解析 " + event.getPacketType() + "，请检查 PacketEvents 版本。 " + ex);
            }
        }
    }

    private void handleTransactionConfirm(Inbox inbox, int id, long now) {
        TransactionTracker.Pending confirmed = inbox.transactions.onConfirm(id, now);
        if (confirmed == null) {
            return;
        }
        if (confirmed.kind == TransactionTracker.Kind.VELOCITY) {
            Input input = new Input(Type.VELOCITY_CONFIRM, id);
            input.vx = confirmed.vx;
            input.vy = confirmed.vy;
            input.vz = confirmed.vz;
            inbox.offer(input);
        } else if (confirmed.kind == TransactionTracker.Kind.TELEPORT) {
            inbox.offer(new Input(Type.TELEPORT_CONFIRM, id));
        } else if (confirmed.kind == TransactionTracker.Kind.ENTITY_MOVE) {
            inbox.viewerTracker.postTransaction(confirmed.entityId);
        }
    }

    private static Point toPoint(Vector3d vector) {
        return new Point(vector.getX(), vector.getY(), vector.getZ());
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || !(event.getPacketType() instanceof PacketType.Play.Server)) {
            return;
        }
        User user = event.getUser();
        UUID playerId = user.getUUID();
        Inbox inbox = playerId == null ? null : inboxes.get(playerId);
        if (inbox == null) {
            return;
        }
        ViewerTracker viewer = inbox.viewerTracker;
        long now = Time.now();
        try {
            switch ((PacketType.Play.Server) event.getPacketType()) {
                case KEEP_ALIVE: {
                    inbox.transactions.onKeepAliveSent(new WrapperPlayServerKeepAlive(event).getId(), now);
                    break;
                }
                case ENTITY_VELOCITY: {
                    WrapperPlayServerEntityVelocity packet = new WrapperPlayServerEntityVelocity(event);
                    if (packet.getEntityId() == user.getEntityId()) {
                        Vector3d vel = packet.getVelocity();
                        PacketWrapper<?> tx = inbox.transactions.prepareVelocity(user, vel.getX(), vel.getY(), vel.getZ(), now);
                        sendAfter(event, user, tx);
                    }
                    break;
                }
                case PLAYER_POSITION_AND_LOOK: {
                    WrapperPlayServerPlayerPositionAndLook packet = new WrapperPlayServerPlayerPositionAndLook(event);
                    if (!packet.isRelativeFlag(RelativeFlag.YAW)) {
                        inbox.lastServerTeleportYaw = packet.getYaw();
                        inbox.lastServerTeleportTime = now;
                    }
                    PacketWrapper<?> tx = inbox.transactions.prepareTeleport(user, now);
                    sendAfter(event, user, tx);
                    break;
                }
                case SPAWN_PLAYER: {
                    WrapperPlayServerSpawnPlayer packet = new WrapperPlayServerSpawnPlayer(event);
                    viewer.spawn(packet.getEntityId(), packet.getUUID(), toPoint(packet.getPosition()), now);
                    break;
                }
                case SPAWN_LIVING_ENTITY: {
                    WrapperPlayServerSpawnLivingEntity packet = new WrapperPlayServerSpawnLivingEntity(event);
                    viewer.spawn(packet.getEntityId(), packet.getEntityUUID(), toPoint(packet.getPosition()), now);
                    break;
                }
                case SPAWN_ENTITY: {
                    WrapperPlayServerSpawnEntity packet = new WrapperPlayServerSpawnEntity(event);
                    if (EntityTypes.isTypeInstanceOf(packet.getEntityType(), EntityTypes.LIVINGENTITY)) {
                        viewer.spawn(packet.getEntityId(), packet.getUUID().orElse(null), toPoint(packet.getPosition()), now);
                    }
                    break;
                }
                case ENTITY_RELATIVE_MOVE: {
                    WrapperPlayServerEntityRelativeMove packet = new WrapperPlayServerEntityRelativeMove(event);
                    boolean newerThan8 = user.getClientVersion() != null && user.getClientVersion().getProtocolVersion() > 47;
                    viewer.relative(packet.getEntityId(), packet.getDeltaX(), packet.getDeltaY(), packet.getDeltaZ(), newerThan8);
                    sendAfter(event, user, inbox.transactions.prepareEntityMove(user, packet.getEntityId(), now));
                    break;
                }
                case ENTITY_RELATIVE_MOVE_AND_ROTATION: {
                    WrapperPlayServerEntityRelativeMoveAndRotation packet = new WrapperPlayServerEntityRelativeMoveAndRotation(event);
                    boolean newerThan8 = user.getClientVersion() != null && user.getClientVersion().getProtocolVersion() > 47;
                    viewer.relative(packet.getEntityId(), packet.getDeltaX(), packet.getDeltaY(), packet.getDeltaZ(), newerThan8);
                    sendAfter(event, user, inbox.transactions.prepareEntityMove(user, packet.getEntityId(), now));
                    break;
                }
                case ENTITY_ROTATION: {
                    WrapperPlayServerEntityRotation packet = new WrapperPlayServerEntityRotation(event);
                    viewer.look(packet.getEntityId());
                    break;
                }
                case ENTITY_TELEPORT: {
                    WrapperPlayServerEntityTeleport packet = new WrapperPlayServerEntityTeleport(event);
                    RelativeFlag flags = packet.getRelativeFlags();
                    if (flags != null && (flags.has(RelativeFlag.X) || flags.has(RelativeFlag.Y) || flags.has(RelativeFlag.Z))) {
                        viewer.remove(packet.getEntityId());
                    } else {
                        boolean newerThan8 = user.getClientVersion() != null && user.getClientVersion().getProtocolVersion() > 47;
                        viewer.absolute(packet.getEntityId(), toPoint(packet.getPosition()), newerThan8);
                        sendAfter(event, user, inbox.transactions.prepareEntityMove(user, packet.getEntityId(), now));
                    }
                    break;
                }
                case ENTITY_POSITION_SYNC: {
                    WrapperPlayServerEntityPositionSync packet = new WrapperPlayServerEntityPositionSync(event);
                    boolean newerThan8 = user.getClientVersion() != null && user.getClientVersion().getProtocolVersion() > 47;
                    viewer.absolute(packet.getId(), toPoint(packet.getValues().getPosition()), newerThan8);
                    sendAfter(event, user, inbox.transactions.prepareEntityMove(user, packet.getId(), now));
                    break;
                }
                case DESTROY_ENTITIES: {
                    for (int entityId : new WrapperPlayServerDestroyEntities(event).getEntityIds()) {
                        viewer.remove(entityId);
                    }
                    break;
                }
                case RESPAWN: {
                    viewer.clear();
                    inbox.transactions.clear();
                    break;
                }
                default:
                    break;
            }
        } catch (RuntimeException | LinkageError ex) {
            viewer.clear();
            if (!warned) {
                warned = true;
                logger.warning("无法追踪 " + event.getPacketType() + "，切换为服务端位置历史。 " + ex);
            }
        }
    }

    private Input decodeClientPacket(PacketReceiveEvent event) throws ReflectiveOperationException {
        PacketTypeCommon type = event.getPacketType();
        if (type == CLIENT_TICK_END) {
            return new Input(Type.TICK_END, 0);
        }
        if (WrapperPlayClientPlayerFlying.isFlying(type)) {
            WrapperPlayClientPlayerFlying packet = new WrapperPlayClientPlayerFlying(event);
            Location location = packet.getLocation();
            Input input = new Input(Type.MOVE, 0);
            if (packet.hasPositionChanged()) {
                input.position = new Point(location.getX(), location.getY(), location.getZ());
            }
            input.hasRotation = packet.hasRotationChanged();
            input.yaw = location.getYaw();
            input.pitch = location.getPitch();
            input.onGround = packet.isOnGround();
            return input;
        }
        if (type == ANIMATION || ((PacketType.Play.Client) type).name().equals("PUNCH")) {
            return new Input(Type.SWING, 0);
        }
        if (type == INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity packet = new WrapperPlayClientInteractEntity(event);
            if (packet.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                return new Input(Type.ATTACK, packet.getEntityId());
            }
        } else if (((PacketType.Play.Client) type).name().equals("ATTACK") && modernAttackConstructor != null) {
            int entityId = (Integer) modernAttackEntityId.invoke(modernAttackConstructor.newInstance(event));
            return new Input(Type.ATTACK, entityId);
        } else if (type == HELD_ITEM_CHANGE) {
            return new Input(Type.SLOT, new WrapperPlayClientHeldItemChange(event).getSlot());
        } else if (type == PLAYER_BLOCK_PLACEMENT) {
            WrapperPlayClientPlayerBlockPlacement packet = new WrapperPlayClientPlayerBlockPlacement(event);
            Input input = new Input(Type.BLOCK_PLACE, packet.getFaceId());
            Vector3f cursor = packet.getCursorPosition();
            if (cursor != null) {
                input.vx = cursor.getX();
                input.vy = cursor.getY();
                input.vz = cursor.getZ();
            } else {
                input.vx = Double.NaN;
            }
            return input;
        } else if (type == USE_ITEM) {
            return new Input(Type.USE_ITEM, 0);
        } else if (type == PLAYER_DIGGING) {
            DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
            if (action == DiggingAction.RELEASE_USE_ITEM) {
                return new Input(Type.RELEASE, 0);
            }
            if (action == DiggingAction.START_DIGGING) {
                return new Input(Type.DIG, 0);
            }
        } else if (type == ENTITY_ACTION) {
            WrapperPlayClientEntityAction.Action action = new WrapperPlayClientEntityAction(event).getAction();
            if (action == WrapperPlayClientEntityAction.Action.START_SPRINTING) {
                return new Input(Type.START_SPRINT, 0);
            }
            if (action == WrapperPlayClientEntityAction.Action.STOP_SPRINTING) {
                return new Input(Type.STOP_SPRINT, 0);
            }
            if (action == WrapperPlayClientEntityAction.Action.START_SNEAKING) {
                return new Input(Type.START_SNEAK, 0);
            }
            if (action == WrapperPlayClientEntityAction.Action.STOP_SNEAKING) {
                return new Input(Type.STOP_SNEAK, 0);
            }
        }
        return null;
    }
}
