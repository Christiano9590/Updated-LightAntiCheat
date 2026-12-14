package me.vekster.lightanticheat.check.checks.movement.step;

import me.vekster.lightanticheat.check.CheckName;
import me.vekster.lightanticheat.check.buffer.Buffer;
import me.vekster.lightanticheat.check.checks.movement.MovementCheck;
import me.vekster.lightanticheat.event.playermove.LACAsyncPlayerMoveEvent;
import me.vekster.lightanticheat.player.LACPlayer;
import me.vekster.lightanticheat.player.cache.PlayerCache;
import me.vekster.lightanticheat.util.detection.LeanTowards;
import me.vekster.lightanticheat.util.hook.plugin.FloodgateHook;
import me.vekster.lightanticheat.util.scheduler.Scheduler;
import me.vekster.lightanticheat.version.VerUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.Set;

/**
 * Ascend check. In vanilla a player may only gain height while remaining supported on both
 * ends of a move up to their step height (0.6 by default, or the entity step-height attribute).
 * Rising further without becoming airborne (which a jump requires) is a Step hack, which raises
 * the client step height to climb full blocks instantly.
 */
public class StepB extends MovementCheck implements Listener {
    private static final double VANILLA_STEP_HEIGHT = 0.6D;
    private static final double STEP_TOLERANCE = 0.03D;
    private static final double HARD_STEP = 1.5D;
    private static final double BUFFER_THRESHOLD = 2.0D;
    private static final long MAX_PACKET_GAP_MS = 200L;

    public StepB() {
        super(CheckName.STEP_B);
    }

    @Override
    public boolean isConditionAllowed(Player player, LACPlayer lacPlayer, PlayerCache cache, boolean isClimbing, boolean isInWater,
                                      boolean isFlying, boolean isInsideVehicle, boolean isGliding, boolean isRiptiding) {
        if (isFlying || isInsideVehicle || isClimbing || isGliding || isRiptiding || isInWater)
            return false;
        if (cache.flyingTicks >= -4 || cache.climbingTicks >= -2 ||
                cache.glidingTicks >= -3 || cache.riptidingTicks >= -3)
            return false;
        long time = System.currentTimeMillis();
        return time - cache.lastInsideVehicle > 2000 && time - cache.lastInWater > 1500 &&
                time - cache.lastKnockback > 900 && time - cache.lastKnockbackNotVanilla > 3000 &&
                time - cache.lastWasFished > 2000 && time - cache.lastTeleport > 2000 &&
                time - cache.lastWorldChange > 2000 && time - cache.lastRespawn > 1500 &&
                time - cache.lastEntityVeryNearby > 200 &&
                time - cache.lastBlockExplosion > 5000 && time - cache.lastEntityExplosion > 3000 &&
                time - cache.lastSlimeBlockVertical > 3000 && time - cache.lastSlimeBlockHorizontal > 2500 &&
                time - cache.lastHoneyBlockVertical > 2500 && time - cache.lastHoneyBlockHorizontal > 2500 &&
                time - cache.lastWindCharge > 2500 && time - cache.lastWindBurst > 2500 &&
                time - cache.lastPowderSnowWalk > 1500 &&
                time - cache.lastWasHit > 350 && time - cache.lastWasDamaged > 500 &&
                time - cache.lastKbVelocity > 900 && time - cache.lastAirKbVelocity > 1500 &&
                time - cache.lastStrongKbVelocity > 2500 && time - cache.lastStrongAirKbVelocity > 5000 &&
                time - cache.lastGliding > 2500 && time - cache.lastRiptiding > 3000 &&
                time - cache.lastFlight > 750;
    }

    @EventHandler
    public void onAsyncMovement(LACAsyncPlayerMoveEvent event) {
        LACPlayer lacPlayer = event.getLacPlayer();
        PlayerCache cache = lacPlayer.cache;
        Player player = event.getPlayer();
        Buffer buffer = getBuffer(player, true);

        if (!isCheckAllowed(player, lacPlayer, true) || !isConditionAllowed(player, lacPlayer, event)) {
            buffer.put("vl", 0.0D);
            return;
        }

        if (!event.isFromWithinBlocksPassable() || !event.isToWithinBlocksPassable()) {
            decay(buffer);
            return;
        }

        if (getEffectAmplifier(cache, VerUtil.potions.get("LEVITATION")) > 0 ||
                getEffectAmplifier(cache, PotionEffectType.JUMP) > 0 ||
                isScaffolding(event)) {
            buffer.put("vl", 0.0D);
            return;
        }

        long now = System.currentTimeMillis();
        long lastMove = buffer.getLong("lastMove");
        long elapsed = lastMove == 0L ? 50L : Math.max(0L, now - lastMove);
        buffer.put("lastMove", now);
        if (elapsed > MAX_PACKET_GAP_MS) {
            decay(buffer);
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        double deltaY = to.getY() - from.getY();
        if (deltaY <= VANILLA_STEP_HEIGHT) {
            decay(buffer);
            return;
        }

        // A step keeps the player supported on both ends of the move. A jump leaves the ground,
        // so requiring support at both "from" and "to" cleanly separates stepping from jumping.
        boolean fromSupport = isOnGroundAt(from.getY(), event.getFromDownBlocks(), cache, LeanTowards.TRUE);
        boolean toSupport = isOnGroundAt(to.getY(), event.getToDownBlocks(), cache, LeanTowards.TRUE);
        if (!fromSupport || !toSupport) {
            decay(buffer);
            return;
        }

        Map<String, Double> attributes = getPlayerAttributes(player);
        double stepHeight = Math.max(VANILLA_STEP_HEIGHT, getAttributeValue(attributes, VANILLA_STEP_HEIGHT, "GENERIC_STEP_HEIGHT"));
        stepHeight = Math.max(stepHeight, getItemStackAttributes(player, "GENERIC_STEP_HEIGHT"));
        double allowed = stepHeight + STEP_TOLERANCE;

        if (deltaY <= allowed) {
            decay(buffer);
            return;
        }

        double excess = deltaY - allowed;
        double vl = buffer.getDouble("vl") + 1.0D + Math.min(1.0D, excess * 4.0D);
        buffer.put("vl", vl);
        if (vl <= BUFFER_THRESHOLD && deltaY <= HARD_STEP)
            return;

        buffer.put("vl", 0.0D);
        if (!FloodgateHook.isCancelledMovement(getCheckSetting().name, player, true))
            Scheduler.runTask(true, () -> callViolationEvent(player, lacPlayer, event));
    }

    private boolean isScaffolding(LACAsyncPlayerMoveEvent event) {
        Material scaffolding = VerUtil.material.get("SCAFFOLDING");
        if (scaffolding == null)
            return false;
        return event.getFromWithinMaterials().contains(scaffolding) || event.getToWithinMaterials().contains(scaffolding) ||
                hasClimbable(event.getFromWithinMaterials()) || hasClimbable(event.getToWithinMaterials());
    }

    private boolean hasClimbable(Set<Material> materials) {
        for (Material material : materials) {
            if (material == null)
                continue;
            String name = material.name();
            if (name.equals("LADDER") || name.equals("VINE") || name.contains("_VINES") ||
                    name.equals("WEEPING_VINES") || name.equals("TWISTING_VINES"))
                return true;
        }
        return false;
    }

    private void decay(Buffer buffer) {
        buffer.put("vl", Math.max(buffer.getDouble("vl") - 0.25D, 0.0D));
    }
}
