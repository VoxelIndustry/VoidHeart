package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.dimension.DimensionType;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.door.RiftKeys;
import net.voxelindustry.voidheart.common.content.door.RiftPairs;
import net.voxelindustry.voidheart.common.content.door.VoidDoorLinks;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;

/**
 * The open ways a failed reactor's blast goes out through, each to its far side. In a pocket, the dead zone covers the whole pocket and every open
 * way out of it counts; anywhere else, a way counts when its opening lies in the dead zone: open portal-frame pairs, void doors and rift entries
 * standing open, and Nether portals, which lead to the portal vanilla's search finds on the other side, never one it would make. The blast goes one
 * hop only: these are found once, where the reactor failed.
 */
public final class ReactorWays
{
    /**
     * A far side the blast comes out at.
     *
     * @param through what it came through, for the log and review
     */
    public record Exit(ServerLevel level, BlockPos pos, String through)
    {
    }

    private static final Predicate<Holder<PoiType>> NETHER_PORTAL = holder -> holder.is(PoiTypes.NETHER_PORTAL);

    private ReactorWays()
    {
    }

    /**
     * The pocket the spot lies in, or null outside every pocket.
     */
    public static @Nullable VoidHeartData pocketAt(ServerLevel level, BlockPos pos)
    {
        if (level.dimension() != VoidHeart.VOID_WORLD_KEY)
            return null;
        var state = VoidPocketState.getVoidPocketState(level);
        return state.ownerAt(pos).map(state::getHeartData).orElse(null);
    }

    /**
     * The scar widened to reach every block of the pocket it failed in.
     */
    public static ReactorScar coverPocket(ReactorScar scar, VoidHeartData pocket)
    {
        var centre = pocket.pocketPos().above(VoidHeartData.CENTER_ABOVE_HEART - pocket.heartRise());
        int reach = VoidHeartData.POCKET_REACH - 1;
        return scar.withRadius(Math.max(scar.radius(), ReactorScar.radiusCovering(scar.x(), scar.y(), scar.z(),
                centre.getX() - reach, centre.getY() - reach, centre.getZ() - reach,
                centre.getX() + reach, centre.getY() + reach, centre.getZ() + reach)));
    }

    /**
     * Every open way out of the scar's dead zone, at most once for each far side.
     */
    public static List<Exit> from(ServerLevel level, ReactorScar scar, @Nullable VoidHeartData pocket)
    {
        var server = level.getServer();
        Predicate<BlockPos> within = pocket != null ? pocket::contains : pos -> scar.deadCovers(pos.getX(), pos.getY(), pos.getZ(), scar.start());
        var exits = new LinkedHashMap<GlobalPos, Exit>();

        // Portal frames whose core stands in it, open and linked
        int reach = (int) Math.ceil(scar.radius());
        for (int chunkX = (scar.x() - reach) >> 4; chunkX <= (scar.x() + reach) >> 4; chunkX++)
        {
            for (int chunkZ = (scar.z() - reach) >> 4; chunkZ <= (scar.z() + reach) >> 4; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (!(entity instanceof PortalFrameCoreTile core) || core.getLink() == null || core.isBroken() || core.isDark()
                        || !within.test(core.getBlockPos()))
                        continue;
                    var link = core.getLink();
                    add(exits, server.getLevel(link.world()), link.pos(), "portal frame at " + core.getBlockPos().toShortString());
                }
            }
        }

        // Void doors standing open: a pocket's door leads out to the door it is linked to, an outside door into its pocket
        var voidLevel = server.getLevel(VoidHeart.VOID_WORLD_KEY);
        for (var link : VoidDoorLinks.get(server).bySource().entrySet())
        {
            var source = link.getKey();
            var voidDoor = link.getValue();
            if (level == voidLevel && within.test(voidDoor) && isOpen(level, voidDoor))
                add(exits, server.getLevel(source.dimension()), source.pos(), "void door at " + voidDoor.toShortString());
            else if (source.dimension() == level.dimension() && within.test(source.pos()) && isOpen(level, source.pos()))
                add(exits, voidLevel, voidDoor, "door at " + source.pos().toShortString());
        }

        // Rifts held open by a key: the pocket's door to its entry, or the entry back to the pocket
        for (var pair : RiftPairs.get(server).pairs())
        {
            var entryLevel = server.getLevel(pair.entry().dimension());
            if (voidLevel == null || entryLevel == null || !isOpen(voidLevel, pair.door()) || !RiftKeys.isEntry(entryLevel, pair.entry().pos()))
                continue;
            if (level == voidLevel && within.test(pair.door()))
                add(exits, entryLevel, pair.entry().pos(), "rift at " + pair.door().toShortString());
            else if (entryLevel == level && within.test(pair.entry().pos()))
                add(exits, voidLevel, pair.door(), "rift entry at " + pair.entry().pos().toShortString());
        }

        netherPortals(level, scar, within, exits);
        return new ArrayList<>(exits.values());
    }

    /**
     * Nether portals in reach, each leading to the portal vanilla's search finds on the other side. None is ever made.
     */
    private static void netherPortals(ServerLevel level, ReactorScar scar, Predicate<BlockPos> within, LinkedHashMap<GlobalPos, Exit> exits)
    {
        var server = level.getServer();
        ServerLevel destination;
        if (level.dimension() == Level.NETHER)
            destination = server.getLevel(Level.OVERWORLD);
        else if (level.dimension() == Level.OVERWORLD)
            destination = server.getLevel(Level.NETHER);
        else
            return;
        if (destination == null)
            return;

        var centre = new BlockPos(scar.x(), scar.y(), scar.z());
        var blocks = level.getPoiManager().getInRange(NETHER_PORTAL, centre, (int) Math.ceil(scar.radius()), PoiManager.Occupancy.ANY)
                .map(record -> record.getPos().immutable())
                .filter(within)
                .toList();
        var scale = DimensionType.getTeleportationScale(level.dimensionType(), destination.dimensionType());
        var searched = new java.util.HashSet<BlockPos>();
        for (var block : blocks)
        {
            var border = destination.getWorldBorder();
            var exitPos = border.clampToBounds(block.getX() * scale, block.getY(), block.getZ() * scale);
            // A portal's blocks all scale to nearly one spot, so each spot is searched once
            if (!searched.add(new BlockPos(exitPos.getX() >> 2, exitPos.getY() >> 2, exitPos.getZ() >> 2)))
                continue;
            destination.getPortalForcer().findClosestPortalPosition(exitPos, destination.dimension() == Level.NETHER, border)
                    .ifPresent(found -> add(exits, destination, found, "Nether portal at " + block.toShortString()));
        }
    }

    private static void add(LinkedHashMap<GlobalPos, Exit> exits, @Nullable ServerLevel level, BlockPos pos, String through)
    {
        if (level == null)
            return;
        // The blocks of one portal lead within a few blocks of each other, so exits closer than that are one
        var key = GlobalPos.of(level.dimension(), new BlockPos(pos.getX() >> 3, pos.getY() >> 3, pos.getZ() >> 3));
        exits.putIfAbsent(key, new Exit(level, pos.immutable(), through));
    }

    /**
     * Whether the door whose lower half stands at pos is open. Unloaded doors count as shut.
     */
    private static boolean isOpen(ServerLevel level, BlockPos pos)
    {
        if (!level.isLoaded(pos))
            return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }
}
