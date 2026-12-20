package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walks the beam graph backward from a Shatter Forge.
 * <p>
 * Rules:
 * <ul>
 * <li>The forge's {@link ForgeFrame} sets the pitch p of its pairs: 3 on an old forge, 4 on a new one.</li>
 * <li>A track runs from an endpoint (forge or focus input face) along a direction d. Segment i has conduits at y-1 on
 * f = pi+1..pi+p and, at f = p(i+1), a sideways conduit row r-2..r+2 at y-1 with 3-high columns at r±2: monoliths on an old forge, which also
 * takes conduits there, conduits on a new one.</li>
 * <li>The emitter of a track sits at f = pk+1 (k = complete segments) and is either a PILLAR at y0 (item source),
 * a FOCUS at y0 whose output faces the endpoint, or a COLLECTOR at y+1 with neither a pillar at y0 nor a conduit at y-1 under it.</li>
 * <li>A track adds k unattuned energy to the beam of its emitter (pillar and collector start from nothing, a focus
 * starts from the sum of its input tracks).</li>
 * <li>A collector retunes the whole beam to its aspect: the emitter collector, or any collector within the track's
 * reach: f 1 to one past the emitter (short of an emitting collector), r -2..2, y-1 to y+3, off every beam's path and not taken by
 * a track upstream. The collector nearest the endpoint wins and owns the whole contribution.</li>
 * <li>A focus has inputs on its back, left and right faces; each input face may start a track. An input track with
 * nothing at its end sources neither an item nor an essence and is left unused.</li>
 * <li>The forge needs its own pair and exactly one track (front or back). An old forge's graph holds exactly one item pillar, a new one's
 * one or more, one ingredient each.</li>
 * <li>Tracks may cross: the conduit where they meet belongs to both.</li>
 * </ul>
 * A fault ends only the track it lies on: the walk goes on through the rest of the graph, a focus out of place included, so that every fault of
 * the build is told at once, the first met first.
 */
public final class BeamResolver
{
    private static final int[] ROW_ORDER = {0, -1, 1, -2, 2};
    /**
     * The most faults a resolution keeps, which bounds what a forge saves and syncs of a build left in pieces.
     */
    public static final int MAX_FAULTS = 32;

    private BeamResolver()
    {
    }

    public static BeamResolution resolve(Level level, BlockPos forgePos)
    {
        return resolve(new LevelBeamWorldView(level), forgePos);
    }

    public static BeamResolution resolve(BeamWorldView view, BlockPos forgePos)
    {
        var frame = view.forgeFrame(forgePos);
        return new Run(view, frame).resolve(forgePos);
    }

    private record TrackResult(BeamComposition beam, Map<BlockPos, Integer> contributions)
    {
    }

    private static final class Run
    {
        private final BeamWorldView view;
        private final ForgeFrame frame;
        private final Set<BlockPos> structure = new LinkedHashSet<>();
        private final List<BeamSegment> segments = new ArrayList<>();
        private final List<BlockPos> itemSources = new ArrayList<>();
        private final Set<BlockPos> visitedFoci = new HashSet<>();
        private final List<BeamTrack> tracks = new ArrayList<>();
        private final List<FormationFault> faults = new ArrayList<>();
        private final List<BeamResolution.Focus> foci = new ArrayList<>();
        private final List<BeamResolution.Input> idleInputs = new ArrayList<>();
        private final List<BeamResolution.Input> strayFoci = new ArrayList<>();
        private final List<BeamResolution.Leg> legs = new ArrayList<>();
        private final Set<BlockPos> beamPaths = new HashSet<>();
        private final Set<BlockPos> claimedCollectors = new HashSet<>();
        private int totalPairs = 0;

        private Run(BeamWorldView view, ForgeFrame frame)
        {
            this.view = view;
            this.frame = frame;
        }

