import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*; import java.util.*;

/** Verifies every class of the plugin, with empty stand-ins for server classes. */
public class Verify extends ClassLoader implements Opcodes {
    String[] absent = new String[0];
    final Map<String, byte[]> own = new HashMap<>(); final Set<String> itf = new HashSet<>();
    public static void main(String[] a) throws Exception {
        Verify v = new Verify();
        if (a.length > 1) v.absent = a[1].split(",");
        String reflect = a.length > 2 ? a[2] : "Listener|GuiObject|Listener11[0-9]";
        for (Path p : Files.walk(Path.of(a[0])).filter(x -> x.toString().endsWith(".class")).toList()) {
            byte[] b = Files.readAllBytes(p); ClassNode c = new ClassNode(); new ClassReader(b).accept(c, 0);
            v.own.put(c.name.replace('/', '.'), b); v.itf.addAll(c.interfaces);
            for (MethodNode m : c.methods) for (AbstractInsnNode i : m.instructions)
                if (i instanceof MethodInsnNode n && n.itf) v.itf.add(n.owner);
        }
        int ok = 0, bad = 0;
        for (String n : new TreeSet<>(v.own.keySet())) {
            try {
                Class<?> type = v.loadClass(n);
                type.getDeclaredFields(); // links the class, which runs the bytecode verifier
                if (n.matches(".*(" + reflect + ")$")) type.getDeclaredMethods(); // what registerEvents does
                ok++;
            }
            catch (Throwable t) { bad++; System.out.println("FAIL " + n + " " + t.getMessage().replaceAll("(?s).*Reason:(.*?)Current Frame.*","$1").replaceAll("\\s+"," ")); }
        }
        System.out.println(a[0] + ": verified=" + ok + " failed=" + bad);
    }
    @Override protected Class<?> findClass(String n) throws ClassNotFoundException {
        for (String gone : absent) if (n.startsWith(gone)) throw new ClassNotFoundException(n);
        byte[] b = own.get(n);
        if (b == null) {
            String in = n.replace('.', '/'); ClassWriter w = new ClassWriter(0);
            boolean i = itf.contains(in) || in.endsWith("Listener");
            w.visit(V1_8, ACC_PUBLIC | (i ? ACC_INTERFACE | ACC_ABSTRACT : 0), in, null,
                in.endsWith("Exception") ? "java/lang/Exception" : in.endsWith("/YamlConfiguration") ? "org/bukkit/configuration/file/FileConfiguration" : in.endsWith("/TextComponent") ? "net/md_5/bungee/api/chat/BaseComponent" : "java/lang/Object", null);
            b = w.toByteArray();
        }
        return defineClass(n, b, 0, b.length);
    }
}
