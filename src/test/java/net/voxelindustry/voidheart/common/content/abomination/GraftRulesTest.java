package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GraftRulesTest
{
    private static final Genome MEATY = Genome.pure(Allele.ROOT, Allele.RUNNER, Allele.CARRION, Allele.NOTHING, Allele.HUNGRY, Allele.YIELDS, Allele.FIXED);
    private static final Genome HEAVY = Genome.pure(Allele.CANOPY, Allele.SPORE, Allele.CARRION, Allele.ESSENCE, Allele.HUNGRY, Allele.PARASITIC, Allele.FIXED);

    private static AbominationDesign grafted(FrameForm form, Genome strain)
    {
        return new AbominationDesign(FrameSize.MEDIUM, form, BloodTier.QUICKENED, List.of(AbominationPart.GRAFT), Set.of(), Calling.COMPANION, 3, strain);
    }

    @Test
    void earthTakesAnyStrain_fleshOnlyMeatyOnes_metalNone()
    {
        assertThat(GraftRules.fits(BuiltInForm.EARTH, WildStock.PLAIN)).isTrue();
        assertThat(GraftRules.fits(BuiltInForm.EARTH, HEAVY)).isTrue();
        assertThat(GraftRules.fits(BuiltInForm.FLESH, MEATY)).isTrue();
        assertThat(GraftRules.fits(BuiltInForm.FLESH, WildStock.PLAIN)).isFalse();
        assertThat(GraftRules.fits(BuiltInForm.FLESH, MEATY.with(net.voxelindustry.voidheart.common.content.glebe.Locus.TEMPER, Allele.SNARING, true)
                .with(net.voxelindustry.voidheart.common.content.glebe.Locus.TEMPER, Allele.SNARING, false))).isFalse();
        assertThat(GraftRules.fits(BuiltInForm.METAL, MEATY)).isFalse();
        assertThat(GraftRules.fits(null, MEATY)).isFalse();
    }

    @Test
    void aHeavyStrainWeighsOneMoreOnTheBudget()
    {
        assertThat(HEAVY.weight()).isGreaterThan(GraftRules.HEAVY_STRAIN);
        assertThat(grafted(FrameForm.EARTH, WildStock.PLAIN).weight()).isEqualTo(1);
        assertThat(grafted(FrameForm.EARTH, HEAVY).weight()).isEqualTo(2);
    }

    @Test
    void theOrganRefusesAStrainTheFormWontTake()
    {
        var known = Set.of(AbominationPart.values());
        assertThat(MakingRules.check(grafted(FrameForm.EARTH, WildStock.PLAIN), 3, known, false)).doesNotContain(MakingRules.Refusal.UNFIT_GRAFT);
        assertThat(MakingRules.check(grafted(FrameForm.FLESH, WildStock.PLAIN), 3, known, false)).contains(MakingRules.Refusal.UNFIT_GRAFT);
        assertThat(MakingRules.check(grafted(FrameForm.METAL, MEATY), 3, known, false)).contains(MakingRules.Refusal.UNFIT_GRAFT);
    }

    @Test
    void theGraftIsSavedAndSentWithTheDesign()
    {
        var design = grafted(FrameForm.EARTH, HEAVY);
        var saved = AbominationDesign.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow();
        assertThat(AbominationDesign.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(design);

        var sent = AbominationDesign.unpack(design.pack(), design.partBits(), design.seed(), design.graftBits());
        assertThat(sent.graft()).isEqualTo(HEAVY);

        var bare = new AbominationDesign(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 0, HEAVY);
        assertThat(bare.graft()).as("a strain with no graft part").isNull();
        assertThat(bare.graftBits()).isZero();
    }
}
