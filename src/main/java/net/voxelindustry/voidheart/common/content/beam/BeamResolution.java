package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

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
                             List<Input> idleInputs)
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

    public static BeamResolution failed(List<FormationFault> faults, List<BeamTrack> tracks, ForgeFrame frame, List<Focus> foci, List<Input> idleInputs)
    {
        return new BeamResolution(BeamComposition.EMPTY, List.of(), Map.of(), List.of(), 0, List.of(), List.copyOf(faults), List.copyOf(tracks), frame,
                List.copyOf(foci), List.copyOf(idleInputs));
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
