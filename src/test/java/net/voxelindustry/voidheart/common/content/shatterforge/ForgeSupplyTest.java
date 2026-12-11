package net.voxelindustry.voidheart.common.content.shatterforge;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ForgeSupplyTest
{
    @Test
    void eachTrack_isPaidByItsOwnNetwork()
    {
        var taken = ForgeSupply.plan(List.of(new ForgeSupply.Need(1500, List.of(0)), new ForgeSupply.Need(1500, List.of(1))), new int[]{8000, 8000});
        assertThat(taken).isNotNull();
        assertThat(taken[0]).containsExactly(1500, 0);
        assertThat(taken[1]).containsExactly(0, 1500);
    }

    @Test
    void aTrack_neverDrawsFromANetworkItCannotReach()
    {
        assertThat(ForgeSupply.plan(List.of(new ForgeSupply.Need(1500, List.of(0)), new ForgeSupply.Need(1500, List.of(1))), new int[]{8000, 0}))
                .isNull();
    }

    @Test
    void anUncontestedTrack_takesFromItsNearestSupplyFirst()
    {
        var taken = ForgeSupply.plan(List.of(new ForgeSupply.Need(1000, List.of(2, 0, 1))), new int[]{5000, 5000, 600});
        assertThat(taken).isNotNull();
        assertThat(taken[0]).containsExactly(400, 0, 600);
    }

    @Test
    void aSharedSupply_goesToTheTrackThatHasNoOther()
    {
        // The first track would take the shared supply nearest-first and leave the second with nothing
        var needs = List.of(new ForgeSupply.Need(1000, List.of(0, 1)), new ForgeSupply.Need(1000, List.of(0)));
        var taken = ForgeSupply.plan(needs, new int[]{1000, 1000});
        assertThat(taken).isNotNull();
        assertThat(taken[0]).containsExactly(0, 1000);
        assertThat(taken[1]).containsExactly(1000, 0);
    }

    @Test
    void severalSmallSupplies_addUp()
    {
        var taken = ForgeSupply.plan(List.of(new ForgeSupply.Need(900, List.of(0, 1, 2))), new int[]{300, 300, 300});
        assertThat(taken).isNotNull();
        assertThat(taken[0]).containsExactly(300, 300, 300);
    }

    @Test
    void tooLittleInAll_paysNothing()
    {
        var needs = List.of(new ForgeSupply.Need(1000, List.of(0, 1)), new ForgeSupply.Need(1000, List.of(0, 1)));
        assertThat(ForgeSupply.plan(needs, new int[]{800, 1100})).isNull();
    }

    @Test
    void nothingLacking_takesNothing()
    {
        assertThat(ForgeSupply.plan(List.of(), new int[]{100})).isNotNull();
        var taken = ForgeSupply.plan(List.of(new ForgeSupply.Need(0, List.of(0))), new int[]{100});
        assertThat(taken).isNotNull();
        assertThat(taken[0]).containsExactly(0);
    }
}
