package net.voxelindustry.voidheart.common.content.conquest.world;

import java.util.List;

/** Its x and z are the cell its squads stand round, which is always one of its own. */
public record Territory(int index, int x, int z, int cells, Ground ground, Site site, boolean rim, List<Integer> neighbours)
{
    public int frontage()
    {
        return Math.min(ground.frontage, site.frontage);
    }
}
