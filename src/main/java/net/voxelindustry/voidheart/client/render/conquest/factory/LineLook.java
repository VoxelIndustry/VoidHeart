package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.ArmouryTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/**
 * A line as a frame shows it, whether a drum in the world works it or a research scene stages it.
 * {@code since} counts ticks from the last beat, twenty to a beat whatever pace the line keeps.
 */
record LineLook(BlockPos drum, LinePath path, List<HungBody> bodies, UnaryOperator<HungBody> before, long beats, long beatsBefore, float since, float age,
                @Nullable AbominationDesign next, ToIntFunction<BlockPos> light, Function<LinePath.Stop, @Nullable HeldArms> arming)
{
    private static final int LONG_SETTLED = 1000;

    static LineLook of(ScoreDrumTile drum, Level level, float partialTicks)
    {
        float since = (float) Math.clamp(drum.into(GameClock.exact(level.getGameTime(), partialTicks)), 0, LONG_SETTLED);
        return new LineLook(drum.getBlockPos(), drum.path(), drum.run().bodies(), drum::before, drum.run().beats(), drum.beatsBefore(), since,
                GameClock.looping(level.getGameTime(), partialTicks), drum.scores().isEmpty() ? null : drum.scores().getFirst(), pos -> LightCoordsUtil.getLightCoords(level, pos),
                stop -> level.getBlockEntity(stop.foot()) instanceof ArmouryTile armoury ? armoury.next() : null);
    }

    @Nullable HungBody at(LinePath.Stop stop)
    {
        var cell = path.cells().get(stop.cell());
        for (var body : bodies)
            if (body.at().equals(cell))
                return body;
        return null;
    }
}
