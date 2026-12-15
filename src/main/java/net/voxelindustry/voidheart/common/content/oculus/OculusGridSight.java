package net.voxelindustry.voidheart.common.content.oculus;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A table standing in a pylon's field, one of whose owners studied {@link #RESEARCH}, looks out of every pylon and lantern arced to that pylon,
 * and may lay the network's current over its land.
 */
public final class OculusGridSight
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "current_sight");

    private OculusGridSight()
    {
    }

    /**
     * @param layout  the grid's layout the network is numbered by
     * @param network the pylons of the layout the table sees through
     */
    public record Network(GridLayout layout, BitSet network)
    {
        static final Network NONE = new Network(GridLayout.EMPTY, new BitSet());

        public boolean isEmpty()
        {
            return network.isEmpty();
        }

        public List<GridLayout.Pylon> pylons()
        {
            var pylons = new ArrayList<GridLayout.Pylon>();
            network.stream().forEach(index -> pylons.add(layout.pylons().get(index)));
            return pylons;
        }
    }

    /**
     * The network the table sees through, empty when no field covers it or none of its owners knows how.
     */
    public static Network of(ServerLevel level, BlockPos table)
    {
        var grid = VoidGrid.get(level);
        var footprint = OculusTableStructure.footprint(level, table);
        if (grid == null || footprint.isEmpty() || !known(level, table))
            return Network.NONE;
        return of(grid.layout(), footprint.get());
    }

    static Network of(GridLayout layout, OculusFootprint footprint)
    {
        var blocks = new ArrayList<BlockPos>();
        for (int cellZ = 0; cellZ < footprint.depth(); cellZ++)
            for (int cellX = 0; cellX < footprint.width(); cellX++)
                if (footprint.contains(footprint.minX() + cellX, footprint.minZ() + cellZ))
                    blocks.add(new BlockPos(footprint.minX() + cellX, footprint.y(), footprint.minZ() + cellZ));
        var network = layout.network(blocks);
        return network.isEmpty() ? Network.NONE : new Network(layout, network);
    }

    private static boolean known(ServerLevel level, BlockPos table)
    {
        for (var owner : OculusTableStructure.owners(level, table))
            if (owner.isPresent() && Knowledge.hasCompleted(level.getServer(), owner.get(), RESEARCH))
                return true;
        return false;
    }
}
