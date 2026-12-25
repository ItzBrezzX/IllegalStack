package org.bukkit.plugin;
public interface PluginManager { Plugin getPlugin(String n); void registerEvent(Class<? extends org.bukkit.event.Event> c, org.bukkit.event.Listener l, org.bukkit.event.EventPriority p, EventExecutor e, Plugin pl); }
