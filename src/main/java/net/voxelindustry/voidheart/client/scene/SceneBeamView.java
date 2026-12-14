package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.beam.BeamFocusBlock;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.BeamWorldView;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeBlock;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A scene's finished structure as the beam's rules see a world. A collector's aspect lives in its block entity in a level, so the scene names it.
 */
public final class SceneBeamView implements BeamWorldView
{
    private final Map<BlockPos, BlockState>  blocks = new HashMap<>();
    private final Map<BlockPos, EssenceType> aspects;
    private final List<BlockPos>             collectors;

    SceneBeamView(List<Scene.Place> finished, Map<BlockPos, EssenceType> aspects)
    {
        finished.forEach(place -> blocks.put(place.pos(), place.state()));
        this.aspects = Map.copyOf(aspects);
        // Asked for on every frame the scene's beam shows
        this.collectors = List.copyOf(aspects.keySet());
    }

    /** The collectors the scene attuned, which lend their colour to the beam. */
    public List<BlockPos> collectors()
    {
        return collectors;
    }

    @Override
    public BeamNodeKind kindAt(BlockPos pos)
    {
        var state = blocks.get(pos);
        if (state == null)
            return BeamNodeKind.OTHER;
        if (state.is(VoidHeartBlocks.VOID_CONDUIT))
            return BeamNodeKind.CONDUIT;
        if (state.is(VoidHeartBlocks.VOID_MONOLITH))
            return BeamNodeKind.MONOLITH;
        if (state.is(VoidHeartBlocks.VOID_PILLAR))
            return BeamNodeKind.PILLAR;
        if (state.getBlock() instanceof ShatterForgeBlock)
            return BeamNodeKind.FORGE;
        if (state.is(VoidHeartBlocks.BEAM_FOCUS))
            return BeamNodeKind.FOCUS;
        if (state.is(VoidHeartBlocks.RAVENOUS_COLLECTOR))
            return BeamNodeKind.COLLECTOR;
        return BeamNodeKind.OTHER;
    }

    @Override
    public EssenceType collectorAspect(BlockPos pos)
    {
        return aspects.getOrDefault(pos, EssenceRegistry.EMPTY);
    }

    @Override
    public Direction focusFacing(BlockPos pos)
    {
        var state = blocks.get(pos);
        return state != null && state.is(VoidHeartBlocks.BEAM_FOCUS) ? BeamFocusBlock.getOutputFace(state) : Direction.NORTH;
    }

    @Override
    public Direction.Axis forgeAxis(BlockPos pos)
    {
        return blocks.get(pos).getValue(BlockStateProperties.HORIZONTAL_AXIS);
    }

    @Override
    public ForgeFrame forgeFrame(BlockPos pos)
    {
        return blocks.get(pos).getBlock() instanceof ShatterForgeBlock forge ? forge.tier().frame() : ForgeFrame.GRAVEN;
    }
}
