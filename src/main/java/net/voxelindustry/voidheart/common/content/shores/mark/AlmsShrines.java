package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.AlmsGreed;
import net.voxelindustry.voidheart.common.world.shores.AlmsShrine;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Almoner's alms tables answering greed: the first stack a player takes from one's urn is theirs, but another within {@link AlmsGreed#WINDOW} of their
 * last makes the heaped bowl nearest them fling a handful of biting coins round them ({@link BitingCoin#alms}). When each player last took from each urn
 * is held here, unsaved; the bowls keep their own emptiness and heap again on their own ({@link AlmsBowlBlock}).
 */
public final class AlmsShrines
{
    /** How far from a shrine's middle its urn may lie, looking for it. */
    private static final double NEAR  = 24;
    /** How far down from a taker's feet a coin looks for a floor to land on. */
    private static final int    FALLS = 4;

    private static final Map<Long, Map<UUID, Long>> TAKES = new HashMap<>();
    private static @Nullable ServerLevel            takenIn;

    private AlmsShrines()
    {
    }

    /** The alms table an urn stands on, if it stands on one in the Almoner's dominion. */
    public static @Nullable AlmsShrine at(ServerLevel level, BlockPos urn)
    {
        var plan = ShoresPlan.of(level.getSeed());
        int dominion = VoidShores.dominionAt(urn.getX());
        if (dominion < 0 || plan.pilgrim(dominion) != ShoresPilgrim.ALMONER)
            return null;
        if (!(plan.marks(dominion).near(urn.getX() + 0.5, urn.getZ() + 0.5, NEAR) instanceof AlmsShrine shrine))
            return null;
        int[] at = shrine.urn();
        return at[0] == urn.getX() && at[1] == urn.getY() && at[2] == urn.getZ() ? shrine : null;
    }

    /** Someone took from an alms table's urn: freely the first time in a while, and otherwise a bowl flings at them. */
    public static void took(ServerLevel level, BlockPos urn, ServerPlayer player)
    {
        if (player.isCreative() || player.isSpectator())
            return;
        if (level != takenIn)
        {
            TAKES.clear();
            takenIn = level;
        }
        var takes = TAKES.computeIfAbsent(urn.asLong(), ignored -> new HashMap<>());
        long now = level.getGameTime();
        long last = takes.getOrDefault(player.getUUID(), AlmsGreed.NEVER);
        takes.put(player.getUUID(), now);
        if (!AlmsGreed.greedy(last, now))
            return;
        var shrine = at(level, urn);
        if (shrine != null)
            fling(level, shrine, player);
    }

    /** Forgets every take, for review. */
    public static void forget()
    {
        TAKES.clear();
    }

    /** Flings a handful from the heaped bowl nearest someone round them, emptying it; false with every bowl empty. */
    public static boolean fling(ServerLevel level, AlmsShrine shrine, Entity at)
    {
        BlockPos bowl = null;
        double best = Double.MAX_VALUE;
        for (int[] each : shrine.bowls())
        {
            var pos = new BlockPos(each[0], each[1], each[2]);
            double distance = at.distanceToSqr(Vec3.atCenterOf(pos));
            if (AlmsBowlBlock.heaped(level.getBlockState(pos)) && distance < best)
            {
                bowl = pos;
                best = distance;
            }
        }
        if (bowl == null)
            return false;
        AlmsBowlBlock.spend(level, bowl);
        var from = new Vec3(bowl.getX() + 0.5, bowl.getY() + AlmsBowlBlock.HEAP[4] / 16, bowl.getZ() + 0.5);
        int order = 0;
        AlmsGreed.Ground ground = (x, z) -> landing(level, at.getX() + x, at.getY(), at.getZ() + z) != null;
        for (double[] offset : AlmsGreed.scatter(level.getRandom().nextLong(), ground))
        {
            var lands = landing(level, at.getX() + offset[0], at.getY(), at.getZ() + offset[1]);
            if (lands != null)
                BitingCoin.alms(level, lands, from, AlmonerPattern.flight(order++));
        }
        level.playSound(null, from.x, from.y, from.z, VoidHeartSounds.ALMONER_FLING, SoundSource.HOSTILE, 1, 1.15F + level.getRandom().nextFloat() * 0.1F);
        return true;
    }

    /** The top of the first floor at or under a place, or null with none near or water there. */
    private static @Nullable Vec3 landing(ServerLevel level, double x, double y, double z)
    {
        var cursor = BlockPos.containing(x, y + 0.5, z).mutable();
        for (int down = 0; down <= FALLS; down++, cursor.move(Direction.DOWN))
        {
            var state = level.getBlockState(cursor);
            if (!state.getFluidState().isEmpty())
                return null;
            var shape = state.getCollisionShape(level, cursor);
            if (shape.isEmpty())
                continue;
            // Not into a wall the place stands against
            var over = cursor.above();
            if (shape.max(Direction.Axis.Y) >= 1 && !level.getBlockState(over).getCollisionShape(level, over).isEmpty())
                return null;
            return new Vec3(x, cursor.getY() + shape.max(Direction.Axis.Y), z);
        }
        return null;
    }
}
