#!/usr/bin/env bash
# Bytecode verification, per-version class loading simulation, behaviour tests. Run build.sh first.
set -euo pipefail
cd "$(dirname "$0")"
javac() { java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }
jar() { java -m jdk.jartool/sun.tools.jar.Main "$@"; }
X=""; for p in asm asm.tree; do X="$X --add-exports java.base/jdk.internal.org.objectweb.$p=ALL-UNNAMED"; done
javac $X -d work/tools common/tools/Verify.java
p(){ for n in "$@"; do printf 'org.bukkit.%s,' $n; done; }
since19=$(p event.player.PlayerSwapHandItemsEvent event.entity.EntityToggleGlideEvent event.inventory.PrepareAnvilEvent attribute.)
since111=$(p block.ShulkerBox entity.ChestedHorse entity.Donkey entity.Llama entity.Mule entity.ZombieVillager entity.Vex enchantments.EnchantmentOffer inventory.Merchant)
since112=$(p block.Container event.entity.EntityPickupItemEvent NamespacedKey)
since113=$(p block.data. Tag inventory.meta.Damageable event.block.BlockDispenseArmorEvent)
since114=$(p persistence. entity.TraderLlama entity.WanderingTrader entity.AbstractVillager event.entity.EntityTransformEvent event.entity.VillagerReplenishTradeEvent)
since116=$(p entity.Piglin entity.ThrowableProjectile)
never="io.papermc.,net.md_5.bungee.api.chat.hover.,org.bukkit.event.entity.EntityMountEvent,"
base='CoreProtectionListener|GuiObject'; r9="$base|.ProtectionListener"
run(){ echo -n "$1: "; out=$(java $X -cp work/tools Verify work/classes "$2" "$3"); echo "$out" | tail -n 3; grep -q "failed=0" <<<"$out"; }
run 1.8    "$never$since19$since111$since112$since113$since114$since116" "$base"
run 1.9    "$never$since111$since112$since113$since114$since116" "$r9"
run 1.12   "$never$since113$since114$since116" "$r9"
run 1.13   "$never$since114$since116" "$r9|Listener113"
run 1.15   "$since116" "$r9|Listener113|Listener114"
run 1.19   "org.bukkit.event.entity.EntityMountEvent" "$r9|Listener11[0-9]"
run 26.x   "org.spigotmc.event.entity.EntityMountEvent,org.bukkit.potion.PotionData,io.netty.util.internal.ThreadLocalRandom" "$r9|Listener11[0-9]"
cp -r common/stubs work/old-src; cp -r common/tests/old-api/. work/old-src/
mkdir -p work/old work/test
javac -Xlint:-options -nowarn -d work/old $(find work/old-src -name '*.java')
javac $X -nowarn -d work/test -cp work/classes:work/old common/tests/*.java
java $X -cp work/test:work/classes:work/old LegacyTest | tee work/legacy.txt
java -cp work/test:work/classes:work/old me.kingbrezz.ilegalstack.compat.VersionsTest | tee work/versions.txt
! grep -q FAIL work/legacy.txt work/versions.txt
