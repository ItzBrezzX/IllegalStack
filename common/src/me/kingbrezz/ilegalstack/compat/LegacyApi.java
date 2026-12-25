package me.kingbrezz.ilegalstack.compat;

import java.util.ArrayList;
import java.util.List;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import org.apache.logging.log4j.Logger;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.Vehicle;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;

/** What to do on servers that predate a newer API method. */
public final class LegacyApi {

    private LegacyApi() {
    }

    public static ItemStack mainHand(PlayerInventory inventory) {
        return inventory.getItemInHand();
    }

    public static void setMainHand(PlayerInventory inventory, ItemStack item) {
        inventory.setItemInHand(item);
    }

    public static ItemStack[] storage(Inventory inventory) {
        return inventory.getContents();
    }

    public static ItemStack[] craftingStorage(CraftingInventory inventory) {
        return inventory.getContents();
    }

    public static boolean removePassenger(Entity vehicle, Entity passenger) {
        return vehicle.eject();
    }

    public static List<Entity> passengers(Vehicle vehicle) {
        List<Entity> passengers = new ArrayList<Entity>();
        Entity passenger = vehicle.getPassenger();
        if (passenger != null) {
            passengers.add(passenger);
        }
        return passengers;
    }

    public static String entityName(Entity entity) {
        return entity.getType().name();
    }

    public static void entityMessage(Entity entity, String message) {
        if (entity instanceof CommandSender) {
            ((CommandSender) entity).sendMessage(message);
        }
    }

    public static PotionMeta potionMeta(ThrownPotion potion) {
        return (PotionMeta) potion.getItem().getItemMeta();
    }

    public static HoverEvent hover(String text) {
        return new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ComponentBuilder(text).create());
    }

    // Log4j on 1.8 to 1.11 only has the varargs form of these methods.

    public static void info(Logger log, String message, Object a) {
        log.info(message, new Object[] {a});
    }

    public static void info(Logger log, String message, Object a, Object b) {
        log.info(message, new Object[] {a, b});
    }

    public static void warn(Logger log, String message, Object a) {
        log.warn(message, new Object[] {a});
    }

    public static void warn(Logger log, String message, Object a, Object b) {
        log.warn(message, new Object[] {a, b});
    }

    public static void warn(Logger log, String message, Object a, Object b, Object c, Object d, Object e) {
        log.warn(message, new Object[] {a, b, c, d, e});
    }

    public static void error(Logger log, String message, Object a) {
        log.error(message, new Object[] {a});
    }

    public static void error(Logger log, String message, Object a, Object b) {
        log.error(message, new Object[] {a, b});
    }
}
