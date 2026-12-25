package me.kingbrezz.ilegalstack.compat;

public class VersionsTest {
    public static void main(String[] args) {
        String[][] cases = {
            {"org.bukkit.craftbukkit.v1_8_R3", "1.8.8-R0.1-SNAPSHOT", "v1_8_R3"},
            {"org.bukkit.craftbukkit.v1_12_R1", "1.12.2-R0.1-SNAPSHOT", "v1_12_R1"},
            {"org.bukkit.craftbukkit.v1_16_R3", "1.16.5-R0.1-SNAPSHOT", "v1_16_R3"},
            {"org.bukkit.craftbukkit.v1_19_R3", "1.19.4-R0.1-SNAPSHOT", "v1_19_R3"},
            {"org.bukkit.craftbukkit.v1_20_R4", "1.20.6-R0.1-SNAPSHOT", "v1_20_R5"},
            {"org.bukkit.craftbukkit", "1.20.6-R0.1-SNAPSHOT", "v1_20_R5"},
            {"org.bukkit.craftbukkit", "1.21.11-R0.1-SNAPSHOT", "v1_21_R1"},
            {"org.bukkit.craftbukkit.v1_21_R3", "1.21.4-R0.1-SNAPSHOT", "v1_21_R1"},
            {"org.bukkit.craftbukkit", "26.1.2-R0.1-SNAPSHOT", "v1_21_R1"},
            {"org.bukkit.craftbukkit", "26.4-R0.1-SNAPSHOT", "v1_21_R1"},
            {"org.bukkit.craftbukkit", "26.4.build.7-alpha", "v1_21_R1"},
        };
        int failed = 0;
        for (String[] c : cases) {
            String got = Versions.resolve(c[0], c[1]);
            if (!got.equals(c[2])) {
                failed++;
                System.out.println("FAIL " + c[1] + " -> " + got);
            }
        }
        System.out.println("version cases: " + (cases.length - failed) + "/" + cases.length);
    }
}
