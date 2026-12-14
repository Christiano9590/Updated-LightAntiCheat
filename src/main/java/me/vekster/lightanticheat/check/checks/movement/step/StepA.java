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
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Map;

/**
 * Descend check. Detects players dropping faster than gravity or an allowed step-down permits,
 * comparing the observed drop against a per-tick vanilla fall prediction.
 */
public class StepA extends MovementCheck implements Listener {
    private static final double VANILLA_STEP_HEIGHT = 0.6D;
    private static final double VANILLA_GRAVITY = 0.08D;
    private static final double SLOW_FALLING_GRAVITY = 0.01D;
    private static final double VERTICAL_DRAG = 0.98D;
    private static final double STEP_DOWN_TOLERANCE = 0.1D;
    private static final double FALL_TOLERANCE = 0.25D;
    private static final double GROUNDED_BASE_WEIGHT = 1.0D;
    private static final double AIR_BASE_WEIGHT = 1.0D;
    private static final double GRAVITY_BASE_WEIGHT = 1.0D;
    private static final double EXCESS_SCALE = 4.0D;
    private static final double MAX_EXCESS_WEIGHT = 1.5D;
    private static final double BUFFER_DECAY = 0.3D;
    private static final double BUFFER_THRESHOLD = 3.0D;
    private static final long MAX_PACKET_GAP_MS = 200L;
    private static final long SAMPLE_WINDOW_MS = 45L;
    private static final int MAX_GAP_TICKS = 3;

    public StepA() {
        super(CheckName.STEP_A);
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
                time - cache.lastWasFished > 2000 && time - cache.lastTeleport > 3000 &&
                time - cache.lastWorldChange > 3000 && time - cache.lastRespawn > 1500 &&
                time - cache.lastEntityVeryNearby > 200 &&
                time - cache.lastBlockExplosion > 5000 && time - cache.lastEntityExplosion > 3000 &&
                time - cache.lastSlimeBlockVertical > 2500 && time - cache.lastSlimeBlockHorizontal > 2500 &&
                time - cache.lastHoneyBlockVertical > 2500 && time - cache.lastHoneyBlockHorizontal > 2500 &&
                time - cache.lastWindCharge > 2000 && time - cache.lastWindBurst > 2000 &&
                time - cache.lastPowderSnowWalk > 1500 &&
                time - cache.lastWasHit > 350 && time - cache.lastWasDamaged > 1200 &&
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
            buffer.put("prevDrop", 0.0D);
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ())
            return;

        if (!event.isFromWithinBlocksPassable() || !event.isToWithinBlocksPassable()) {
            buffer.put("prevDrop", 0.0D);
            decay(buffer, 0.15D);
            return;
        }

        if (getEffectAmplifier(cache, VerUtil.potions.get("LEVITATION")) > 0) {
            buffer.put("prevDrop", 0.0D);
            decay(buffer, 0.15D);
            return;
        }

        long now = System.currentTimeMillis();
        long lastMove = buffer.getLong("lastMove");
        long elapsed = lastMove == 0L ? 50L : Math.max(0L, now - lastMove);
        buffer.put("lastMove", now);

        // Group movement packets that land in the same ~50ms sample window, keeping only the
        // highest weight per window, and decaying when a window passes with nothing suspicious.
        if (now - buffer.getLong("lastSample") >= SAMPLE_WINDOW_MS) {
            if (buffer.getLong("lastSample") != 0L && buffer.getDouble("pktWeight") <= 0.0D)
                decay(buffer, BUFFER_DECAY);
            buffer.put("lastSample", now);
            buffer.put("pktWeight", 0.0D);
        }

        int gap = (int) Math.max(1L, Math.min(MAX_GAP_TICKS, Math.round(elapsed / 50.0D)));

        double drop = from.getY() - to.getY();
        double prevDrop = buffer.getDouble("prevDrop");
        if (drop <= 0.001D) {
            buffer.put("prevDrop", 0.0D);
            return;
        }
        if (elapsed > MAX_PACKET_GAP_MS) {
            buffer.put("prevDrop", drop);
            return;
        }

        Map<String, Double> attributes = getPlayerAttributes(player);
        double gravity = getAttributeValue(attributes, VANILLA_GRAVITY, "GENERIC_GRAVITY");
        if (!Double.isFinite(gravity) || gravity < 0.0D)
            gravity = VANILLA_GRAVITY;
        if (getEffectAmplifier(cache, VerUtil.potions.get("SLOW_FALLING")) > 0)
            gravity = Math.min(gravity, SLOW_FALLING_GRAVITY);

        boolean fromSupport = isOnGroundAt(from.getY(), event.getFromDownBlocks(), cache, LeanTowards.TRUE);
        boolean toSupport = isOnGroundAt(to.getY(), event.getToDownBlocks(), cache, LeanTowards.TRUE);

        // The maximum legal drop is the greater of the vanilla free-fall prediction (carried from the
        // previous drop) and, when the player stood on support, a step-down. Taking the max of both
        // keeps walking/stepping off ledges and fast falls from flagging while still catching a drop
        // that no gravity could produce.
        double predictedFall = -predictDrop(-prevDrop, gravity, gap);
        double allowedDrop = predictedFall + FALL_TOLERANCE;
        double baseWeight;
        double stepHeight = 0.0D;
        if (fromSupport) {
            stepHeight = Math.max(VANILLA_STEP_HEIGHT, getAttributeValue(attributes, VANILLA_STEP_HEIGHT, "GENERIC_STEP_HEIGHT"));
            stepHeight = Math.max(stepHeight, getItemStackAttributes(player, "GENERIC_STEP_HEIGHT"));
            allowedDrop = Math.max(allowedDrop, stepHeight + STEP_DOWN_TOLERANCE);
            baseWeight = GROUNDED_BASE_WEIGHT;
        } else {
            baseWeight = prevDrop > 0.0D ? GRAVITY_BASE_WEIGHT : AIR_BASE_WEIGHT;
        }

        double excess = Math.max(0.0D, drop - allowedDrop);
        if (excess > 0.0D) {
            double weight = baseWeight + Math.min(MAX_EXCESS_WEIGHT, excess * EXCESS_SCALE);
            if (weight > buffer.getDouble("pktWeight")) {
                double amount = weight - buffer.getDouble("pktWeight");
                buffer.put("pktWeight", weight);
                double vl = buffer.getDouble("vl") + amount;
                buffer.put("vl", vl);
                if (vl > BUFFER_THRESHOLD) {
                    buffer.put("vl", 0.0D);
                    if (!FloodgateHook.isCancelledMovement(getCheckSetting().name, player, true))
                        Scheduler.runTask(true, () -> callViolationEvent(player, lacPlayer, event));
                }
            }
        }

        buffer.put("prevDrop", toSupport ? 0.0D : drop);
    }

    private double predictDrop(double lastDrop, double gravity, int ticks) {
        if (ticks <= 0)
            return 0.0D;
        double velocity = Math.min(0.0D, lastDrop);
        double displacement = 0.0D;
        for (int i = 0; i < ticks; i++) {
            velocity = (velocity - gravity) * VERTICAL_DRAG;
            displacement += velocity;
        }
        return displacement;
    }

    private void decay(Buffer buffer, double amount) {
        buffer.put("vl", Math.max(buffer.getDouble("vl") - amount, 0.0D));
    }
}
