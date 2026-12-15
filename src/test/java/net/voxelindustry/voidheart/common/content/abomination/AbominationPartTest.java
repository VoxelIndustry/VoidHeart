package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AbominationPartTest
{
    @Test
    void values_thenTheModsOwnStandInTheirOldOrder()
    {
        var parts = Arrays.stream(AbominationPart.values()).filter(part -> part.kind() != null).toList();

        assertThat(parts).extracting(AbominationPart::kind).containsExactly(BuiltInPart.values());
        for (var part : parts)
        {
            assertThat(part.index()).isEqualTo(part.kind().ordinal());
            assertThat(part.id()).isEqualTo(Identifier.fromNamespaceAndPath("voidheart", part.kind().getSerializedName()));
            assertThat(part.research()).isEqualTo(Identifier.fromNamespaceAndPath("voidheart", part.kind().research()));
            assertThat(part.weight()).isEqualTo(part.kind().weight());
            assertThat(part.family()).isEqualTo(part.kind().family());
        }
    }

    @Test
    void codec_givenBareOrNamespacedName_thenReadsTheSamePart_andWritesTheModsOwnBare()
    {
        assertThat(AbominationPart.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("claws")).getOrThrow()).isSameAs(AbominationPart.CLAWS);
        assertThat(AbominationPart.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("voidheart:claws")).getOrThrow()).isSameAs(AbominationPart.CLAWS);
        assertThat(AbominationPart.CODEC.encodeStart(JsonOps.INSTANCE, AbominationPart.CLAWS).getOrThrow().getAsString()).isEqualTo("claws");
        assertThat(AbominationPart.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("addon:nothing")).isError()).isTrue();
    }

    @Test
    void translationKey_thenNamespacedUnderTheParts()
    {
        assertThat(AbominationPart.HORNS.translationKey()).isEqualTo("voidheart.abomination.part.horns");
        assertThat(FakeParts.CREST.translationKey()).isEqualTo("addon.abomination.part.crest");
    }

    @Test
    void partBits_givenEveryPart_thenComesBackInOrder()
    {
        var all = List.of(AbominationPart.values());

        assertThat(AbominationParts.ofBits(AbominationParts.bits(all))).isEqualTo(all);
        assertThat(AbominationParts.ofBits(AbominationParts.bits(List.of(AbominationPart.SPIT, AbominationPart.LEGS))))
                .containsExactly(AbominationPart.LEGS, AbominationPart.SPIT);
    }

    @Test
    void unlisted_givenNoWeight_thenRefused()
    {
        assertThatThrownBy(() -> AbominationPart.unlisted(Identifier.fromNamespaceAndPath("addon", "feather"), 0,
                Identifier.fromNamespaceAndPath("addon", "lore"), null, PartBehaviour.NONE, 2000)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void stats_givenAddonPart_thenTunesWhatTheRestSet()
    {
        var plain = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 0);
        var crested = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.CLAWS, FakeParts.CREST), Set.of(),
                Calling.COMPANION, 0);

        var before = AbominationStats.of(plain);
        var after = AbominationStats.of(crested);

        assertThat(after.health()).isCloseTo(before.health() * 1.5, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(after.damage()).isCloseTo(before.damage(), org.assertj.core.data.Offset.offset(1e-9));
        assertThat(after.speed()).isCloseTo(before.speed() * 0.9, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(after.armor()).isCloseTo(before.armor() + 4, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(after.knockbackResist()).isLessThanOrEqualTo(1);
    }

    @Test
    void check_givenAddonPart_thenWeighsOnTheBudget_andMustBeKnown()
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CLAWS, FakeParts.CREST), Set.of(),
                Calling.COMPANION, 0);
        var heavier = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.MAW, FakeParts.CREST), Set.of(),
                Calling.COMPANION, 0);

        assertThat(design.weight()).isEqualTo(AbominationPart.CLAWS.weight() + 2);
        assertThat(MakingRules.check(design, 1, Set.of(AbominationPart.CLAWS, FakeParts.CREST), false)).isEmpty();
        assertThat(MakingRules.check(design, 1, Set.of(AbominationPart.CLAWS), false)).containsExactly(MakingRules.Refusal.UNKNOWN_PART);
        assertThat(heavier.weight()).isGreaterThan(AbominationBalance.budget(BloodTier.MAKER));
            assertThat(MakingRules.check(heavier, 1, Set.of(AbominationPart.MAW, FakeParts.CREST), false)).contains(MakingRules.Refusal.OVER_BUDGET);
        assertThat(MakingRules.blood(design)).isEqualTo(MakingRules.blood(design.withSeed(1)));
    }
}
