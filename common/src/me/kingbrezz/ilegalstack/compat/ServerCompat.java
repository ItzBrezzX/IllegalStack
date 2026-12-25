package me.kingbrezz.ilegalstack.compat;

import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;

/** Version independent access to API members that were renamed, moved or removed. */
public final class ServerCompat {

    private static final Map<String, String> LEGACY_MATERIALS = new HashMap<String, String>();
    private static final Map<String, String> NEW_ENCHANTS = new HashMap<String, String>();

    static {
        String[] materials = {
            "GRASS_BLOCK:GRASS", "WRITABLE_BOOK:BOOK_AND_QUILL", "SPAWNER:MOB_SPAWNER",
            "RAIL:RAILS", "END_STONE:ENDER_STONE", "SUGAR_CANE:SUGAR_CANE_BLOCK",
            "PISTON:PISTON_BASE", "MOVING_PISTON:PISTON_MOVING_PIECE", "END_PORTAL:ENDER_PORTAL",
            "MUSHROOM_STEW:MUSHROOM_SOUP", "BEEF:RAW_BEEF", "CHICKEN:RAW_CHICKEN",
            "COD:RAW_FISH", "COOKED_COD:COOKED_FISH", "PORKCHOP:PORK",
            "COOKED_PORKCHOP:GRILLED_PORK", "ENCHANTED_GOLDEN_APPLE:GOLDEN_APPLE",
            "CARROT:CARROT_ITEM", "POTATO:POTATO_ITEM"
        };
        for (String pair : materials) {
            String[] p = pair.split(":");
            LEGACY_MATERIALS.put(p[0], p[1]);
        }
        NEW_ENCHANTS.put("ARROW_INFINITE", "INFINITY");
        NEW_ENCHANTS.put("DURABILITY", "UNBREAKING");
        NEW_ENCHANTS.put("LOOT_BONUS_MOBS", "LOOTING");
    }

    private ServerCompat() {
    }

    /** Runs at the end of the main listener's constructor. */
    public static void afterListenerInit(Object listener) {
        int minor = Versions.minor();
        if (minor >= 14) {
            call(listener, "setIs114", Boolean.TRUE);
            call(listener, "is115", Boolean.TRUE);
        }
        if (minor >= 16) {
            call(listener, "setIs116", Boolean.TRUE);
        }
        MountBridge.register(listener);
    }

    private static void call(Object target, String name, Boolean value) {
        try {
            target.getClass().getMethod(name, Boolean.class).invoke(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot apply version flag " + name, e);
        }
    }

    public static Material material(String name) {
        String legacy = LEGACY_MATERIALS.get(name);
        if (legacy != null && Versions.minor() < 13) {
            Material found = constant(Material.class, legacy);
            if (found != null) {
                return found;
            }
        }
        return constant(Material.class, name);
    }

    public static Enchantment enchantment(String oldName) {
        String newName = NEW_ENCHANTS.get(oldName);
        Object found = newName == null ? null : field(Enchantment.class, newName);
        return (Enchantment) (found != null ? found : field(Enchantment.class, oldName));
    }

    public static InventoryType inventoryType(String name) {
        return constant(InventoryType.class, name);
    }

    public static PotionType uncraftablePotion() {
        return constant(PotionType.class, "UNCRAFTABLE");
    }

    public static PotionData potionData(PotionMeta meta) {
        return (PotionData) invoke(PotionMeta.class, meta, "getBasePotionData");
    }

    public static PotionType potionType(PotionData data) {
        return data == null ? null : (PotionType) invoke(data.getClass(), data, "getType");
    }

    // InventoryView became an interface in 1.21, so it is only touched through reflection.

    public static String title(InventoryView view) {
        Object title = invoke(InventoryView.class, view, "getTitle");
        if (title == null) {
            title = invoke(Inventory.class, topInventory(view), "getTitle");
        }
        return title == null ? "" : (String) title;
    }

    public static Inventory topInventory(InventoryView view) {
        return (Inventory) invoke(InventoryView.class, view, "getTopInventory");
    }

    public static HumanEntity player(InventoryView view) {
        return (HumanEntity) invoke(InventoryView.class, view, "getPlayer");
    }

    public static int countSlots(InventoryView view) {
        return (Integer) invoke(InventoryView.class, view, "countSlots");
    }

    public static void close(InventoryView view) {
        invoke(InventoryView.class, view, "close");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> T constant(Class<T> type, String name) {
        Object value = field(type, name);
        return (T) value;
    }

    private static Object field(Class<?> type, String name) {
        try {
            return type.getField(name).get(null);
        } catch (NoSuchFieldException absentOnThisVersion) {
            return null;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Returns null when the method does not exist on this server version. */
    private static Object invoke(Class<?> type, Object target, String name) {
        try {
            return type.getMethod(name).invoke(target);
        } catch (NoSuchMethodException absentOnThisVersion) {
            return null;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalStateException(cause);
        }
    }
}
