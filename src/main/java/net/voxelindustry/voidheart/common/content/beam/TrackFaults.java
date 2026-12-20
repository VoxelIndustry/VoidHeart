package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.beam.FormationError.COLLECTOR_OVER_CONDUIT;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.COLLECTOR_OVER_GAP;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.END_BESIDE;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.END_TOO_CLOSE;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.END_TOO_FAR;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.END_TOO_HIGH;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.END_TOO_LOW;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.TRACK_LEADS_NOWHERE;
import static net.voxelindustry.voidheart.common.content.beam.FormationError.WRONG_PITCH;

/**
 * What a player most likely meant where a track fails, so its fault names the block to move and where to, not only that the track fails.
 * Must read tracks as {@link BeamResolver} does.
 */
public final class TrackFaults
{
    /**
     * How far along the track from where its end belongs a block standing out of place is still taken for that end.
     */
    public static final int NEAR = 2;

    private record Miss(int r, int y, FormationError error)
    {
    }

    /**
     * Where a pillar or focus meant to end a track may stand instead of its slot, tried in this order. On the line it can only stand past the
     * track's reach, or the walk would have found it.
     */
    private static final List<Miss> EMITTER_MISSES = List.of(
            new Miss(0, 0, END_TOO_FAR),
            new Miss(-1, 0, END_BESIDE),
            new Miss(1, 0, END_BESIDE),
            new Miss(0, 1, END_TOO_HIGH),
            new Miss(0, -1, END_TOO_LOW));

    /**
     * Where a collector meant to end a track may stand instead of one over its slot.
     */
    private static final List<Miss> COLLECTOR_MISSES = List.of(
            new Miss(0, 0, END_TOO_LOW),
            new Miss(0, 2, END_TOO_HIGH),
            new Miss(-1, 1, END_BESIDE),
            new Miss(1, 1, END_BESIDE));

    private static final int[] PAIR_ROW = {-2, -1, 1, 2};

    private TrackFaults()
    {
    }

    /**
     * Nothing ends the track within its reach.
     *
     * @param optional whether the track leaves a focus, which leaves it unused unless something near its end was plainly meant for it
     * @return the fault, or null for an optional track to leave unused
     */
    static @Nullable FormationFault noEmitter(BeamWorldView view, ForgeFrame frame, BlockPos origin, Direction d, boolean optional)
    {
        var slot = endSlot(view, frame, origin, d);
        // A focus's input with no pair along it may be a crossing track's conduit, so nothing is read as meant for it
        if (optional && slot == 1)
            return null;

        var miss = nearMiss(view, origin, d, slot);
        if (miss != null || optional)
            return miss;
        return FormationFault.at(TRACK_LEADS_NOWHERE, at(origin, d, slot, 0, 0), BeamNodeKind.PILLAR).withTrack(d);
    }

    /**
     * Something ends the track off the slot after a pair.
     *
     * @param emitterF how far along the track it stands
     * @param emitterPos where it stands, one up for a collector
     */
    static FormationFault offSlot(BeamWorldView view, ForgeFrame frame, BlockPos origin, Direction d, int emitterF, BeamNodeKind kind,
                                  BlockPos emitterPos)
    {
        var pitch = frame.pitch();
        // A collector only ends a track where no conduit runs under it: with the line running on past it, the one under it is missing
        if (kind == BeamNodeKind.COLLECTOR && isConduit(view, at(origin, d, emitterF + 1, 0, -1)))
            return FormationFault.at(COLLECTOR_OVER_GAP, at(origin, d, emitterF, 0, -1), BeamNodeKind.CONDUIT).withTrack(d);

        var other = frame == ForgeFrame.OLD ? ForgeFrame.GRAVEN : ForgeFrame.OLD;
        if ((emitterF - 1) % other.pitch() == 0 && pairStarted(view, origin, d, other.pitch()) && !pairStarted(view, origin, d, pitch))
            return FormationFault.at(WRONG_PITCH, pairBlock(view, origin, d, other.pitch()), frame.column()).withTrack(d);

        var lift = kind == BeamNodeKind.COLLECTOR ? 1 : 0;
        var pairs = (emitterF - 1) / pitch;
        var next = pitch * (pairs + 1);
        // Short of a pair already begun, it belongs past that pair; else back past the last one
        if (pairStarted(view, origin, d, next))
            return FormationFault.moved(END_TOO_CLOSE, emitterPos, at(origin, d, next + 1, 0, lift), kind, d);
        return FormationFault.moved(END_TOO_FAR, emitterPos, at(origin, d, pitch * pairs + 1, 0, lift), kind, d);
    }

