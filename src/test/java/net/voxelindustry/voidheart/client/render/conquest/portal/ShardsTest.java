package net.voxelindustry.voidheart.client.render.conquest.portal;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ShardsTest
{
    @Test
    void coverTheWholeSurfaceUntilTheyFall()
    {
        var shards = new Shards(4, 5, 12);
        double covered = 0;
        for (var shard : shards.all)
        {
            float[][] corners = shard.corners();
            covered += ((corners[1][0] - corners[0][0]) * (corners[2][1] - corners[0][1]) - (corners[2][0] - corners[0][0]) * (corners[1][1] - corners[0][1])) / 2;
            for (var corner : corners)
            {
                var at = shard.at(0).transformPosition(new Vector3f(corner[0], corner[1], 0));
                assertThat(at.x).isBetween(-2.001F, 2.001F);
                assertThat(at.y).isBetween(-0.001F, 5.001F);
                assertThat(at.z).isCloseTo(0, within(1.0E-5F));
            }
        }
        assertThat(covered).isCloseTo(20, within(0.01));
    }

    @Test
    void allHaveFallenByTheEnd()
    {
        for (var shard : new Shards(8, 8, 3).all)
            assertThat(shard.at(DoorLook.FALLS).getTranslation(new Vector3f()).y).isLessThan(-0.5F);
    }
}
