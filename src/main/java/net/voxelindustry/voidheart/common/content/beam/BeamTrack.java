package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One straight track of a forge's beam graph, from the endpoint it feeds (the forge or a focus) out to its emitter.
 *
 * @param origin     the forge or focus the track feeds
 * @param direction  the way the track runs out from its origin
 * @param pairs      the monolith pairs along it, the forge's own excluded
 * @param emitter    what starts its beam: a pillar, a focus or a collector
 * @param emitterPos where that emitter stands, one block up for a collector
 * @param collector  the collector that tunes its beam, the emitter itself or one within the track's reach, none when the track runs untuned
 * @param pitch      the distance between its pairs, from {@link ForgeFrame#pitch()}
 */
public record BeamTrack(BlockPos origin, Direction direction, int pairs, BeamNodeKind emitter, BlockPos emitterPos, @Nullable BlockPos collector, int pitch)
{
    /**
     * Where a collector may sit over the track: centred one block above each of its pairs.
     */
    public List<BlockPos> pairTops()
    {
        var tops = new ArrayList<BlockPos>(pairs);
        for (var i = 0; i < pairs; i++)
            tops.add(origin.relative(direction, pitch * (i + 1)).above(3));
        return tops;
    }

    /**
     * Where a collector would tune this track: over its pairs, while it has none and its beam is its own. A track fed by a focus carries the beams joined
     * there, which a collector would retune whole, so it offers none.
     */
    public List<BlockPos> collectorSlots()
    {
        if (collector != null || emitter == BeamNodeKind.FOCUS)
            return List.of();
        return pairTops();
    }

    /**
     * Where a relay would best stand to feed the track's collector, nearest first: on the columns flanking it when it sits over a pair, then above
     * and around it. None when the track has no collector to feed.
     */
    public List<BlockPos> relaySpots()
    {
        if (collector == null)
            return List.of();
        var side = direction.getClockWise();
        var spots = new ArrayList<BlockPos>();
        if (pairTops().contains(collector))
        {
            spots.add(collector.relative(side, 2));
            spots.add(collector.relative(side, -2));
        }
        spots.add(collector.above());
        spots.add(collector.relative(direction));
        spots.add(collector.relative(side));
        spots.add(collector.relative(side.getOpposite()));
        return spots;
    }
}
