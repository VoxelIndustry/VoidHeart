package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LandPickTest
{
    private static final WarLand LAND = new WarLand(WorldPlan.of(WorldSpec.of(9, WorldSize.MIDDLING, Land.HIGHLAND, People.FEUDAL)));

    @Test
    void lookingStraightDownFindsWhoseEachCellIs()
    {
        for (int x = 0; x < LAND.span; x++)
            for (int z = 0; z < LAND.span; z++)
                assertThat(LandPick.at(LAND, new Vec3(x + 0.5, 200, z + 0.5), new Vec3(0, -3, 0))).as("%s %s", x, z)
                        .isEqualTo(LAND.top(x, z) > 0 || LAND.voxels.filled(x, 0, z) ? LAND.plan.owner(x, z) : WorldPlan.OUTSIDE);
    }

    @Test
    void lookingSlantwiseFindsTheFirstThingInTheWay()
    {
        for (var territory : LAND.plan.territories())
        {
            var from = new Vec3(LAND.span / 2.0, LAND.span, LAND.span * 1.6);
            var to = new Vec3(territory.x() + 0.5, LAND.top(territory.x(), territory.z()), territory.z() + 0.5);
            var way = to.subtract(from);
            int found = WorldPlan.OUTSIDE;
            for (double along = 0; along <= 1.2 && found == WorldPlan.OUTSIDE; along += 0.0002)
            {
                var at = from.add(way.scale(along));
                int x = (int) Math.floor(at.x);
                int y = (int) Math.floor(at.y);
                int z = (int) Math.floor(at.z);
                if (x >= 0 && x < LAND.span && z >= 0 && z < LAND.span && y >= 0 && y < LAND.voxels.tall && LAND.voxels.filled(x, y, z))
                    found = LAND.plan.owner(x, z);
            }
            assertThat(LandPick.at(LAND, from, way)).isEqualTo(found);
        }
    }

    @Test
    void lookingAwayFindsNone()
    {
        assertThat(LandPick.at(LAND, new Vec3(5, 90, 5), new Vec3(0, 1, 0))).isEqualTo(WorldPlan.OUTSIDE);
        assertThat(LandPick.at(LAND, new Vec3(-5, 90, 5), new Vec3(0, -1, 0))).isEqualTo(WorldPlan.OUTSIDE);
        assertThat(LandPick.at(LAND, new Vec3(-5, 3, 5), new Vec3(-1, -0.1, 0))).isEqualTo(WorldPlan.OUTSIDE);
    }
}
