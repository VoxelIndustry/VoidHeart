package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;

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
 * @param frame                  how the forge's tracks are built
 * @param error                  first formation error encountered, empty if the graph is valid
 * @param tracks                 every track walked, those walked before an error included
 */
public record BeamResolution(BeamComposition result,
                             List<BeamSegment> segments,
                             Map<BlockPos, Integer> collectorContributions,
                             List<BlockPos> itemSources,
                             int totalPairs,
                             List<BlockPos> structureBlocks,
                             Optional<FormationError> error,
                             List<BeamTrack> tracks,
                             ForgeFrame frame)
{
    public static BeamResolution failed(FormationError error, List<BeamTrack> tracks, ForgeFrame frame)
    {
        return new BeamResolution(BeamComposition.EMPTY, List.of(), Map.of(), List.of(), 0, List.of(), Optional.of(error), List.copyOf(tracks), frame);
    }

    public boolean isValid()
    {
        return error.isEmpty();
    }
}