        private BeamResolution resolve(BlockPos forgePos)
        {
            var axis = view.forgeAxis(forgePos);
            var front = axis == Direction.Axis.Z ? Direction.NORTH : Direction.WEST;
            var back = front.getOpposite();

            checkPair(forgePos, front, 0, FormationError.NO_MONOLITH_AROUND);

            var conduitFront = is(forgePos.below().relative(front), BeamNodeKind.CONDUIT);
            var conduitBack = is(forgePos.below().relative(back), BeamNodeKind.CONDUIT);
            // With no one track to follow, there is nothing further to walk
            if (conduitFront && conduitBack)
                fault(FormationFault.at(FormationError.CONDUIT_BOTH_DIRECTION, forgePos.below().relative(back), BeamNodeKind.CONDUIT));
            else if (!conduitFront && !conduitBack)
                fault(FormationFault.at(FormationError.NO_TRACK, forgePos.below().relative(front), BeamNodeKind.CONDUIT).withTrack(front));
            if (conduitFront == conduitBack)
                return failed();

            var track = resolveTrack(forgePos, conduitFront ? front : back, false);

            // Short of item sources for a fault upstream, the build lacks nothing more
            if (itemSources.isEmpty() && faults.isEmpty())
            {
                var misread = TrackFaults.noItemSource(view, tracks);
                fault(misread != null ? misread : FormationFault.of(FormationError.NO_ITEM_SOURCE));
            }
            if (itemSources.size() > 1 && !frame.manyIngredients())
                fault(FormationFault.at(FormationError.MULTIPLE_ITEM_SOURCES, itemSources.get(1), BeamNodeKind.PILLAR));
            walkStrayFoci();
            if (!faults.isEmpty() || track == null)
                return failed();

            return new BeamResolution(track.beam(),
                    List.copyOf(segments),
                    Map.copyOf(track.contributions()),
                    List.copyOf(itemSources),
                    totalPairs,
                    List.copyOf(structure),
                    List.of(),
                    List.copyOf(tracks),
                    frame,
                    List.copyOf(foci),
                    List.copyOf(idleInputs),
                    List.copyOf(legs));
        }

        /**
         * Looks over the inputs of each focus standing near a track's end rather than on it, as one out of place along the line already is. Left until
         * every track is walked, so a focus some other track ends at is reached by that one first and not taken for a loop, and so the item sources
         * of branches that do not yet feed the forge are never counted.
         */
        private void walkStrayFoci()
        {
            while (!strayFoci.isEmpty())
            {
                var stray = strayFoci.removeFirst();
                if (!visitedFoci.contains(stray.focus()))
                    resolveFocus(stray.focus(), stray.face());
            }
        }

        private BeamResolution failed()
        {
            return BeamResolution.failed(faults, tracks, frame, foci, idleInputs, legs);
        }

        /**
         * Keeps a fault unless one is already kept for its block, as a pair's middle conduit is also its track's line.
         */
        private void fault(FormationFault fault)
        {
            if (faults.size() >= MAX_FAULTS)
                return;
            if (fault.at() != null && faults.stream().anyMatch(kept -> fault.at().equals(kept.at())))
                return;
            faults.add(fault);
        }

        private BlockPos at(BlockPos origin, Direction d, int f, int r, int y)
        {
            return origin.relative(d, f).relative(d.getClockWise(), r).above(y);
        }

        private boolean is(BlockPos pos, BeamNodeKind kind)
        {
            return view.kindAt(pos) == kind;
        }

        private void require(BlockPos pos, BeamNodeKind kind, FormationError error)
        {
            if (!is(pos, kind))
                fault(FormationFault.at(error, pos, kind));
            else
                structure.add(pos);
        }

        private void requireColumn(BlockPos pos, FormationError error)
        {
            var kind = view.kindAt(pos);
            if (!frame.isColumn(kind))
            {
                // Monoliths still stand in old builds a player may take a new forge's columns from
                var misbuilt = kind == BeamNodeKind.MONOLITH ? FormationError.MONOLITH_IN_COLUMN : error;
                fault(FormationFault.at(misbuilt, pos, frame.column()));
            }
            else
                structure.add(pos);
        }

        /**
         * Checks the sideways conduit row and the pair of columns at distance f from an origin, keeping a fault for each block missing.
         */
        private void checkPair(BlockPos origin, Direction d, int f, FormationError error)
        {
            for (var r = -2; r <= 2; r++)
                require(at(origin, d, f, r, -1), BeamNodeKind.CONDUIT, error);

            for (var y = 0; y <= 2; y++)
            {
                requireColumn(at(origin, d, f, -2, y), error);
                requireColumn(at(origin, d, f, 2, y), error);
            }
        }

