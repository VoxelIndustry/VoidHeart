package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The rails as they lie in a level. */
record LevelRails(Level level) implements LinePath.Rails
{
    @Override
    public LinePath.@Nullable Length at(BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof StationBlock station)
            return station.length(state, pos);
        if (!state.hasProperty(HookRailBlock.RUN))
            return null;
        var run = state.getValue(HookRailBlock.RUN);
        return new LinePath.Length(run.one, run.other, null, null);
    }

    @Override
    public boolean isLoaded(BlockPos pos)
    {
        return level.isLoaded(pos);
    }
}
