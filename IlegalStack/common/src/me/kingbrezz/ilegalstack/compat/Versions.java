package me.kingbrezz.ilegalstack.compat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;

/** Maps the running server to the version profile the plugin understands. */
public final class Versions {

    /** Profile used by every server newer than 1.21, including 26.x. */
    private static final String LATEST = "v1_21_R1";

    private static final Pattern NUMBERS = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    private Versions() {
    }

    public static String detect() {
        String serverPackage = Bukkit.getServer().getClass().getPackage().getName();
        return resolve(serverPackage, Bukkit.getBukkitVersion());
    }

    static String resolve(String serverPackage, String bukkitVersion) {
        Matcher m = NUMBERS.matcher(bukkitVersion);
        if (!m.find()) {
            return LATEST;
        }
        int major = Integer.parseInt(m.group(1));
        int minor = Integer.parseInt(m.group(2));
        int patch = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
        if (major > 1 || minor >= 21) {
            return LATEST;
        }
        String relocated = serverPackage.substring(serverPackage.lastIndexOf('.') + 1);
        if (relocated.matches("v1_\\d+_R\\d+") && !relocated.startsWith("v1_20_R4")) {
            return relocated;
        }
        return "v1_" + minor + "_R" + revision(minor, patch);
    }

    private static int revision(int minor, int patch) {
        switch (minor) {
            case 20: return patch >= 5 ? 5 : patch >= 3 ? 3 : patch == 2 ? 2 : 1;
            case 19: return patch >= 4 ? 3 : patch == 3 ? 2 : 1;
            case 18: return patch >= 2 ? 2 : 1;
            case 16: return patch >= 4 ? 3 : patch >= 2 ? 2 : 1;
            case 13: return patch >= 1 ? 2 : 1;
            case 9: return patch >= 4 ? 2 : 1;
            case 8: return patch >= 4 ? 3 : patch >= 3 ? 2 : 1;
            default: return 1;
        }
    }

    public static int minor() {
        return Integer.parseInt(detect().split("_")[1]);
    }
}
