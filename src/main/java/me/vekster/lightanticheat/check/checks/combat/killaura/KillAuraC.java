package me.vekster.lightanticheat.check.checks.combat.killaura;

import me.vekster.lightanticheat.Main;
import me.vekster.lightanticheat.check.CheckName;
import me.vekster.lightanticheat.check.buffer.Buffer;
import me.vekster.lightanticheat.check.checks.combat.CombatCheck;
import me.vekster.lightanticheat.event.playerattack.LACAsyncPlayerAttackEvent;
import me.vekster.lightanticheat.player.LACPlayer;
import me.vekster.lightanticheat.player.cache.history.HistoryElement;
import me.vekster.lightanticheat.event.playerattack.LACPlayerAttackEvent;
import me.vekster.lightanticheat.util.async.AsyncUtil;
import me.vekster.lightanticheat.util.scheduler.Scheduler;
import me.vekster.lightanticheat.version.VerUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;

import java.util.Set;

/**
 * Attack through blocks
 */
public class KillAuraC extends CombatCheck implements Listener {
    public KillAuraC() {
        super(CheckName.KILLAURA_C);
    }

    @EventHandler
    public void onAsyncHit(LACAsyncPlayerAttackEvent event) {
        LACPlayer lacPlayer = event.getLacPlayer();
        Player player = event.getPlayer();

        if (!isCheckAllowed(player, lacPlayer, true))
            return;

        if (lacPlayer.isGliding() || lacPlayer.isRiptiding() || player.isInsideVehicle())
            return;

        boolean playerImmured = true;
        Set<Block> playerWithinBlocks = getWithinBlocks(player);
        for (Block block : playerWithinBlocks) {
            if (isNotHittableThrough(block))
                continue;
            playerImmured = false;
            break;
        }
        if (playerImmured && distance(lacPlayer.cache.history.onEvent.location.get(HistoryElement.FROM),
                lacPlayer.cache.history.onEvent.location.get(HistoryElement.FIRST)) >= 0.175)
            playerImmured = false;
        if (playerImmured && distance(lacPlayer.cache.history.onPacket.location.get(HistoryElement.FROM),
                lacPlayer.cache.history.onPacket.location.get(HistoryElement.FIRST)) >= 0.175)
            playerImmured = false;

        if (!playerImmured)
            return;

        Buffer buffer = getBuffer(player, true);
        Scheduler.runTask(true, () -> {
            callViolationEventIfRepeat(player, lacPlayer, null, buffer, 12 * 1000);
        });
    }

    @EventHandler
    public void onHit(LACPlayerAttackEvent event) {
        if (!event.isEntityAttackCause())
            return;
        LACPlayer lacPlayer = event.getLacPlayer();
        Player player = event.getPlayer();

        if (!isCheckAllowed(player, lacPlayer))
            return;

        if (lacPlayer.isGliding() || lacPlayer.isRiptiding() || player.isInsideVehicle())
            return;

        Entity entity = event.getEntity();
        if (!wallBetween(player, entity))
            return;

        Buffer buffer = getBuffer(player, true);
        callViolationEventIfRepeat(player, lacPlayer, event.getEvent(), buffer,
                Main.getBufferDurationMils() - 1000L);
    }

    /**
     * Walks a ray from the attacker's eyes to the upper body of the target and reports whether a run
     * of fully-solid (occluding) blocks lies between them. Only full opaque cubes count, so glass,
     * fences, slabs and foliage - which can legitimately be hit through or around - never flag.
     */
    private boolean wallBetween(Player attacker, Entity target) {
        Location eye = attacker.getEyeLocation();
        World world = AsyncUtil.getWorld(attacker);
        if (world == null)
            world = eye.getWorld();
        if (world == null || target.getWorld() == null || !world.equals(target.getWorld()))
            return false;

        Vector start = eye.toVector();
        Vector end = target.getLocation().toVector().add(new Vector(0.0D, VerUtil.getHeight(target) * 0.75D, 0.0D));
        Vector delta = end.clone().subtract(start);
        double dist = delta.length();
        if (dist < 1.2D || dist > 7.0D)
            return false;

        Vector dir = delta.multiply(1.0D / dist);
        int solid = 0;
        for (double d = 0.4D; d <= dist - 0.4D; d += 0.2D) {
            Vector point = start.clone().add(dir.clone().multiply(d));
            Block block = AsyncUtil.getBlockAt(world,
                    (int) Math.floor(point.getX()), (int) Math.floor(point.getY()), (int) Math.floor(point.getZ()));
            if (block != null && block.getType().isOccluding()) {
                if (++solid >= 2)
                    return true;
            } else {
                solid = 0;
            }
        }
        return false;
    }

    private static boolean isNotHittableThrough(Block block) {
        Material material = block.getType();
        String name = material.name().toLowerCase();
        return material.isOccluding() ||
                material == Material.GLASS || name.endsWith("_glass") ||
                material == VerUtil.material.get("TALL_GRASS") || material == VerUtil.material.get("LARGE_FERN") ||
                material == VerUtil.material.get("SUNFLOWER") || material == VerUtil.material.get("LILAC") ||
                material == VerUtil.material.get("ROSE_BUSH") || material == VerUtil.material.get("PEONY") ||
                material == Material.SUGAR_CANE || material == VerUtil.material.get("PITCHER_PLANT");
    }

}
