package dev.starry.ac.compat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class FoliaScheduler {
    private final Plugin plugin;
    private final boolean folia;
    private final Object globalRegionScheduler;
    private final Method globalRunMethod;
    private final Method globalRunAtFixedRateMethod;
    private final Method entitySchedulerMethod;
    private final Method entityRunMethod;
    private final Method entityRunDelayedMethod;
    private final Method entityRunAtFixedRateMethod;
    private final Method scheduledTaskCancelMethod;
    private final Method isOwnedByCurrentRegionMethod;
    private final Object asyncScheduler;
    private final Method asyncRunNowMethod;

    public FoliaScheduler(Plugin plugin) {
        this.plugin = plugin;
        Object globalSched = null;
        Method gRun = null;
        Method gFixed = null;
        Method eSched = null;
        Method eRun = null;
        Method eDelayed = null;
        Method eFixed = null;
        Method cancelMethod = null;
        Method ownedEntityMethod = null;
        Object aSched = null;
        Method aRunNow = null;
        boolean isFolia = false;
        try {
            Method getGlobal = Bukkit.class.getMethod("getGlobalRegionScheduler");
            globalSched = getGlobal.invoke(null);
            gRun = globalSched.getClass().getMethod("run", Plugin.class, Consumer.class);
            gFixed = globalSched.getClass().getMethod("runAtFixedRate", Plugin.class, Consumer.class, long.class, long.class);

            eSched = Entity.class.getMethod("getScheduler");
            Class<?> entitySchedClass = eSched.getReturnType();
            eRun = entitySchedClass.getMethod("run", Plugin.class, Consumer.class, Runnable.class);
            eDelayed = entitySchedClass.getMethod("runDelayed", Plugin.class, Consumer.class, Runnable.class, long.class);
            eFixed = entitySchedClass.getMethod("runAtFixedRate", Plugin.class, Consumer.class, Runnable.class, long.class, long.class);
            cancelMethod = eFixed.getReturnType().getMethod("cancel");

            try {
                ownedEntityMethod = Bukkit.class.getMethod("isOwnedByCurrentRegion", Entity.class);
            } catch (ReflectiveOperationException ignored) {
                ownedEntityMethod = null;
            }

            Method getAsync = Bukkit.class.getMethod("getAsyncScheduler");
            aSched = getAsync.invoke(null);
            aRunNow = aSched.getClass().getMethod("runNow", Plugin.class, Consumer.class);
            isFolia = true;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            isFolia = false;
        }
        this.folia = isFolia;
        this.globalRegionScheduler = globalSched;
        this.globalRunMethod = gRun;
        this.globalRunAtFixedRateMethod = gFixed;
        this.entitySchedulerMethod = eSched;
        this.entityRunMethod = eRun;
        this.entityRunDelayedMethod = eDelayed;
        this.entityRunAtFixedRateMethod = eFixed;
        this.scheduledTaskCancelMethod = cancelMethod;
        this.isOwnedByCurrentRegionMethod = ownedEntityMethod;
        this.asyncScheduler = aSched;
        this.asyncRunNowMethod = aRunNow;
    }

    public boolean isFolia() {
        return folia;
    }

    public boolean isOwnedByCurrentRegion(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (!folia || isOwnedByCurrentRegionMethod == null) {
            return true;
        }
        try {
            Object result = isOwnedByCurrentRegionMethod.invoke(null, entity);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    public void runGlobal(Runnable task) {
        if (folia && globalRegionScheduler != null && globalRunMethod != null) {
            try {
                Consumer<Object> consumer = taskObj -> task.run();
                globalRunMethod.invoke(globalRegionScheduler, plugin, consumer);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        Bukkit.getScheduler().runTask(plugin, task);
    }

    public void runGlobalFixedRate(Runnable task, long initialDelayTicks, long periodTicks) {
        if (folia && globalRegionScheduler != null && globalRunAtFixedRateMethod != null) {
            try {
                long init = Math.max(1L, initialDelayTicks);
                long period = Math.max(1L, periodTicks);
                Consumer<Object> consumer = taskObj -> task.run();
                globalRunAtFixedRateMethod.invoke(globalRegionScheduler, plugin, consumer, init, period);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, task, initialDelayTicks, periodTicks);
    }

    public void runEntity(Entity entity, Runnable task) {
        if (folia && entity != null && entitySchedulerMethod != null && entityRunMethod != null) {
            try {
                Object sched = entitySchedulerMethod.invoke(entity);
                if (sched != null) {
                    Consumer<Object> consumer = taskObj -> task.run();
                    entityRunMethod.invoke(sched, plugin, consumer, null);
                    return;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        Bukkit.getScheduler().runTask(plugin, task);
    }

    public Runnable runEntityFixedRate(Entity entity, Runnable task, long initialDelayTicks, long periodTicks) {
        if (folia && entity != null && entitySchedulerMethod != null && entityRunAtFixedRateMethod != null) {
            try {
                Object sched = entitySchedulerMethod.invoke(entity);
                if (sched != null) {
                    long init = Math.max(1L, initialDelayTicks);
                    long period = Math.max(1L, periodTicks);
                    Consumer<Object> consumer = taskObj -> task.run();
                    Object handle = entityRunAtFixedRateMethod.invoke(sched, plugin, consumer, null, init, period);
                    if (handle != null && scheduledTaskCancelMethod != null) {
                        return () -> {
                            try {
                                scheduledTaskCancelMethod.invoke(handle);
                            } catch (ReflectiveOperationException | RuntimeException ignored) {
                            }
                        };
                    }
                    return () -> {
                    };
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        BukkitTask bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, task, initialDelayTicks, periodTicks);
        return bukkitTask::cancel;
    }

    public void runEntityDelayed(Entity entity, Runnable task, long delayTicks) {
        if (folia && entity != null && entitySchedulerMethod != null && entityRunDelayedMethod != null) {
            try {
                Object sched = entitySchedulerMethod.invoke(entity);
                if (sched != null) {
                    Consumer<Object> consumer = taskObj -> task.run();
                    entityRunDelayedMethod.invoke(sched, plugin, consumer, null, Math.max(1L, delayTicks));
                    return;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
    }

    public void runAsync(Runnable task) {
        if (folia && asyncScheduler != null && asyncRunNowMethod != null) {
            try {
                Consumer<Object> consumer = taskObj -> task.run();
                asyncRunNowMethod.invoke(asyncScheduler, plugin, consumer);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
    }

    public void teleportEntity(Entity entity, Location location) {
        if (folia && entity != null) {
            try {
                Method teleAsync = Entity.class.getMethod("teleportAsync", Location.class);
                teleAsync.invoke(entity, location);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        entity.teleport(location);
    }
}
