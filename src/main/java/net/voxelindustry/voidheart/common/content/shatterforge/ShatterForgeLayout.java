package net.voxelindustry.voidheart.common.content.shatterforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamTrack;
import net.voxelindustry.voidheart.common.content.beam.BeamWorldView;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Geometry of a Shatter Forge with a single track, shared by the structure preview and its size inference.
 * Must stay consistent with {@link BeamResolver}.
 */
public final class ShatterForgeLayout
{
    public enum Part
    {
        CONDUIT,
        COLUMN_BOTTOM,
        COLUMN_MIDDLE,
        COLUMN_TOP,
        PILLAR;

        public boolean isColumn()
        {
            return this == COLUMN_BOTTOM || this == COLUMN_MIDDLE || this == COLUMN_TOP;
        }
    }

    /**
     * @param kind what is built there on this frame: a column is a monolith on an old forge and a conduit on a new one
     */
    public record Expected(BlockPos pos, Part part, BeamNodeKind kind)
    {
        /**
         * @return whether what stands there already does the part's work
         */
        public boolean isMet(BeamNodeKind actual, ForgeFrame frame)
        {
            return part.isColumn() ? frame.isColumn(actual) : actual == kind;
        }
    }

    private ShatterForgeLayout()
    {
    }

    public static Direction front(Direction.Axis forgeAxis)
    {
        return forgeAxis == Direction.Axis.Z ? Direction.NORTH : Direction.WEST;
    }

    private static BlockPos at(BlockPos origin, Direction d, int f, int r, int y)
    {
        return origin.relative(d, f).relative(d.getClockWise(), r).above(y);
    }

    private static void addPair(List<Expected> out, BlockPos origin, Direction d, int f, ForgeFrame frame)
    {
        for (var r = -2; r <= 2; r++)
            out.add(new Expected(at(origin, d, f, r, -1), Part.CONDUIT, BeamNodeKind.CONDUIT));

        var column = frame.column();
        for (var r = -2; r <= 2; r += 4)
        {
            out.add(new Expected(at(origin, d, f, r, 0), Part.COLUMN_BOTTOM, column));
            out.add(new Expected(at(origin, d, f, r, 1), Part.COLUMN_MIDDLE, column));
            out.add(new Expected(at(origin, d, f, r, 2), Part.COLUMN_TOP, column));
        }
    }

    /**
     * Every block of a forge whose track runs along d with the given number of pairs, the forge pair included, ending with the source pillar.
     */
    public static List<Expected> expected(BlockPos forge, Direction d, int trackPairs, ForgeFrame frame)
    {
        var out = new ArrayList<Expected>();
        addPair(out, forge, d, 0, frame);
        addTrack(out, forge, d, trackPairs, frame);
        return out;
    }

    /**
     * Every block of a track leaving a focus by one of its inputs with the given number of pairs, ending with the source pillar. The conduit under
     * the input comes first, even with no pair.
     */
    public static List<Expected> branch(BlockPos focus, Direction d, int pairs, ForgeFrame frame)
    {
        var out = new ArrayList<Expected>();
        if (pairs == 0)
            out.add(new Expected(at(focus, d, 1, 0, -1), Part.CONDUIT, BeamNodeKind.CONDUIT));
        addTrack(out, focus, d, pairs, frame);
        return out;
    }

    private static void addTrack(List<Expected> out, BlockPos origin, Direction d, int pairs, ForgeFrame frame)
    {
        var pitch = frame.pitch();
        for (var i = 0; i < pairs; i++)
        {
            for (var f = pitch * i + 1; f < pitch * (i + 1); f++)
                out.add(new Expected(at(origin, d, f, 0, -1), Part.CONDUIT, BeamNodeKind.CONDUIT));
            addPair(out, origin, d, pitch * (i + 1), frame);
        }
        out.add(new Expected(endSlot(origin, d, pairs, frame), Part.PILLAR, BeamNodeKind.PILLAR));
    }

    /**
     * Spots where a collector can retune the track beam: centered one block above each pair of the track.
     */
    public static List<BlockPos> optionalCollectors(BlockPos forge, Direction d, int trackPairs, ForgeFrame frame)
    {
        var out = new ArrayList<BlockPos>();
        for (var i = 0; i < trackPairs; i++)
            out.add(at(forge, d, frame.pitch() * (i + 1), 0, 3));
        return out;
    }

    public static BlockPos endSlot(BlockPos forge, Direction d, int trackPairs, ForgeFrame frame)
    {
        return at(forge, d, frame.pitch() * trackPairs + 1, 0, 0);
    }

