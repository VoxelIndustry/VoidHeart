package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.world.shores.BarqueTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.StoneBarque;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The tide in the Ferryman's barques' holds ({@link BarqueTide}), drawing whoever stands in it toward the stern. The server draws creatures and loose
 * items in the holds near a player from the plan; each client draws its own player, from the holds its urns told it of ({@link PaleUrnTile#hold}),
 * which the hold's drawing reads as well. Nothing is saved.
 */
public final class BarqueHolds
{
    /** How near a player must stand for a hold's tide to draw what is in it. */
    public static final double REACH = 64;

    /** One barque's hold: its columns at the height those in it stand at, that height, the way to its stern and a box round it. */
    public record Hold(Level level, BlockPos urn, Set<Long> cells, int floor, Direction stern, AABB box)
    {
        public static Hold of(Level level, BlockPos urn, Collection<BlockPos> cells, int floor, Direction stern)
        {
            var keys = new HashSet<Long>();
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (var cell : cells)
            {
                keys.add(BlockPos.asLong(cell.getX(), floor, cell.getZ()));
                minX = Math.min(minX, cell.getX());
                minZ = Math.min(minZ, cell.getZ());
                maxX = Math.max(maxX, cell.getX());
                maxZ = Math.max(maxZ, cell.getZ());
            }
            return new Hold(level, urn.immutable(), keys, floor, stern, new AABB(minX, floor - 0.5, minZ, maxX + 1, floor + 1.5, maxZ + 1));
        }

        /** How it draws something standing at a place, or null where it doesn't: out of the hold, over the tide, or on something standing out of it. */
        public @Nullable Vec3 pull(Entity entity, double tideTime)
        {
            int x = entity.getBlockX();
            int z = entity.getBlockZ();
            if (!cells.contains(BlockPos.asLong(x, floor, z)) || !BarqueTide.standsIn(floor, tideTime, entity.getY())
                || !tideLiesOver(level, new BlockPos(x, floor, z)))
                return null;
            return new Vec3(stern.getStepX() * BarqueTide.PULL, 0, stern.getStepZ() * BarqueTide.PULL);
        }
    }

    private static final Map<BlockPos, Hold> SEEN = new HashMap<>();

    private BarqueHolds()
    {
    }

    /** Whether the hold's tide lies over a column at the height those in it stand at: nothing there standing out of it, as a stair or an urn does. */
    public static boolean tideLiesOver(BlockGetter level, BlockPos at)
    {
        var shape = level.getBlockState(at).getCollisionShape(level, at);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) < BarqueTide.DEPTH - 0.01;
    }

    // ---- The client's

    /** Keeps a hold an urn told the client of. */
    public static void seen(Hold hold)
    {
        SEEN.put(hold.urn(), hold);
    }

    public static void gone(BlockPos urn)
    {
        SEEN.remove(urn);
    }

    /** The holds the client knows of in a level, forgetting those of any other. */
    public static Collection<Hold> seen(Level level)
    {
        SEEN.values().removeIf(hold -> hold.level() != level);
        return SEEN.values();
    }

    public static void forget()
    {
        SEEN.clear();
    }

    /** How the holds the client knows of draw its own player this tick, or null. */
    public static @Nullable Vec3 pullOnClient(Player player, double tideTime)
    {
        if (player.isSpectator() || player.getAbilities().flying)
            return null;
        for (var hold : seen(player.level()))
        {
            if (!hold.box().inflate(1).contains(player.position()))
                continue;
            var pull = hold.pull(player, tideTime);
            if (pull != null)
                return pull;
        }
        return null;
    }

    // ---- The server's

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || !level.tickRateManager().runsNormally())
            return;
        double tideTime = ShoresClocks.tideTime(level);
        if (BarqueTide.depth(tideTime) < BarqueTide.LEAST)
            return;
        var plan = ShoresPlan.of(level.getSeed());
        var touched = new HashSet<StoneBarque>();
        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            int dominion = ShoresTerrain.dominionNear(player.getBlockX());
            if (plan.pilgrim(dominion) != ShoresPilgrim.FERRYMAN)
                continue;
            for (var mark : plan.marks(dominion).marks())
            {
                if (!(mark instanceof StoneBarque barque) || touched.contains(barque))
                    continue;
                double dx = mark.x() + 0.5 - player.getX();
                double dz = mark.z() + 0.5 - player.getZ();
                if (dx * dx + dz * dz > REACH * REACH)
                    continue;
                touched.add(barque);
                var cells = barque.holdCells().stream().map(cell -> new BlockPos(cell[0], barque.feet(), cell[1])).toList();
                draw(level, Hold.of(level, new BlockPos(mark.urn()[0], mark.urn()[1], mark.urn()[2]), cells, barque.feet(), barque.stern()), tideTime);
            }
        }
    }

    /** Draws the creatures and loose items standing in a hold's tide toward its stern; players draw themselves. */
    private static void draw(Level level, Hold hold, double tideTime)
    {
        List<Entity> inside = level.getEntities((Entity) null, hold.box(), entity -> !(entity instanceof Player)
                                                                                     && (entity instanceof LivingEntity || entity instanceof ItemEntity));
        for (var entity : inside)
        {
            var pull = hold.pull(entity, tideTime);
            if (pull != null)
                entity.setDeltaMovement(entity.getDeltaMovement().add(pull));
        }
    }
}
