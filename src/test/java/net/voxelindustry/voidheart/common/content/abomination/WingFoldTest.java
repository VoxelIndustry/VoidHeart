package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WingFoldTest
{
    @Test
    void folds_givenTheDungeonsAndTheDaedalus_thenWingsStayFolded()
    {
        assertThat(WingFold.folds(Identifier.fromNamespaceAndPath("voidheart", "dungeons"))).isTrue();
        assertThat(WingFold.folds(Identifier.fromNamespaceAndPath("voidheart", "daedalus"))).isTrue();
    }

    @Test
    void folds_givenAnywhereElse_thenWingsOpen()
    {
        for (var open : new String[] { "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end", "voidheart:void_pocket" })
            assertThat(WingFold.folds(Identifier.parse(open))).as(open).isFalse();
    }

    @Test
    void refusals_givenEveryRule_thenFitBelowTheOrgansOwnBits()
    {
        // The organ sends the rules' refusals and its own in two shorts, the rules' first
        assertThat(1 << MakingRules.Refusal.values().length).isLessThanOrEqualTo(AmalgamationOrganTile.REFUSE_NO_FRAME);
        assertThat(AmalgamationOrganTile.REFUSE_NO_JAR).isLessThanOrEqualTo(1 << 31 >>> 1);
    }
}
