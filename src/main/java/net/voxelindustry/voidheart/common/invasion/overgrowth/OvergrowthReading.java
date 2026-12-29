package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * How an overgrowth fares at a moment, for a pace run to write down.
 *
 * @param kinds    whole ones, which make its stage
 * @param taken    every kind it has, plants included, in the order it took them
 * @param spread   how far its Verdure has come, in blocks
 * @param suitors  how many are out
 * @param runners  how many are on their way, rooted ones left out
 */
public record OvergrowthReading(OvergrowthStage stage, int kinds, List<String> taken, float spread, int suitors, int pods, int changelings, int espaliers,
                                boolean nuncio, int runners, int daughters)
{
    /** The nearest Monstrance's, or null with none in the level. */
    public static @Nullable OvergrowthReading of(ServerLevel level, BlockPos near)
    {
        var state = OvergrowthState.get(level);
        var overgrowth = state.nearestOpen(near);
        if (overgrowth == null)
            return null;
        int daughters = (int) state.overgrowths.stream().filter(any -> any.daughter != null && any.daughter.mother.equals(overgrowth.spot)).count();
        var over = new AABB(overgrowth.spot).inflate(OvergrowthStage.EDEN.reach + SuitorRules.PAST);
        return new OvergrowthReading(overgrowth.tally.stage(), overgrowth.tally.kinds(), overgrowth.tally.taken().stream().map(KindTally.Kind::id).toList(), overgrowth.spread,
                (int) overgrowth.out.stream().filter(suitor -> !suitor.isRemoved()).count(), Suitors.pods(level, overgrowth).size(), Suitors.changelings(level, overgrowth),
                level.getEntitiesOfClass(Espalier.class, over).size(), overgrowth.nuncio != null && overgrowth.nuncio.isAlive(),
                (int) overgrowth.runners.stream().filter(runner -> runner.rooted == null).count(), daughters);
    }
}
