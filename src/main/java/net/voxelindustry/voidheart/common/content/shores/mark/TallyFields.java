package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.FieldCount;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.TallyField;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

/**
 * The Tallyman's stelae fields counting whoever lingers among them: a while there, and while its pilgrim stands, a survival player gets the hall's count
 * over their head ({@link TallyMark#field}); it fades once they leave the field, and run out, its dominion's muster is told where they stood as if the
 * throne had seen them. How long each has lingered is held here, unsaved.
 */
public final class TallyFields
{
    /** How far from a field's middle a place may lie and still be near it. */
    private static final double NEAR = 32;

    private static final Map<UUID, Integer>   LINGER = new HashMap<>();
    private static final Map<UUID, TallyMark> COUNTS = new HashMap<>();
    private static @Nullable ServerLevel       lingeringIn;

    private TallyFields()
    {
    }

    /** The field near a place, if its dominion is the Tallyman's. */
    public static @Nullable TallyField near(ServerLevel level, double x, double z)
    {
        var plan = ShoresPlan.of(level.getSeed());
        int dominion = VoidShores.dominionAt((int) Math.floor(x));
        if (dominion < 0 || plan.pilgrim(dominion) != ShoresPilgrim.TALLYMAN)
            return null;
        return plan.marks(dominion).near(x, z, NEAR) instanceof TallyField field ? field : null;
    }

    /** Whether someone stands among a field's stelae, on its trodden ash. */
    public static boolean among(ServerLevel level, Entity entity)
    {
        var field = near(level, entity.getX(), entity.getZ());
        return field != null && field.among(entity.getBlockX(), entity.getBlockZ()) && FieldCount.onGround(entity.getY(), field.feet());
    }

    /** Whether someone could be counted at all: a survival player in a dominion whose pilgrim stands. */
    private static boolean countable(ServerLevel level, ServerPlayer player)
    {
        if (player.isSpectator() || player.isCreative() || !player.isAlive())
            return false;
        int dominion = VoidShores.dominionAt(player.getBlockX());
        return dominion >= 0 && ThroneWatch.stands(level.getServer(), dominion);
    }

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || !level.tickRateManager().runsNormally())
            return;
        if (level != lingeringIn)
        {
            LINGER.clear();
            COUNTS.clear();
            lingeringIn = level;
        }
        COUNTS.values().removeIf(Entity::isRemoved);
        var present = new HashSet<UUID>();
        for (var player : level.players())
        {
            var id = player.getUUID();
            present.add(id);
            if (!countable(level, player))
            {
                LINGER.remove(id);
                continue;
            }
            // Counted already, it is the count that runs now, and lingering starts again once it is over
            if (COUNTS.containsKey(id))
            {
                LINGER.remove(id);
                continue;
            }
            int linger = FieldCount.lingered(LINGER.getOrDefault(id, 0), among(level, player));
            if (FieldCount.counted(linger))
            {
                LINGER.remove(id);
                count(level, player);
            }
            else if (linger > 0)
                LINGER.put(id, linger);
            else
                LINGER.remove(id);
        }
        LINGER.keySet().retainAll(present);
    }

    /** Hangs a field's count over a player now, unless one already does. */
    public static @Nullable TallyMark count(ServerLevel level, ServerPlayer player)
    {
        var counting = COUNTS.get(player.getUUID());
        if (counting != null && !counting.isRemoved())
            return counting;
        var mark = TallyMark.field(level, player);
        COUNTS.put(player.getUUID(), mark);
        return mark;
    }

    /** A player's count ran out among the stelae: their dominion's muster is told where they stand, as if its throne had seen them. */
    public static void tallied(ServerLevel level, ServerPlayer player)
    {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.TALLY_FALL, SoundSource.HOSTILE, 2, 0.7F);
        int dominion = VoidShores.dominionAt(player.getBlockX());
        if (dominion >= 0)
            ThroneWatch.reported(level, dominion, player);
    }

    /** How long a player has lingered among the stelae, for review. */
    public static int lingered(UUID player)
    {
        return LINGER.getOrDefault(player, 0);
    }
}
