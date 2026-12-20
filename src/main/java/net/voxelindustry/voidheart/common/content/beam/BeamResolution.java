package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Result of resolving the beam graph feeding a Shatter Forge.
 *
 * @param result                 composition of the single beam entering the forge
 * @param segments               every visible beam run, for client rendering
 * @param collectorContributions per collector position, the amount of its aspect it contributes to {@code result}
 * @param itemSources            positions of the pillars holding the ingredients, one per track ending at a pillar
 * @param totalPairs             pairs on every track of the graph, the forge's own pair excluded
 * @param structureBlocks        conduits, monoliths, foci and collectors that should light up while crafting
 * @param faults                 every formation fault met and where, in the order the walk met them, empty if the graph is valid
 * @param tracks                 every track walked whose end stands on its slot, those with faults included
 * @param frame                  how the forge's tracks are built
 * @param foci                   every focus walked that faces its track
 * @param idleInputs             the focus inputs with a conduit under them that nothing ends, left unused
 * @param legs                   every stretch of track the walk went along and how each ended, a focus's after the inputs it leads to
 */
public record BeamResolution(BeamComposition result,
                             List<BeamSegment> segments,
                             Map<BlockPos, Integer> collectorContributions,
                             List<BlockPos> itemSources,
                             int totalPairs,
                             List<BlockPos> structureBlocks,
                             List<FormationFault> faults,
                             List<BeamTrack> tracks,
                             ForgeFrame frame,
                             List<Focus> foci,
                             List<Input> idleInputs,
                             List<Leg> legs)
{
    /**
     * @param output the face its beam leaves by, toward what it feeds
     */
    public record Focus(BlockPos pos, Direction output)
    {
    }

    /**
     * @param face the face of the focus the input track leaves by
     */
    public record Input(BlockPos focus, Direction face)
    {
    }

    /**
     * How a leg of the walk ended.
     */
    public enum LegEnd
    {
        /** On what ends it, standing on its slot. */
        SOUND,
        /** On a fault: something out of place, or the empty slot of a track nothing ends. */
        BROKEN,
        /** A focus input running out with nothing at its end, left unused. */
        IDLE
    }

    /**
     * A stretch of track the walk went along, from the forge or a focus out to what ends it.
     *
     * @param length how far out the walk went, in blocks from the origin
     * @param at     what it ended at: its emitter when sound, the block at fault when broken, null when idle
     */
    public record Leg(BlockPos origin, Direction direction, int length, LegEnd end, @Nullable BlockPos at)
    {
    }

    public static BeamResolution failed(List<FormationFault> faults, List<BeamTrack> tracks, ForgeFrame frame, List<Focus> foci, List<Input> idleInputs,
                                        List<Leg> legs)
    {
        return new BeamResolution(BeamComposition.EMPTY, List.of(), Map.of(), List.of(), 0, List.of(), List.copyOf(faults), List.copyOf(tracks), frame,
                List.copyOf(foci), List.copyOf(idleInputs), List.copyOf(legs));
    }

    /**
     * @return the first fault the walk met
     */
    public Optional<FormationFault> fault()
    {
        return faults.isEmpty() ? Optional.empty() : Optional.of(faults.getFirst());
    }

    public Optional<FormationError> error()
    {
        return fault().map(FormationFault::error);
    }

    public boolean isValid()
    {
        return faults.isEmpty();
    }
}