        /**
         * @param optional whether a track with no emitter at all is left unused, returning null, rather than failing, unless something standing
         *                 out of place near its end was plainly meant for it ({@link TrackFaults#noEmitter})
         */
        private TrackResult resolveTrack(BlockPos origin, Direction d, boolean optional)
        {
            var emitterF = -1;
            var emitterKind = BeamNodeKind.OTHER;
            for (var f = 1; f <= frame.maxTrackLength(); f++)
            {
                var base = at(origin, d, f, 0, 0);
                var baseKind = view.kindAt(base);
                // Over a conduit, the track runs on under it, and a collector there only retunes it
                var collectorAbove = is(base.above(), BeamNodeKind.COLLECTOR) && !is(base.below(), BeamNodeKind.CONDUIT);

                if (baseKind == BeamNodeKind.PILLAR || baseKind == BeamNodeKind.FOCUS)
                {
                    emitterF = f;
                    emitterKind = baseKind;
                    break;
                }
                if (collectorAbove)
                {
                    emitterF = f;
                    emitterKind = BeamNodeKind.COLLECTOR;
                    break;
                }
            }

            if (emitterF < 0)
            {
                var fault = TrackFaults.noEmitter(view, frame, origin, d, optional);
                if (fault != null)
                {
                    fault(fault);
                    brokenLeg(origin, d, fault);
                    if (fault.subject() == BeamNodeKind.FOCUS && fault.at() != null)
                        strayFoci.add(new BeamResolution.Input(fault.at(), d));
                }
                else
                {
                    idleInputs.add(new BeamResolution.Input(origin.immutable(), d));
                    var run = 0;
                    while (run < frame.maxTrackLength() && is(at(origin, d, run + 1, 0, -1), BeamNodeKind.CONDUIT))
                        run++;
                    legs.add(new BeamResolution.Leg(origin.immutable(), d, Math.max(1, run), BeamResolution.LegEnd.IDLE, null));
                }
                return null;
            }
            var pitch = frame.pitch();
            var emitterBase = at(origin, d, emitterF, 0, 0);
            if ((emitterF - 1) % pitch != 0)
            {
                var fault = TrackFaults.offSlot(view, frame, origin, d, emitterF, emitterKind,
                        emitterKind == BeamNodeKind.COLLECTOR ? emitterBase.above() : emitterBase);
                fault(fault);
                brokenLeg(origin, d, fault);
                // A focus out of place still has its inputs looked over, which stand on their own
                if (emitterKind == BeamNodeKind.FOCUS)
                    resolveFocus(emitterBase, d);
                return null;
            }

            var k = (emitterF - 1) / pitch;

            for (var i = 0; i < k; i++)
            {
                for (var f = pitch * i + 1; f <= pitch * (i + 1); f++)
                    require(at(origin, d, f, 0, -1), BeamNodeKind.CONDUIT, FormationError.CONDUIT_MISSING);
                checkPair(origin, d, pitch * (i + 1), FormationError.TOO_FEW_MONOLITH);
            }
            totalPairs += k;

            var beam = BeamComposition.EMPTY;
            Map<BlockPos, Integer> contributions = new HashMap<>();
            BlockPos emitterPos;
            BlockPos retunePos = null;
            var retuneIsMidTrack = false;

            switch (emitterKind)
            {
                case PILLAR ->
                {
                    emitterPos = emitterBase;
                    itemSources.add(emitterBase);
                    structure.add(emitterBase);
                }
                case COLLECTOR ->
                {
                    emitterPos = emitterBase.above();
                    retunePos = emitterPos;
                    structure.add(emitterPos);
                }
                default ->
                {
                    emitterPos = emitterBase;
                    structure.add(emitterBase);
                    var focus = resolveFocus(emitterBase, d);
                    beam = focus.beam();
                    contributions = new HashMap<>(focus.contributions());
                }
            }

            for (var f = 0; f < emitterF; f++)
                beamPaths.add(at(origin, d, f, 0, 0));
            if (retunePos != null)
                claimedCollectors.add(retunePos);

            // An emitting collector is itself the retuner nearest its far end, so only one nearer the endpoint takes over from it
            var retuner = findRetuner(origin, d, emitterKind == BeamNodeKind.COLLECTOR ? emitterF - 1 : emitterF + 1);
            if (retuner != null)
            {
                retunePos = retuner;
                // One over or past the emitter tunes the beam from its start, which it then leaves whole
                retuneIsMidTrack = alongTrack(origin, d, retuner) < emitterF;
                claimedCollectors.add(retuner);
                structure.add(retuner);
            }

            beam = beam.plusUnattuned(k);
            tracks.add(new BeamTrack(origin, d, k, emitterKind, emitterPos, retunePos, pitch));
            legs.add(new BeamResolution.Leg(origin.immutable(), d, emitterF, BeamResolution.LegEnd.SOUND, emitterPos.immutable()));

            if (retunePos == null)
            {
                segments.add(new BeamSegment(emitterPos, origin, beam));
                return new TrackResult(beam, contributions);
            }

            var aspect = view.collectorAspect(retunePos);
            var preRetune = beam;
            beam = beam.retune(aspect);
            contributions = new HashMap<>();
            if (!isEmpty(aspect))
                contributions.put(retunePos, beam.total());

            if (retuneIsMidTrack)
            {
                segments.add(new BeamSegment(emitterPos, retunePos, preRetune));
                segments.add(new BeamSegment(retunePos, origin, beam));
            }
            else
                segments.add(new BeamSegment(emitterPos, origin, beam));

            return new TrackResult(beam, contributions);
        }

