package dev.starry.ac.compat;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import java.lang.reflect.Method;
import java.util.*;
import java.util.logging.Logger;
 public final class Compatibility {
    public static final class Client {
        public final int protocol;
        public final boolean bedrock;
        public final boolean via;
        Client(int protocol, boolean bedrock, boolean via) {
            this.protocol = protocol;
            this.bedrock = bedrock;
            this.via = via;
        }
        public boolean legacy() {
            return protocol <= 47;
        }
        public String describe() {
            return (bedrock ? "Bedrock" : "Java") + " / " + (protocol > 0 ? protocol : "?") + (via ? " (ViaVersion)" : "");
        }
    }
    private static final class Endpoint {
        public final Method api;
        public final Method lookup;
        Endpoint(ClassLoader loader, String type, String factory, String methodName) throws ReflectiveOperationException {
            Class<?> targetClass = Class.forName(type, true, loader);
            api = targetClass.getMethod(factory);
            lookup = api.getReturnType().getMethod(methodName, UUID.class);
        }
        Object get(UUID playerId) throws ReflectiveOperationException {
            return lookup.invoke(api.invoke(null), playerId);
        }
    }
    private final Logger logger;
    public final boolean attackSwings;
    private final Set<String> warned = new HashSet<>();
    private final Endpoint floodgate;
    private final Endpoint geyser;
    private final Endpoint via;
    private final Method minHeightMethod = findMethod(World.class, "getMinHeight");
    private final Method glidingMethod = findMethod(Player.class, "isGliding");
    private final Method swimmingMethod = findMethod(Player.class, "isSwimming");
    private final Method riptideMethod = findMethod(Player.class, "isRiptiding");
    private final Method handRaisedMethod = findMethod(Player.class, "isHandRaised");
    private final Method breakSpeedMethod = findMethod(Block.class, "getBreakSpeed", Player.class);
    private final Method pingMethod = findMethod(Player.class, "getPing");
    private final Method boundingBoxMethod = findMethod(Entity.class, "getBoundingBox");
    private final Method boxWidthXMethod;
    private final Method boxWidthZMethod;
    private final Method boxHeightMethod;
    private Method attributeMethod;
    private Method attributeValueMethod;
    private Object attackRangeComponent;
    private Method itemComponentMethod;
    private Method maxReachMethod;
    private Method hitboxMarginMethod;
    private final Map<String, Object> attributes = new HashMap<>();
    public Compatibility(Logger logger) {
        this.logger = logger;
        attackSwings = PacketEvents.getAPI().getServerManager().getVersion().getProtocolVersion() >= 777;
        floodgate = hook("floodgate", "org.geysermc.floodgate.api.FloodgateApi", "getInstance", "isFloodgatePlayer");
        geyser = hook("Geyser-Spigot", "org.geysermc.geyser.api.GeyserApi", "api", "isBedrockPlayer");
        via = hook("ViaVersion", "com.viaversion.viaversion.api.Via", "getAPI", "getPlayerProtocolVersion", "getPlayerVersion");
        if (boundingBoxMethod != null) {
            Class<?> boxClass = boundingBoxMethod.getReturnType();
            boxWidthXMethod = findMethod(boxClass, "getWidthX");
            boxWidthZMethod = findMethod(boxClass, "getWidthZ");
            boxHeightMethod = findMethod(boxClass, "getHeight");
        }
        else {
            boxWidthXMethod = null;
            boxWidthZMethod = null;
            boxHeightMethod = null;
        }
        try {
            Class<?> types = Class.forName("io.papermc.paper.datacomponent.DataComponentTypes");
            Class<?> component = Class.forName("io.papermc.paper.datacomponent.DataComponentType$Valued");
            Class<?> range = Class.forName("io.papermc.paper.datacomponent.item.AttackRange");
            itemComponentMethod = ItemStack.class.getMethod("getData", component);
            maxReachMethod = range.getMethod("maxReach");
            hitboxMarginMethod = range.getMethod("hitboxMargin");
            attackRangeComponent = types.getField("ATTACK_RANGE").get(null);
        }
        catch (ReflectiveOperationException | LinkageError ignored) {}
        try {
            Class<?> attributeType = Class.forName("org.bukkit.attribute.Attribute");
            attributeMethod = LivingEntity.class.getMethod("getAttribute", attributeType);
            attributeValueMethod = attributeMethod.getReturnType().getMethod("getValue");
            for (String key : Arrays.asList("MOVEMENT_SPEED", "JUMP_STRENGTH", "STEP_HEIGHT", "GRAVITY", "SCALE", "BLOCK_INTERACTION_RANGE", "ENTITY_INTERACTION_RANGE", "BLOCK_BREAK_SPEED", "KNOCKBACK_RESISTANCE")) {
                for (String prefix : Arrays.asList("", "GENERIC_", "PLAYER_")) {
                    try {
                        attributes.put(key, attributeType.getField(prefix + key).get(null));
                        break;
                    }
                    catch (NoSuchFieldException ignored) {}
                }
            }
        }
        catch (ClassNotFoundException ignored) {}
        catch (ReflectiveOperationException | LinkageError ex) {
            warn("属性 API", ex);
        }
    }
    private Endpoint hook(String pluginName, String type, String factory, String... lookups) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(pluginName);
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        for (String lookup : lookups) {
            try {
                return new Endpoint(plugin.getClass().getClassLoader(), type, factory, lookup);
            }
            catch (ReflectiveOperationException | LinkageError ex) {
                if (lookup.equals(lookups[lookups.length - 1])) {
                    warn(pluginName, ex);
                }
            }
        }
        return null;
    }
    private void warn(String name, Throwable error) {
        if (warned.add(name)) {
            logger.warning(name + " 接口不可用，已使用兼容分支。 " + error);
        }
    }
    public String status() {
        return "ViaVersion=" + (via != null) + " Geyser=" + (geyser != null) + " Floodgate=" + (floodgate != null);
    }
    private boolean matches(Endpoint endpoint, UUID playerId) {
        if (endpoint == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(endpoint.get(playerId));
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            warn(endpoint.lookup.getName(), ex);
            return false;
        }
    }
    public Client client(Player player) {
        UUID playerId = player.getUniqueId();
        boolean bedrock = matches(floodgate, playerId) || matches(geyser, playerId);
        if (via != null) {
            try {
                Object version = via.get(playerId);
                if (version != null) {
                    int number = version instanceof Number ? ((Number) version).intValue() : (Integer) via.lookup.getReturnType().getMethod("getVersion").invoke(version);
                    if (number > 0) {
                        return new Client(number, bedrock, true);
                    }
                }
            }
            catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                warn("ViaVersion", ex);
            }
        }
        try {
            ClientVersion clientVersion = PacketEvents.getAPI().getPlayerManager().getClientVersion(player);
            if (clientVersion != null) {
                return new Client(clientVersion.getProtocolVersion(), bedrock, false);
            }
        }
        catch (RuntimeException | LinkageError ex) {
            warn("PacketEvents client", ex);
        }
        return new Client(-1, bedrock, false);
    }
    private static Method findMethod(Class<?> owner, String name, Class<?>... args) {
        try {
            return owner.getMethod(name, args);
        }
        catch (NoSuchMethodException ignored) {
            return null;
        }
    }
    private static boolean invokeBoolean(Player player, Method method) {
        if (method == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(method.invoke(player));
        }
        catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
    public boolean special(Player player) {
        return player.isFlying() || player.getAllowFlight() || player.isInsideVehicle() || player.isSleeping() || invokeBoolean(player, glidingMethod) || invokeBoolean(player, swimmingMethod) || invokeBoolean(player, riptideMethod);
    }
    public boolean using(Player player, boolean packetTrackedUse) {
        if (player.isBlocking()) {
            return true;
        }
        if (handRaisedMethod != null) {
            return invokeBoolean(player, handRaisedMethod) || packetTrackedUse;
        }
        return packetTrackedUse;
    }
    public int minHeight(World world) {
        if (minHeightMethod != null) {
            try {
                return (Integer) minHeightMethod.invoke(world);
            }
            catch (ReflectiveOperationException ignored) {}
        }
        return 0;
    }
    public int ping(Player player) {
        try {
            if (pingMethod != null) {
                return Math.max(0, (Integer) pingMethod.invoke(player));
            }
            return Math.max(0, PacketEvents.getAPI().getPlayerManager().getPing(player));
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            warn("ping", ex);
            return 0;
        }
    }
    public double attribute(LivingEntity entity, String name, double fallback) {
        Object key = attributes.get(name);
        if (key == null || attributeMethod == null) {
            return fallback;
        }
        try {
            Object instance = attributeMethod.invoke(entity, key);
            if (instance != null) {
                return ((Number) attributeValueMethod.invoke(instance)).doubleValue();
            }
        }
        catch (ReflectiveOperationException | RuntimeException ex) {
            warn(name, ex);
        }
        return fallback;
    }
     public double[] entityDimensions(LivingEntity entity) {
        if (boundingBoxMethod == null || boxWidthXMethod == null || boxHeightMethod == null) {
            return null;
        }
        try {
            Object box = boundingBoxMethod.invoke(entity);
            if (box != null) {
                double widthX = ((Number) boxWidthXMethod.invoke(box)).doubleValue();
                double widthZ = boxWidthZMethod != null ? ((Number) boxWidthZMethod.invoke(box)).doubleValue() : widthX;
                double height = ((Number) boxHeightMethod.invoke(box)).doubleValue();
                double width = Math.max(widthX, widthZ);
                if (width > 0.05 && height > 0.05) {
                    return new double[] {
                        width, height
                    }
                    ;
                }
            }
        }
        catch (ReflectiveOperationException | RuntimeException ignored) {}
        return null;
    }
    public double breakProgress(Block block, Player player) {
        if (breakSpeedMethod != null) {
            try {
                return ((Number) breakSpeedMethod.invoke(block, player)).doubleValue();
            }
            catch (ReflectiveOperationException ignored) {}
        }
        return -1.0;
    }
    public static final class Range {
        public final double reach;
        public final double margin;
        Range(double reach, double margin) {
            this.reach = reach;
            this.margin = margin;
        }
    }
    @SuppressWarnings("deprecation")
    public Range range(Player player) {
        double base = attribute(player, "ENTITY_INTERACTION_RANGE", 3.0);
        ItemStack stack = player.getItemInHand();
        if (stack != null && stack.getType().name().endsWith("_SPEAR")) {
            return null;
        }
        if (attackRangeComponent != null && stack != null && stack.getType() != Material.AIR) {
            try {
                Object data = itemComponentMethod.invoke(stack, attackRangeComponent);
                if (data != null) {
                    double reach = ((Number) maxReachMethod.invoke(data)).doubleValue();
                    double margin = ((Number) hitboxMarginMethod.invoke(data)).doubleValue();
                    return new Range(Math.max(base, reach), Math.max(0.0, margin));
                }
            }
            catch (ReflectiveOperationException | RuntimeException ex) {
                warn("物品交互距离", ex);
                return null;
            }
        }
        return new Range(base, 0.0);
    }
}
