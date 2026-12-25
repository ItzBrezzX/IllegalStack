import java.lang.reflect.*;
import java.util.*;
import java.lang.invoke.*;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.tree.*;
import me.kingbrezz.ilegalstack.compat.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.*;

public class LegacyTest {
    static int passed, total;
    static void check(String what, boolean ok) { total++; if (ok) passed++; else System.out.println("FAIL " + what); }
    static Object guard(String prefix, Class<?> first, Object... args) throws Throwable {
        Class<?> g = Class.forName("me.kingbrezz.ilegalstack.compat.Guard");
        ClassNode node = new ClassNode();
        new ClassReader(g.getResourceAsStream("Guard.class").readAllBytes()).accept(node, 0);
        for (MethodNode m : node.methods) {
            if (!m.name.startsWith(prefix)) continue;
            MethodType type = MethodType.fromMethodDescriptorString(m.desc, g.getClassLoader());
            if (type.parameterType(0) == first)
                return MethodHandles.publicLookup().findStatic(g, m.name, type).invokeWithArguments(args);
        }
        throw new AssertionError("no guard " + prefix);
    }
    static <T> T fake(Class<T> type, Map<String, Object> answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
            (p, m, a) -> answers.get(m.getName())));
    }
    public static class Listen implements Listener {
        public int calls;
        public void onEntityMount(Event e) { calls++; MountBridge.cancel(e, true); }
    }
    public static void main(String[] args) throws Throwable {
        ItemStack item = new ItemStack();
        ItemStack[] contents = {item};
        PlayerInventory inv = fake(PlayerInventory.class, Map.of("getItemInHand", item, "getContents", contents));
        check("main hand falls back", guard("getItemInMainHand", PlayerInventory.class, inv) == item);
        check("off hand is empty", guard("getItemInOffHand", PlayerInventory.class, inv) == null);
        check("storage falls back", guard("getStorageContents", Inventory.class, inv) == contents);
        Entity rider = fake(Entity.class, Map.of());
        Vehicle cart = fake(Vehicle.class, Map.of("getPassenger", rider));
        check("passengers fall back", ((List<?>) guard("getPassengers", Vehicle.class, cart)).get(0) == rider);
        check("grass name", ServerCompat.material("GRASS_BLOCK").name().equals("GRASS"));
        check("book name", ServerCompat.material("WRITABLE_BOOK").name().equals("BOOK_AND_QUILL"));
        check("carrot item", ServerCompat.material("CARROT").name().equals("CARROT_ITEM"));
        check("missing material", ServerCompat.material("CAVE_AIR") == null);
        check("old enchant name", ServerCompat.enchantment("DURABILITY") != null);

        final EventExecutor[] registered = new EventExecutor[1];
        final Plugin plugin = fake(Plugin.class, Map.of());
        org.bukkit.Bukkit.pm = new PluginManager() {
            public Plugin getPlugin(String n) { return plugin; }
            public void registerEvent(Class<? extends Event> c, Listener l, EventPriority p, EventExecutor e, Plugin pl) {
                registered[0] = e;
            }
        };
        Listen listener = new Listen();
        Method register = MountBridge.class.getDeclaredMethod("register", Object.class);
        register.setAccessible(true);
        register.invoke(null, listener);
        org.spigotmc.event.entity.EntityMountEvent event = new org.spigotmc.event.entity.EntityMountEvent();
        registered[0].execute(listener, event);
        check("mount event reaches handler", listener.calls == 1 && event.cancelled);
        System.out.println("legacy behaviour: " + passed + "/" + total);
    }
}
