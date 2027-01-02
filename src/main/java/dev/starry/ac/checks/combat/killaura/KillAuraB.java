package dev.starry.ac.checks.combat.killaura;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.compat.Compatibility;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.world.Terrain;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
 @CheckInfo(name = "KillAura (B)", desc = "隔墙穿透攻击检测", category = Category.COMBAT, subCategory = SubCategory.KILLAURA)
public final class KillAuraB {
    public static boolean check(PlayerData playerData, LivingEntity victim) {
        Player attacker = playerData.player;
        Compatibility api = playerData.plugin.api;
        Point attackerEye = Terrain.point(attacker.getEyeLocation());
        Box victimBox = Terrain.body(victim, api);
        Point victimCenter = victimBox.center();
        if (playerData.ping >= 175 || victimBox.distance(attackerEye) >= api.attribute(attacker, "ENTITY_INTERACTION_RANGE", 3.0) + 0.5) {
            return false;
        }
        int minHeight = api.minHeight(attacker.getWorld());
        double bodyHeight = victimBox.y1 - victimBox.y0;
        Point lowerBody = victimCenter.add(0.0, -Math.min(0.55, bodyHeight * 0.35), 0.0);
        boolean blockedByWall = Terrain.wall(attacker.getWorld(), attackerEye, victimCenter, minHeight) && Terrain.wall(attacker.getWorld(), attackerEye, Terrain.point(victim.getEyeLocation()), minHeight) && Terrain.wall(attacker.getWorld(), attackerEye, lowerBody, minHeight);
        return playerData.report(Check.KillAuraB, blockedByWall, blockedByWall ? 3.0 : 0.0, 2.0);
    }
}