    /**
     * No track of a build ends at a pillar. A collector ending one on its slot with the line running on past it was most likely meant to retune it,
     * the conduit under it missing. Two conduits past it tell it from a track crossing there, which lays one.
     */
    static @Nullable FormationFault noItemSource(BeamWorldView view, List<BeamTrack> tracks)
    {
        for (var track : tracks)
        {
            if (track.emitter() != BeamNodeKind.COLLECTOR)
                continue;
            var f = track.pairs() * track.pitch() + 1;
            if (isConduit(view, at(track.origin(), track.direction(), f + 1, 0, -1)) && isConduit(view, at(track.origin(), track.direction(), f + 2, 0, -1)))
                return FormationFault.at(COLLECTOR_OVER_GAP, at(track.origin(), track.direction(), f, 0, -1), BeamNodeKind.CONDUIT).withTrack(track.direction());
        }
        return null;
    }

    /**
     * Where the track's end belongs: just past its furthest pair begun, so a block missing from it doesn't pull the end back. The walk goes on over a
     * stretch of line with no pair yet, and stops at the first stretch with neither.
     *
     * @return how far along the track that slot stands
     */
    public static int endSlot(BeamWorldView view, ForgeFrame frame, BlockPos origin, Direction d)
    {
        var pitch = frame.pitch();
        var last = 0;
        for (var pair = 1; pair <= frame.maxTrackPairs(); pair++)
        {
            if (pairStarted(view, origin, d, pitch * pair))
                last = pair;
            else if (!lineStarted(view, origin, d, pitch * (pair - 1) + 1, pitch * pair))
                break;
        }
        return pitch * last + 1;
    }

    /**
     * A pillar or focus near the slot comes before any collector, since a collector there may only be meant to retune the track.
     */
    private static @Nullable FormationFault nearMiss(BeamWorldView view, BlockPos origin, Direction d, int slot)
    {
        var expected = at(origin, d, slot, 0, 0);
        for (var distance = 0; distance <= NEAR; distance++)
        {
            for (var f : around(slot, distance))
            {
                for (var miss : EMITTER_MISSES)
                {
                    var pos = at(origin, d, f, miss.r(), miss.y());
                    var kind = view.kindAt(pos);
                    if (kind == BeamNodeKind.PILLAR || kind == BeamNodeKind.FOCUS)
                        return FormationFault.moved(miss.error(), pos, expected, kind, d);
                }
            }
        }

        var floating = expected.above();
        // Short of the slot, a collector stands over the track's own pairs and gaps, where it retunes
        for (var f = slot; f <= slot + NEAR; f++)
        {
            var over = at(origin, d, f, 0, 1);
            if (view.kindAt(over) == BeamNodeKind.COLLECTOR && isConduit(view, at(origin, d, f, 0, -1)))
                return FormationFault.at(COLLECTOR_OVER_CONDUIT, at(origin, d, f, 0, -1), BeamNodeKind.COLLECTOR).withTrack(d);
            for (var miss : COLLECTOR_MISSES)
            {
                var pos = at(origin, d, f, miss.r(), miss.y());
                if (view.kindAt(pos) == BeamNodeKind.COLLECTOR)
                    return FormationFault.moved(miss.error(), pos, floating, BeamNodeKind.COLLECTOR, d);
            }
        }
        return null;
    }

    private static int[] around(int slot, int distance)
    {
        if (distance == 0)
            return new int[]{slot};
        return slot - distance >= 1 ? new int[]{slot - distance, slot + distance} : new int[]{slot + distance};
    }

    /**
     * Whether any block of a pair's row or columns stands at f, its middle aside, which is the track's own line.
     */
    static boolean pairStarted(BeamWorldView view, BlockPos origin, Direction d, int f)
    {
        return pairBlockOrNull(view, origin, d, f) != null;
    }

    private static BlockPos pairBlock(BeamWorldView view, BlockPos origin, Direction d, int f)
    {
        var block = pairBlockOrNull(view, origin, d, f);
        return block == null ? at(origin, d, f, 0, -1) : block;
    }

    /**
     * The columns first, which stand out more than a row in the floor.
     */
    private static @Nullable BlockPos pairBlockOrNull(BeamWorldView view, BlockPos origin, Direction d, int f)
    {
        for (var y = 0; y <= 2; y++)
        {
            for (var r = -2; r <= 2; r += 4)
            {
                var pos = at(origin, d, f, r, y);
                var kind = view.kindAt(pos);
                if (kind == BeamNodeKind.CONDUIT || kind == BeamNodeKind.MONOLITH)
                    return pos;
            }
        }
        for (var r : PAIR_ROW)
        {
            var pos = at(origin, d, f, r, -1);
            if (isConduit(view, pos))
                return pos;
        }
        return null;
    }

    private static boolean lineStarted(BeamWorldView view, BlockPos origin, Direction d, int from, int to)
    {
        for (var f = from; f <= to; f++)
        {
            if (isConduit(view, at(origin, d, f, 0, -1)))
                return true;
        }
        return false;
    }

    private static boolean isConduit(BeamWorldView view, BlockPos pos)
    {
        return view.kindAt(pos) == BeamNodeKind.CONDUIT;
    }

    private static BlockPos at(BlockPos origin, Direction d, int f, int r, int y)
    {
        return origin.relative(d, f).relative(d.getClockWise(), r).above(y);
    }
}
