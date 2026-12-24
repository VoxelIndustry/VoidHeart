package net.voxelindustry.voidheart.common.curse;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.glebe.BowerRests;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Decides when a corrupted player is struck, and keeps track of the curse running on each player.
 * Only one runs on a player at a time, since most of them take over the same sky.
 * Curses strike once corruption passes the strain the player bears, and which one is graded by {@link CurseGrades}.
 */
public final class Curses
{
    private static final int ROLL_INTERVAL_TICKS = CorruptionBalance.ROLL_INTERVAL_TICKS;
    private static final int COOLDOWN_TICKS      = CorruptionBalance.COOLDOWN_TICKS;

    private static final Map<UUID, Running> RUNNING        = new HashMap<>();
    private static final Map<UUID, Long>    NEXT_STRIKE_AT = new HashMap<>();

    private Curses()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        if (!server.tickRateManager().runsNormally())
            return;

        long now = server.overworld().getGameTime();
        for (var player : server.getPlayerList().getPlayers())
        {
            var running = RUNNING.get(player.getUUID());
            if (running != null)
                advance(player, running);
            else if (now % ROLL_INTERVAL_TICKS == Math.floorMod(player.getUUID().hashCode(), ROLL_INTERVAL_TICKS))
                roll(player, now);
        }
    }

    private static void advance(ServerPlayer player, Running running)
    {
        // The dream only lasts while its sleeper lies in bed
        if (!player.isAlive() || player.level() != running.level || running.kind == CurseKind.MATINS && !player.isSleeping())
        {
            end(player);
            return;
        }

        if (running.kind == CurseKind.RAPTURE)
            RaptureLift.tick(player, running.age, running.seed);
        if (++running.age >= CurseTimings.duration(running.kind, running.seed))
            finish(player);
    }

    private static void roll(ServerPlayer player, long now)
    {
        // A sleeper is only ever struck as they lie down, see onStartSleeping
        if (player.isSpectator() || player.isSleeping() || now < NEXT_STRIKE_AT.getOrDefault(player.getUUID(), 0L)
            || BowerRests.sheltered(player))
            return;
        float chance = strikeChance(player);
        if (chance <= 0 || player.getRandom().nextFloat() >= chance)
            return;

        var kind = graded(player);
        if (kind != null)
            begin(player, kind);
    }

    /**
     * Lying down in a bed is the one roll for the curse that waits for one, graded like any other but with nothing else to pick from.
     */
    public static void onStartSleeping(ServerPlayer player)
    {
        if (player.isSpectator() || RUNNING.containsKey(player.getUUID()) || BowerRests.sheltered(player))
            return;
        if (player.level().getServer().overworld().getGameTime() < NEXT_STRIKE_AT.getOrDefault(player.getUUID(), 0L))
            return;
        float chance = Math.min(CorruptionBalance.BED_CHANCE_CAP,
                strikeChance(player) * CurseGrades.weight(Corruption.get(player), CurseKind.MATINS.grade()) * CorruptionBalance.BED_ROLLS);
        if (chance > 0 && player.getRandom().nextFloat() < chance)
            begin(player, CurseKind.MATINS);
    }

    /**
     * Whether the night must wait for this sleeper, who is still dreaming.
     */
    public static boolean holdsSleep(Player player)
    {
        var running = RUNNING.get(player.getUUID());
        return running != null && running.kind == CurseKind.MATINS;
    }

    /**
     * The strain the player bears: the body rites' share and their Meat Proxies' while those last. Corruption up to it never strikes.
     */
    public static int tolerance(ServerPlayer player)
    {
        return KnowledgeState.get(player.level().getServer()).of(player.getUUID()).bearableStrain(Knowledge.rules());
    }

    /**
     * The chance the player is struck at the next roll, before any cooldown.
     */
    public static float strikeChance(ServerPlayer player)
    {
        return CurseGrades.strikeChance(Corruption.get(player), tolerance(player));
    }

    /**
     * The curse the player's corruption calls for among those that can strike where they stand, whether or not it is past what they bear.
     */
    public static @Nullable CurseKind graded(ServerPlayer player)
    {
        var strikable = Arrays.stream(CurseKind.values()).filter(kind -> kind.canStrike(player)).toList();
        return CurseGrades.pick(Corruption.get(player), strikable, CurseKind::grade, player.getRandom().nextFloat());
    }

    /**
     * Strikes the player right away, whatever their corruption and surroundings, replacing a curse already running.
     */
    public static void begin(ServerPlayer player, CurseKind kind)
    {
        finish(player);

        long seed = player.getRandom().nextLong();
        RUNNING.put(player.getUUID(), new Running(kind, seed, player.level()));
        NEXT_STRIKE_AT.put(player.getUUID(), player.level().getServer().overworld().getGameTime() + COOLDOWN_TICKS);
        ServerPlayNetworking.send(player, new CursePayloads.Begin(kind, seed));
        if (kind.seenByOthers())
            sendToWatchers(player, new CursePayloads.Bear(player.getId(), kind, seed, 0));
    }

    /**
     * Shows a player who starts seeing the afflicted one the curse they bear, if it is one others can see.
     */
    public static void onStartTracking(Entity tracked, ServerPlayer watcher)
    {
        if (!(tracked instanceof ServerPlayer bearer) || bearer == watcher)
            return;
        var running = RUNNING.get(bearer.getUUID());
        if (running != null && running.kind.seenByOthers())
            ServerPlayNetworking.send(watcher, new CursePayloads.Bear(bearer.getId(), running.kind, running.seed, running.age));
    }

    private static void sendToWatchers(ServerPlayer player, CustomPacketPayload payload)
    {
        for (var watcher : PlayerLookup.tracking(player))
        {
            if (watcher != player)
                ServerPlayNetworking.send(watcher, payload);
        }
    }

    /**
     * Cuts short the curse running on the player, for both sides.
     */
    public static boolean end(ServerPlayer player)
    {
        if (!finish(player))
            return false;
        ServerPlayNetworking.send(player, new CursePayloads.End());
        return true;
    }

    public static @Nullable CurseKind running(Player player)
    {
        var running = RUNNING.get(player.getUUID());
        return running == null ? null : running.kind;
    }

    private static boolean finish(ServerPlayer player)
    {
        var running = RUNNING.remove(player.getUUID());
        if (running == null)
            return false;
        if (running.kind == CurseKind.RAPTURE)
            RaptureLift.finish(player);
        if (running.kind.seenByOthers() && player.level() instanceof ServerLevel)
            sendToWatchers(player, new CursePayloads.Unbear(player.getId()));
        return true;
    }

    // The afflicted client tells a curse is over, whether one that lasts until it says so or one it ended early; word of one since replaced leaves the
    // new one running. The one curse that really happens is the server's to end, whatever a client says
    public static void onSettled(ServerPlayer player, long seed)
    {
        var running = RUNNING.get(player.getUUID());
        if (running != null && running.seed == seed && running.kind != CurseKind.RAPTURE)
            finish(player);
    }

    public static void onLeave(ServerPlayer player)
    {
        finish(player);
        NEXT_STRIKE_AT.remove(player.getUUID());
    }

    public static void clear()
    {
        RUNNING.clear();
        NEXT_STRIKE_AT.clear();
    }

    private static final class Running
    {
        private final CurseKind   kind;
        private final long        seed;
        private final ServerLevel level;
        private int age;

        private Running(CurseKind kind, long seed, ServerLevel level)
        {
            this.kind = kind;
            this.seed = seed;
            this.level = level;
        }
    }
}