    /**
     * A pair of columns standing somewhere in a forge's beam graph.
     *
     * @param centre the middle of its row, level with the forge
     * @param axis   the way the track runs between its columns
     */
    public record Pair(BlockPos centre, Direction.Axis axis)
    {
        public static final Codec<Pair> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        BlockPos.CODEC.fieldOf("centre").forGetter(Pair::centre),
                        Direction.Axis.CODEC.fieldOf("axis").forGetter(Pair::axis)
                ).apply(instance, Pair::new));
    }

    /**
     * Every pair of a build where it stands, on the branches of its foci too, the forge's own first and then by how far the beam runs from each to the
     * forge.
     */
    public static List<Pair> pairs(BlockPos forge, Direction.Axis forgeAxis, List<BeamTrack> tracks)
    {
        var out = new ArrayList<Pair>();
        out.add(new Pair(forge, forgeAxis));

        record Reached(Pair pair, int distance)
        {
        }
        var reached = new ArrayList<Reached>();
        for (var track : tracks)
        {
            var before = distanceToForge(forge, track.origin(), tracks);
            for (var i = 1; i <= track.pairs(); i++)
            {
                var along = track.pitch() * i;
                reached.add(new Reached(new Pair(track.origin().relative(track.direction(), along), track.direction().getAxis()), before + along));
            }
        }
        reached.stream().sorted(Comparator.comparingInt(Reached::distance)).forEach(each -> out.add(each.pair()));
        return List.copyOf(out);
    }

    /**
     * @return the blocks the beam runs from a forge or focus to the forge
     */
    private static int distanceToForge(BlockPos forge, BlockPos from, List<BeamTrack> tracks)
    {
        var distance = 0;
        var current = from;
        // Each step goes one track nearer the forge, so there are never more steps than tracks
        for (var step = 0; step < tracks.size() && !current.equals(forge); step++)
        {
            for (var track : tracks)
            {
                if (track.emitterPos().equals(current))
                {
                    distance += track.pitch() * track.pairs() + 1;
                    current = track.origin();
                    break;
                }
            }
        }
        return distance;
    }

    private static int segmentMatches(BeamWorldView view, BlockPos forge, Direction d, int segment, ForgeFrame frame)
    {
        var matches = 0;
        var pitch = frame.pitch();
        var f = pitch * (segment + 1);

        for (var gap = f - pitch + 1; gap < f; gap++)
        {
            if (view.kindAt(at(forge, d, gap, 0, -1)) == BeamNodeKind.CONDUIT)
                matches++;
        }
        for (var r = -2; r <= 2; r++)
        {
            if (view.kindAt(at(forge, d, f, r, -1)) == BeamNodeKind.CONDUIT)
                matches++;
        }
        for (var r = -2; r <= 2; r += 4)
        {
            for (var y = 0; y <= 2; y++)
            {
                if (frame.isColumn(view.kindAt(at(forge, d, f, r, y))))
                    matches++;
            }
        }
        return matches;
    }

    private static boolean isSegmentComplete(BeamWorldView view, BlockPos forge, Direction d, int segment, ForgeFrame frame)
    {
        // The gap's conduits, the row of five and the two columns of three
        return segmentMatches(view, forge, d, segment, frame) == frame.pitch() - 1 + 5 + 6;
    }

    /**
     * Picks the side of the forge that already holds the most track blocks, the front when nothing is built.
     */
    public static Direction inferDirection(BeamWorldView view, BlockPos forge, Direction.Axis forgeAxis, ForgeFrame frame)
    {
        var front = front(forgeAxis);
        var back = front.getOpposite();

        var frontScore = directionScore(view, forge, front, frame);
        var backScore = directionScore(view, forge, back, frame);
        return backScore > frontScore ? back : front;
    }

    private static int directionScore(BeamWorldView view, BlockPos forge, Direction d, ForgeFrame frame)
    {
        var score = 0;
        for (var segment = 0; segment < frame.maxTrackPairs(); segment++)
        {
            var matches = segmentMatches(view, forge, d, segment, frame);
            if (matches == 0)
                break;
            score += matches;
        }
        if (isEmitter(view, endSlot(forge, d, completeSegments(view, forge, d, frame), frame)))
            score += 1;
        return score;
    }

    public static int completeSegments(BeamWorldView view, BlockPos forge, Direction d, ForgeFrame frame)
    {
        var segments = 0;
        while (segments < frame.maxTrackPairs() && isSegmentComplete(view, forge, d, segments, frame))
            segments++;
        return segments;
    }

    /**
     * Whether something that can emit a beam already ends the track at this slot.
     */
    public static boolean isEmitter(BeamWorldView view, BlockPos slot)
    {
        var kind = view.kindAt(slot);
        // Over a conduit, a collector only retunes a track that runs on under it, as BeamResolver reads it
        return kind == BeamNodeKind.PILLAR || kind == BeamNodeKind.FOCUS
               || view.kindAt(slot.above()) == BeamNodeKind.COLLECTOR && view.kindAt(slot.below()) != BeamNodeKind.CONDUIT;
    }
}
