package me.kingbrezz.ilegalstack.compat;

/** Extra server detection on top of the plugin's own checks. */
public final class Platform {

    private Platform() {
    }

    public static boolean hybrid(boolean alreadyDetected) {
        return alreadyDetected || present("net.neoforged.fml.ModList");
    }

    public static boolean paper(boolean alreadyDetected) {
        return alreadyDetected
                || present("com.destroystokyo.paper.PaperConfig")
                || present("io.papermc.paper.configuration.Configuration");
    }

    private static boolean present(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException notThisPlatform) {
            return false;
        }
    }
}
