import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.commons.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.io.*; import java.nio.file.*; import java.util.*;


/** Rewrites the version sensitive instructions of the original classes. */
public class Patcher implements Opcodes {
    static final String ROOT = "me/kingbrezz/ilegalstack/", COMPAT = ROOT + "compat/";
    static final String SERVER = COMPAT + "ServerCompat", MOUNT = COMPAT + "MountBridge";
    static final String GUARD = COMPAT + "Guard", LEGACY = COMPAT + "LegacyApi", PLATFORM = COMPAT + "Platform";

    /** API newer than 1.8: owner#method, with the LegacyApi fallback where a neutral value is not enough. */
    static final Map<String, String> NEWER = new HashMap<>();
    static {
        String table = """
            block/Block#getBlockData block/BlockState#getBlockData block/BlockState#setBlockData
            block/CreatureSpawner#getBlockData block/CreatureSpawner#setBlockData
            block/data/Directional#getFacing block/data/Waterlogged#isWaterlogged
            block/Container#getInventory block/Container#getLocation block/Container#getType block/Container#getWorld
            block/ShulkerBox#getInventory block/ShulkerBox#getLocation
            entity/ChestedHorse#isTamed entity/ChestedHorse#setCarryingChest
            entity/Entity#getPersistentDataContainer entity/Entity#getName=entityName
            entity/Entity#removePassenger=removePassenger entity/Entity#sendMessage=entityMessage
            entity/Player#isGliding entity/Player#setGliding entity/Player#isInvulnerable entity/Player#setInvulnerable
            entity/ThrownPotion#getPotionMeta=potionMeta entity/Vehicle#getPassengers=passengers
            entity/Vex#getCollidableExemptions entity/Villager#getVillagerExperience entity/Villager#setVillagerExperience
            inventory/CraftingInventory#getStorageContents=craftingStorage inventory/Inventory#getStorageContents=storage
            inventory/Inventory#getLocation
            inventory/PlayerInventory#getItemInMainHand=mainHand inventory/PlayerInventory#setItemInMainHand=setMainHand
            inventory/PlayerInventory#getItemInOffHand inventory/PlayerInventory#setItemInOffHand
            inventory/meta/Damageable#getDamage inventory/meta/Damageable#setDamage
            inventory/meta/ItemMeta#getAttributeModifiers inventory/meta/ItemMeta#hasAttributeModifiers
            inventory/meta/ItemMeta#removeAttributeModifier inventory/meta/ItemMeta#getPersistentDataContainer
            inventory/meta/ItemMeta#isUnbreakable inventory/meta/ItemMeta#setUnbreakable
            inventory/meta/ItemMeta#getItemFlags inventory/meta/ItemMeta#removeItemFlags
            event/entity/ProjectileHitEvent#getHitBlock event/entity/ProjectileHitEvent#getHitBlockFace
            event/player/PlayerFishEvent#getHook scheduler/BukkitTask#isCancelled
            attribute/AttributeModifier#getAmount attribute/AttributeModifier#getName
            Server#isStopping World#getNearbyEntities
            """;
        for (String entry : table.trim().split("\\s+")) {
            String[] p = entry.split("=");
            NEWER.put("org/bukkit/" + p[0], p.length > 1 ? p[1] : "");
        }
    }
    static final ClassNode guard = new ClassNode();
    static final Map<String, String> guards = new HashMap<>();
    static final Map<String, Integer> counts = new TreeMap<>();

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        for (Path file : Files.walk(dir).filter(p -> p.toString().endsWith(".class")).toList()) {
            ClassNode node = new ClassNode();
            new ClassReader(Files.readAllBytes(file)).accept(
                new ClassRemapper(node, new SimpleRemapper("io/netty/util/internal/ThreadLocalRandom",
                    "java/util/concurrent/ThreadLocalRandom")), ClassReader.EXPAND_FRAMES);
            for (MethodNode method : node.methods) patch(node, method);
            widenLambdaParameters(node, "org/bukkit/entity/ChestedHorse", "org/bukkit/entity/Entity");
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            Files.write(file, writer.toByteArray());
        }
        guard.version = V1_8;
        guard.access = ACC_PUBLIC | ACC_FINAL;
        guard.name = GUARD;
        guard.superName = "java/lang/Object";
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        guard.accept(writer);
        Files.createDirectories(dir.resolve(COMPAT));
        Files.write(dir.resolve(GUARD + ".class"), writer.toByteArray());
        counts.forEach((k, v) -> System.out.println(k + " = " + v));
    }

    static void count(String what) { counts.merge(what, 1, Integer::sum); }

    static MethodInsnNode call(String owner, String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, owner, name, desc, false);
    }

    static void patch(ClassNode node, MethodNode method) {
        if (node.name.equals(ROOT + "IlegalStack") && method.name.equals("setVersion")) {
            versionDetection(method);
            return;
        }
        if (method.name.equals("onEntityMount")) mountSignature(method);
        if (method.name.equals("onEnchantItemPrep")) ignoreMissingApi(node, method);
        if (node.name.equals(ROOT + "utils/SpigotMethods")) hoverText(method);
        boolean mainInit = node.name.equals(ROOT + "listeners/CoreProtectionListener") && method.name.equals("<init>");
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof LdcInsnNode l && ("io.papermc.paper.threadedregions.scheduler.AsyncScheduler".equals(l.cst)
                    || "org.bukkit.Server.getAsyncScheduler".equals(l.cst))) {
                l.cst = "io.papermc.paper.threadedregions.RegionizedServer";
                count("folia detection made exact");
            }
            if (insn.getOpcode() == RETURN && node.name.equals(ROOT + "IlegalStack")) platform(method, insn);
            if (insn instanceof TypeInsnNode t && t.getOpcode() == INSTANCEOF && t.desc.startsWith("org/bukkit/")) {
                method.instructions.set(t, instanceOfGuard(t.desc));
            } else if (insn instanceof FieldInsnNode f && f.getOpcode() == GETSTATIC) field(method, f);
            else if (insn instanceof MethodInsnNode m) invocation(method, m);
            else if (mainInit && insn instanceof LdcInsnNode l && ("V1_19".equals(l.cst) || "V1_21".equals(l.cst))) {
                l.cst = ((String) l.cst).toLowerCase(Locale.ROOT);
                count("fixed version check typo");
            } else if (mainInit && insn.getOpcode() == RETURN) {
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(call(SERVER, "afterListenerInit", "(Ljava/lang/Object;)V"));
                method.instructions.insertBefore(insn, hook);
                count("listener init hook");
            }
        }
    }

    static void versionDetection(MethodNode method) {
        String owner = ROOT + "IlegalStack", version = ROOT + "enums/ServerVersion";
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        InsnList code = method.instructions;
        code.add(call(COMPAT + "Versions", "detect", "()Ljava/lang/String;"));
        code.add(new VarInsnNode(ASTORE, 1));
        code.add(new VarInsnNode(ALOAD, 0));
        code.add(new VarInsnNode(ALOAD, 1));
        code.add(call(version, "valueOf", "(Ljava/lang/String;)L" + version + ";"));
        code.add(new FieldInsnNode(PUTFIELD, owner, "serverVersion", "L" + version + ";"));
        code.add(new VarInsnNode(ALOAD, 1));
        code.add(call(owner, "getString", "(Ljava/lang/String;)Ljava/lang/String;"));
        code.add(new FieldInsnNode(PUTSTATIC, owner, "version", "Ljava/lang/String;"));
        code.add(new InsnNode(RETURN));
        count("version detection replaced");
    }

    static void mountSignature(MethodNode method) {
        String old = "org/spigotmc/event/entity/EntityMountEvent", now = "org/bukkit/event/Event";
        method.desc = method.desc.replace(old, now);
        method.signature = null;
        if (method.visibleAnnotations != null) {
            method.visibleAnnotations.removeIf(a -> {
                if (!a.desc.endsWith("/EventHandler;")) return false;
                System.out.println("mount handler annotation values: " + a.values);
                return true;
            });
        }
        if (method.localVariables != null)
            method.localVariables.forEach(v -> v.desc = v.desc.replace(old, now));
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof FrameNode f && f.local != null) f.local.replaceAll(t -> old.equals(t) ? now : t);
        }
    }

    static void field(MethodNode method, FieldInsnNode f) {
        AbstractInsnNode replacement = null;
        InsnList code = new InsnList();
        if (f.owner.equals("org/bukkit/Material")) {
            code.add(new LdcInsnNode(f.name));
            code.add(call(SERVER, "material", "(Ljava/lang/String;)" + f.desc));
            count("material lookups");
        } else if (f.owner.equals("org/bukkit/enchantments/Enchantment")) {
            code.add(new LdcInsnNode(f.name));
            code.add(call(SERVER, "enchantment", "(Ljava/lang/String;)" + f.desc));
            count("enchantment lookups");
        } else if (f.owner.equals("org/bukkit/potion/PotionType") && f.name.equals("UNCRAFTABLE")) {
            code.add(call(SERVER, "uncraftablePotion", "()" + f.desc));
            count("potion type lookups");
        } else if (f.owner.equals("org/bukkit/event/inventory/InventoryType")) {
            code.add(new LdcInsnNode(f.name));
            code.add(call(SERVER, "inventoryType", "(Ljava/lang/String;)" + f.desc));
            count("inventory type lookups");
        } else return;
        method.instructions.insertBefore(f, code);
        method.instructions.remove(f);
    }

    static void invocation(MethodNode method, MethodInsnNode m) {
        String target = null, desc = null, owner = SERVER;
        if (m.owner.equals("org/bukkit/inventory/InventoryView")) {
            target = switch (m.name) {
                case "getTitle" -> "title";
                case "getTopInventory" -> "topInventory";
                case "getPlayer" -> "player";
                default -> m.name;
            };
        } else if (m.owner.equals("org/bukkit/inventory/meta/PotionMeta") && m.name.equals("getBasePotionData")) {
            target = "potionData";
        } else if (m.owner.equals("org/bukkit/potion/PotionData") && m.name.equals("getType")) {
            target = "potionType";
        } else if (m.owner.equals("org/spigotmc/event/entity/EntityMountEvent")) {
            owner = MOUNT;
            target = switch (m.name) {
                case "getMount" -> "mount";
                case "getEntity" -> "rider";
                default -> "cancel";
            };
            desc = "(Lorg/bukkit/event/Event;" + m.desc.substring(1);
        }
        if (target == null) {
            newerApi(method, m);
            return;
        }
        if (desc == null) desc = "(L" + m.owner + ";" + m.desc.substring(1);
        method.instructions.set(m, call(owner, target, desc));
        count("calls to " + owner.substring(owner.lastIndexOf('/') + 1));
    }

    static void platform(MethodNode method, AbstractInsnNode end) {
        String field, check;
        if (method.name.equals("checkForHybridEnvironment")) { field = "isHybridEnvironment"; check = "hybrid"; }
        else if (method.name.equals("checkForPaperServer")) { field = "isPaperServer"; check = "paper"; }
        else return;
        InsnList code = new InsnList();
        code.add(new FieldInsnNode(GETSTATIC, ROOT + "IlegalStack", field, "Z"));
        code.add(call(PLATFORM, check, "(Z)Z"));
        code.add(new FieldInsnNode(PUTSTATIC, ROOT + "IlegalStack", field, "Z"));
        method.instructions.insertBefore(end, code);
        count("platform checks extended");
    }

    /** The whole handler needs an API that old servers lack, so it becomes a no-op there. */
    static void ignoreMissingApi(ClassNode node, MethodNode method) {
        LabelNode start = new LabelNode(), end = new LabelNode();
        method.instructions.insert(start);
        method.instructions.add(end);
        Object[] locals = {node.name, Type.getArgumentTypes(method.desc)[0].getInternalName()};
        method.instructions.add(new FrameNode(F_NEW, 2, locals, 1, new Object[] {"java/lang/LinkageError"}));
        method.instructions.add(new InsnNode(POP));
        method.instructions.add(new InsnNode(RETURN));
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, end, "java/lang/LinkageError"));
        count("handler guarded");
    }

    /** 1.8 to 1.15 have no hover "Text" content, so the component array form is used. */
    static void hoverText(MethodNode method) {
        String content = "net/md_5/bungee/api/chat/hover/content/";
        String event = "net/md_5/bungee/api/chat/HoverEvent";
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode m && m.owner.equals(content + "Text"))) continue;
            AbstractInsnNode start = m;
            while (!(start instanceof TypeInsnNode t && t.getOpcode() == NEW && t.desc.equals(event))) start = start.getPrevious();
            AbstractInsnNode cursor = start;
            boolean textCreated = false;
            while (!textCreated) {
                AbstractInsnNode next = cursor.getNext();
                textCreated = cursor instanceof TypeInsnNode made && made.desc.equals(content + "Text");
                method.instructions.remove(cursor);
                cursor = next;
            }
            method.instructions.remove(cursor); // DUP of the Text instance
            AbstractInsnNode store = m.getNext();
            method.instructions.remove(store.getNext());
            method.instructions.remove(store);
            method.instructions.set(m, call(LEGACY, "hover", "(Ljava/lang/String;)L" + event + ";"));
            count("hover text made compatible");
        }
    }

    static MethodInsnNode instanceOfGuard(String type) {
        String name = guards.computeIfAbsent("is " + type, key -> {
            String id = "is" + guards.size();
            MethodNode m = new MethodNode(ACC_PUBLIC | ACC_STATIC, id, "(Ljava/lang/Object;)Z", null, null);
            LabelNode start = new LabelNode(), end = new LabelNode();
            m.instructions.add(start);
            m.instructions.add(new VarInsnNode(ALOAD, 0));
            m.instructions.add(new TypeInsnNode(INSTANCEOF, type));
            m.instructions.add(new InsnNode(IRETURN));
            m.instructions.add(end);
            m.instructions.add(new InsnNode(POP));
            m.instructions.add(new InsnNode(ICONST_0));
            m.instructions.add(new InsnNode(IRETURN));
            m.tryCatchBlocks.add(new TryCatchBlockNode(start, end, end, "java/lang/LinkageError"));
            guard.methods.add(m);
            return id;
        });
        count("type checks guarded");
        return call(GUARD, name, "(Ljava/lang/Object;)Z");
    }

    static void newerApi(MethodNode method, MethodInsnNode m) {
        if (m.owner.equals("org/apache/logging/log4j/Logger")) {
            Type[] args = Type.getArgumentTypes(m.desc);
            if (args.length > 1 && args[1].getInternalName().equals("java/lang/Object")) {
                method.instructions.set(m, call(LEGACY, m.name, "(L" + m.owner + ";" + m.desc.substring(1)));
                count("log calls made compatible");
            }
            return;
        }
        String fallback = NEWER.get(m.owner + "#" + m.name);
        if (fallback == null) return;
        String desc = "(L" + m.owner + ";" + m.desc.substring(1);
        String name = guards.computeIfAbsent(m.owner + "#" + m.name + m.desc, key -> {
            String id = m.name + guards.size();
            guard.methods.add(wrapper(id, desc, m, fallback));
            return id;
        });
        method.instructions.set(m, call(GUARD, name, desc));
        count("newer API calls guarded");
    }

    static MethodNode wrapper(String id, String desc, MethodInsnNode target, String fallback) {
        MethodNode w = new MethodNode(ACC_PUBLIC | ACC_STATIC, id, desc, null, null);
        Type result = Type.getReturnType(desc);
        LabelNode start = new LabelNode(), end = new LabelNode();
        w.instructions.add(start);
        load(w, desc);
        w.instructions.add(new MethodInsnNode(target.getOpcode(), target.owner, target.name, target.desc, target.itf));
        w.instructions.add(new InsnNode(result.getOpcode(IRETURN)));
        w.instructions.add(end);
        w.instructions.add(new InsnNode(POP));
        if (!fallback.isEmpty()) {
            load(w, desc);
            String fallbackDesc = desc;
            if (fallback.equals("removePassenger")) fallbackDesc = "(Lorg/bukkit/entity/Entity;Lorg/bukkit/entity/Entity;)Z";
            w.instructions.add(call(LEGACY, fallback, fallbackDesc));
        } else {
            neutralValue(w, result);
        }
        w.instructions.add(new InsnNode(result.getOpcode(IRETURN)));
        w.tryCatchBlocks.add(new TryCatchBlockNode(start, end, end, "java/lang/LinkageError"));
        return w;
    }

    static void load(MethodNode w, String desc) {
        int slot = 0;
        for (Type arg : Type.getArgumentTypes(desc)) {
            w.instructions.add(new VarInsnNode(arg.getOpcode(ILOAD), slot));
            slot += arg.getSize();
        }
    }

    static void neutralValue(MethodNode w, Type type) {
        String empty = switch (type.getDescriptor()) {
            case "Ljava/util/List;", "Ljava/util/Collection;" -> "java/util/ArrayList";
            case "Ljava/util/Set;" -> "java/util/HashSet";
            default -> null;
        };
        if (empty != null) {
            w.instructions.add(new TypeInsnNode(NEW, empty));
            w.instructions.add(new InsnNode(DUP));
            w.instructions.add(new MethodInsnNode(INVOKESPECIAL, empty, "<init>", "()V", false));
            return;
        }
        switch (type.getSort()) {
            case Type.VOID -> { }
            case Type.OBJECT, Type.ARRAY -> w.instructions.add(new InsnNode(ACONST_NULL));
            case Type.LONG -> w.instructions.add(new InsnNode(LCONST_0));
            case Type.DOUBLE -> w.instructions.add(new InsnNode(DCONST_0));
            case Type.FLOAT -> w.instructions.add(new InsnNode(FCONST_0));
            default -> w.instructions.add(new InsnNode(ICONST_0));
        }
    }

    /**
     * registerEvents reflects over every method of a listener, including lambdas, so a parameter of a type the
     * server lacks would drop the whole listener. Such parameters are declared with a type that always exists.
     */
    static void widenLambdaParameters(ClassNode node, String missing, String wider) {
        String from = "L" + missing + ";", to = "L" + wider + ";";
        for (MethodNode method : node.methods) {
            if (!method.name.startsWith("lambda$") || !method.desc.contains(from)) continue;
            if ((method.access & ACC_STATIC) == 0) throw new IllegalStateException("instance lambda " + method.name);
            Set<Integer> slots = new HashSet<>();
            int slot = 0;
            for (Type arg : Type.getArgumentTypes(method.desc)) {
                if (arg.getDescriptor().equals(from)) slots.add(slot);
                slot += arg.getSize();
            }
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof VarInsnNode v && v.getOpcode() == ALOAD && slots.contains(v.var))
                    method.instructions.insert(v, new TypeInsnNode(CHECKCAST, missing));
                if (insn instanceof FrameNode f && f.local != null)
                    f.local.replaceAll(t -> missing.equals(t) ? wider : t);
            }
            method.desc = method.desc.replace(from, to);
            method.signature = null;
            method.localVariables = null;
            relink(node, method.name, from, to);
            count("lambda parameters widened");
        }
    }

    static void relink(ClassNode node, String lambda, String from, String to) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof InvokeDynamicInsnNode d && d.bsmArgs.length > 1
                        && d.bsmArgs[1] instanceof Handle h && h.getName().equals(lambda)) {
                    d.desc = d.desc.replace(from, to);
                    d.bsmArgs[1] = new Handle(h.getTag(), h.getOwner(), h.getName(),
                        h.getDesc().replace(from, to), h.isInterface());
                }
            }
        }
    }
}