        /**
         * The collector nearest the endpoint within the track's reach, row by row from the endpoint out, the spot over the pairs' centre first.
         */
        private BlockPos findRetuner(BlockPos origin, Direction d, int lastF)
        {
            for (var f = 1; f <= lastF; f++)
            {
                for (var y = 3; y >= -1; y--)
                {
                    for (var r : ROW_ORDER)
                    {
                        var pos = at(origin, d, f, r, y);
                        if (is(pos, BeamNodeKind.COLLECTOR) && !beamPaths.contains(pos) && !claimedCollectors.contains(pos))
                            return pos;
                    }
                }
            }
            return null;
        }

        /**
         * A leg ending on the block a fault names, as far out along the track as that block stands.
         */
        private void brokenLeg(BlockPos origin, Direction d, FormationFault fault)
        {
            var end = fault.at() != null ? fault.at() : at(origin, d, TrackFaults.endSlot(view, frame, origin, d), 0, 0);
            var length = Math.clamp(alongTrack(origin, d, end), 1, frame.maxTrackLength());
            legs.add(new BeamResolution.Leg(origin.immutable(), d, length, BeamResolution.LegEnd.BROKEN, end.immutable()));
        }

        private static int alongTrack(BlockPos origin, Direction d, BlockPos pos)
        {
            var offset = pos.subtract(origin);
            return offset.getX() * d.getStepX() + offset.getZ() * d.getStepZ();
        }

        private TrackResult resolveFocus(BlockPos focusPos, Direction d)
        {
            if (!visitedFoci.add(focusPos))
            {
                fault(FormationFault.at(FormationError.BEAM_LOOP, focusPos, BeamNodeKind.FOCUS));
                return new TrackResult(BeamComposition.EMPTY, Map.of());
            }

            // Turned away, its inputs are not where its track expects them, so they are not walked
            var facing = view.focusFacing(focusPos);
            if (facing != d.getOpposite())
            {
                fault(FormationFault.at(FormationError.INVALID_FOCUS_ORIENTATION, focusPos, BeamNodeKind.FOCUS).withTrack(d));
                return new TrackResult(BeamComposition.EMPTY, Map.of());
            }
            foci.add(new BeamResolution.Focus(focusPos.immutable(), facing));

            var beam = BeamComposition.EMPTY;
            Map<BlockPos, Integer> contributions = new HashMap<>();

            for (var face : BeamFocusBlock.getInputFaces(facing))
            {
                if (!is(focusPos.below().relative(face), BeamNodeKind.CONDUIT))
                    continue;

                var input = resolveTrack(focusPos, face, true);
                if (input == null)
                    continue;
                beam = beam.plus(input.beam());
                input.contributions().forEach((pos, amount) -> contributions.merge(pos, amount, Integer::sum));
            }
            return new TrackResult(beam, contributions);
        }

        private static boolean isEmpty(EssenceType aspect)
        {
            return aspect == null || aspect == EssenceRegistry.EMPTY;
        }
    }
}
