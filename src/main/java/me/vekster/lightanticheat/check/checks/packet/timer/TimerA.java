package me.vekster.lightanticheat.check.checks.packet.timer;

import me.vekster.lightanticheat.Main;
import me.vekster.lightanticheat.check.CheckName;
import me.vekster.lightanticheat.check.buffer.Buffer;
import me.vekster.lightanticheat.check.checks.packet.PacketCheck;
import me.vekster.lightanticheat.event.packetrecive.LACAsyncPacketReceiveEvent;
import me.vekster.lightanticheat.event.packetrecive.packettype.PacketType;
import me.vekster.lightanticheat.event.playermove.LACAsyncPlayerMoveEvent;
import me.vekster.lightanticheat.player.LACPlayer;
import me.vekster.lightanticheat.util.hook.plugin.FloodgateHook;
import me.vekster.lightanticheat.util.tps.TPSCalculator;
import me.vekster.lightanticheat.version.VerPlayer;
import me.vekster.lightanticheat.version.identifier.LACVersion;
import me.vekster.lightanticheat.version.identifier.VerIdentifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class TimerA extends PacketCheck implements Listener {
    private static final double TICK_MILLIS = 50.0D;
    private static final double DEFAULT_MAX_SPEED = 1.0D;
    private static final double BALANCE_FLOOR = -250.0D;
    private static final double BALANCE_CEILING = 500.0D;
    private static final double BASE_THRESHOLD = 180.0D;
    private static final double BEDROCK_EXTRA_SPEED = 0.35D;
    private static final double BEDROCK_EXTRA_THRESHOLD = 120.0D;
    private static final long MAX_ELAPSED_MS = 1000L;
    private static final double POST_FLAG_CUT = 0.75D;
    private static final long MIN_WINDOW_MS = 2000L;
    private static final long FLAG_COOLDOWN_MS = 5000L;

    public TimerA() {
        super(CheckName.TIMER_A);
    }

    @EventHandler
    public void onAsyncPacketReceive(LACAsyncPacketReceiveEvent event) {
        Player player = event.getPlayer();
        LACPlayer lacPlayer = event.getLacPlayer();

        if (event.getPacketType() != PacketType.FLYING)
            return;
        if (!isCheckAllowed(player, lacPlayer, true))
            return;
        if (FloodgateHook.isProbablyPocketEditionPlayer(player, true))
            return;

        Buffer buffer = getBuffer(player, true);
        long currentTime = System.currentTimeMillis();

        if (!buffer.getBoolean("moved") || currentTime - lacPlayer.joinTime < 5000L)
            return;
        if (VerIdentifier.getVersion().isOlderOrEqualsTo(LACVersion.V1_8) &&
                currentTime - lacPlayer.joinTime < 12000L)
            return;

        if (currentTime - lacPlayer.cache.lastTeleport < 1000L ||
                currentTime - lacPlayer.cache.lastWorldChange < 1000L ||
                currentTime - lacPlayer.cache.lastGamemodeChange < 2500L ||
                currentTime - lacPlayer.cache.lastRespawn < 1500L ||
                currentTime - lacPlayer.cache.lastWindCharge < 3000L ||
                currentTime - lacPlayer.cache.lastWindChargeReceive < 1000L) {
            reset(buffer, currentTime);
            return;
        }

        if (player.isInsideVehicle()) {
            buffer.put("skipVehiclePacket", !buffer.getBoolean("skipVehiclePacket"));
            if (!buffer.getBoolean("skipVehiclePacket")) {
                buffer.put("lastTime", currentTime);
                return;
            }
        }

        long lastTime = buffer.getLong("lastTime");
        long elapsed = lastTime == 0L ? (long) TICK_MILLIS : currentTime - lastTime;

        if (elapsed < 0L) {
            return;
        }

        long windowStart = buffer.getLong("windowStart");
        if (windowStart == 0L) {
            buffer.put("lastTime", currentTime);
            buffer.put("windowStart", currentTime);
            buffer.put("windowPackets", 0);
            return;
        }

        buffer.put("lastTime", currentTime);

        if (elapsed > MAX_ELAPSED_MS) {
            buffer.put("balance", Math.max(BALANCE_FLOOR, buffer.getDouble("balance") - TICK_MILLIS));
            buffer.put("windowStart", currentTime);
            buffer.put("windowPackets", 0);
            return;
        }

        int windowPackets = buffer.getInt("windowPackets") + 1;
        buffer.put("windowPackets", windowPackets);

        long windowLength = currentTime - windowStart;
        if (windowLength < MIN_WINDOW_MS)
            return;

        boolean bedrock = FloodgateHook.isBedrockPlayer(player, true);
        int ping = VerPlayer.getPing(player, true);
        double tps = TPSCalculator.getTPS();

        double maxSpeed = Main.getInstance().getConfig()
                .getDouble("checks.packet.timer.timer_a.maximum-speed", DEFAULT_MAX_SPEED);
        if (maxSpeed <= 1.0D)
            maxSpeed = 1.0D;
        if (bedrock)
            maxSpeed += BEDROCK_EXTRA_SPEED;

        double observedInterval = (double) windowLength / (double) windowPackets;

        double excessRatio = (TICK_MILLIS / observedInterval) / maxSpeed - 1.0D;
        if (excessRatio < 0.0D)
            excessRatio = 0.0D;

        double surplusPackets = excessRatio * windowPackets;
        double gain = surplusPackets > 0.0D
                ? surplusPackets * TICK_MILLIS
                : -2.0D * TICK_MILLIS;
        double balance = Math.min(BALANCE_CEILING,
                Math.max(BALANCE_FLOOR, buffer.getDouble("balance") + gain));

        double threshold = BASE_THRESHOLD +
                Math.min(220.0D, Math.max(0, ping - 50) * 0.8D) +
                Math.max(0.0D, 20.0D - Math.min(20.0D, tps)) * 45.0D +
                (bedrock ? BEDROCK_EXTRA_THRESHOLD : 0.0D);

        if (balance > threshold) {
            if (currentTime - buffer.getLong("lastFlagTime") > FLAG_COOLDOWN_MS) {
                buffer.put("lastFlagTime", currentTime);
                flag(player, lacPlayer);
            }
            balance -= threshold * POST_FLAG_CUT;
        }

        buffer.put("balance", balance);
        buffer.put("windowStart", currentTime);
        buffer.put("windowPackets", 0);
    }

    @EventHandler
    public void onAsyncMovement(LACAsyncPlayerMoveEvent event) {
        if (distance(event.getFrom(), event.getTo()) == 0)
            return;
        Buffer buffer = getBuffer(event.getPlayer(), true);
        buffer.put("moved", true);
    }

    private void reset(Buffer buffer, long currentTime) {
        buffer.put("lastTime", currentTime);
        buffer.put("windowStart", currentTime);
        buffer.put("windowPackets", 0);
        buffer.put("balance", 0.0D);
    }
}