package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FarChainTest
{
    private static final FarChain.Ground HILLS = (x, z) -> z < -16 ? 6 : 0;

    @Test
    void eachRunsFromItsFrameToTheLandItGrips()
    {
        for (int chain = 0; chain < FarChain.CHAINS; chain++)
            for (int second = 21; second < HaulBalance.SECONDS; second += 7)
            {
                var path = FarChain.path(chain, second, FarFold.of(second), 2, 5, HILLS);
                assertThat(path.getFirst()).isEqualTo(FarChain.from(chain, 2, 5));
                assertThat(path.getLast().length()).as("chain %d at %d", chain, second).isGreaterThan(20);
                assertThat(path).allSatisfy(at -> assertThat(at.z).isNegative());
            }
    }

    @Test
    void thrownItGoesFartherOutEverySecondAndOverTheHills()
    {
        for (int chain = 0; chain < FarChain.CHAINS; chain++)
        {
            float last = 0;
            for (double second = 0.5; second <= 10; second += 0.5)
            {
                var path = FarChain.path(chain, second, FarFold.of(second), 2, 5, HILLS);
                float out = path.getLast().distance(path.getFirst());
                assertThat(out).isGreaterThanOrEqualTo(last);
                assertThat(path).allSatisfy(at -> assertThat(at.y).isGreaterThanOrEqualTo(Math.min(FarChain.from(0, 2, 5).y, HILLS.height(at.x, at.z)) - 3.5F));
                last = out;
            }
            assertThat(last).isGreaterThan(30);
        }
    }

    @Test
    void leftWithNothingItsEndHangsFromTheFrame()
    {
        for (int chain = 0; chain < FarChain.CHAINS; chain++)
        {
            var path = FarChain.path(chain, HaulBalance.SECONDS + 10, FarFold.of(HaulBalance.SECONDS + 10), 2, 5, HILLS);
            assertThat(path.getFirst().y - path.getLast().y).isBetween(2F, 2.5F);
            assertThat(path.getLast().y).isPositive();
            assertThat(Math.abs(path.getLast().x)).isLessThan(2);
        }
    }
}
