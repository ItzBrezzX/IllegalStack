package me.kingbrezz.ilegalstack.compat;

import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

/** Registers the mount event, whose package differs between server versions. */
public final class MountBridge {

    private static final String[] EVENT_CLASSES = {
        "org.bukkit.event.entity.EntityMountEvent",
        "org.spigotmc.event.entity.EntityMountEvent"
    };

    private MountBridge() {
    }

    static void register(Object listener) {
        final Class<? extends Event> type = eventClass();
        final Plugin plugin = Bukkit.getPluginManager().getPlugin("IlegalStack");
        if (type == null) {
            Bukkit.getLogger().warning("[IlegalStack] EntityMountEvent not found, mount protection is off.");
            return;
        }
        final Method handler;
        try {
            handler = listener.getClass().getMethod("onEntityMount", Event.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
        EventExecutor executor = new EventExecutor() {
            @Override
            public void execute(Listener source, Event event) throws EventException {
                if (!type.isInstance(event)) {
                    return;
                }
                try {
                    handler.invoke(source, event);
                } catch (ReflectiveOperationException e) {
                    throw new EventException(e);
                }
            }
        };
        Bukkit.getPluginManager().registerEvent(type, (Listener) listener, EventPriority.NORMAL, executor, plugin);
    }

    private static Class<? extends Event> eventClass() {
        for (String name : EVENT_CLASSES) {
            try {
                return Class.forName(name).asSubclass(Event.class);
            } catch (ClassNotFoundException tryNext) {
                // Not on this server version.
            }
        }
        return null;
    }

    public static Entity mount(Event event) {
        return (Entity) read(event, "getMount");
    }

    public static Entity rider(Event event) {
        return (Entity) read(event, "getEntity");
    }

    public static void cancel(Event event, boolean cancelled) {
        try {
            event.getClass().getMethod("setCancelled", boolean.class).invoke(event, cancelled);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object read(Event event, String getter) {
        try {
            return event.getClass().getMethod(getter).invoke(event);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
