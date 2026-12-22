package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class SapTemperTest
{
    @Test
    void sapKeepsEveryTemperButAnInertOne()
    {
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var kept = SapTemper.of(Genome.pure(CREEPER, RUNNER, DARK, SAP, temper, YIELDS, FIXED));
            if (temper == INERT)
                assertThat(kept).isNull();
            else
                assertThat(kept).isNotNull().extracting(SapTemper::name).isEqualTo(temper.name());
        }
        assertThat(SapTemper.values()).hasSize(Allele.of(Locus.TEMPER).size() - 1);
    }

    @Test
    void nothingButTheTemperTellsSapsApart()
    {
        assertThat(SapTemper.of(Genome.pure(CREEPER, RUNNER, DARK, SAP, THORNED, YIELDS, FIXED)))
                .isEqualTo(SapTemper.of(Genome.pure(CARPET, SESSILE, LIGHT, SAP, THORNED, HOLDS, DRIFTING)));
    }
}
