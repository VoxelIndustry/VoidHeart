package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Essence that comes to collectors rather than being harvested from blocks: Suffering from deaths, Contravoid from spikes, Void from fissures and
 * armillaries. The source pours into the collectors attuned to it in range, nearest first.
 */
public final class CollectorDraw
{
    private CollectorDraw()
    {
    }

    /**
     * Fills the nearest collectors attuned to this essence in range first, what one has no room for goes to the next. What none takes is lost.
     *
     * @return amount the collectors took in
     */
    public static int emit(ServerLevel level, BlockPos source, int range, EssenceType type, int amount)
    {
        if (amount <= 0)
            return 0;

        var collectors = new ArrayList<RavenousCollectorTile>();
        RelayNetwork.forEachTileInRange(level, source, range, tile ->
        {
            if (tile instanceof RavenousCollectorTile collector && collector.storage().type() == type && collector.storage().spaceLeft() > 0)
                collectors.add(collector);
        });
        if (collectors.isEmpty())
            return 0;

        var center = Vec3.atCenterOf(source);
        collectors.sort(Comparator.comparingDouble(collector -> Vec3.atCenterOf(collector.getBlockPos()).distanceToSqr(center)));

        var given = 0;
        for (var collector : collectors)
        {
            if (given >= amount)
                break;
            given += collector.draw(type, amount - given, source);
        }
        return given;
    }
}
