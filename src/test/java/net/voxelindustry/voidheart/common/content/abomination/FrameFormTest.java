package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScores;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FrameFormTest
{
    private static final Offset<Double> CLOSE = Offset.offset(1e-9);

    @Test
    void values_thenTheModsOwnStandInTheirOldOrder()
    {
        assertThat(List.of(FrameForm.values()).subList(0, 3)).containsExactly(FrameForm.FLESH, FrameForm.EARTH, FrameForm.METAL);
        for (var kind : BuiltInForm.values())
        {
            var form = FrameForm.valueOf(kind.name());
            assertThat(form.kind()).isEqualTo(kind);
            assertThat(form.index()).isEqualTo(kind.ordinal());
            assertThat(form.id()).isEqualTo(Identifier.fromNamespaceAndPath("voidheart", kind.getSerializedName()));
            assertThat(form.getSerializedName()).isEqualTo(kind.getSerializedName());
            assertThat(form.translationKey()).isEqualTo("voidheart.abomination.form." + kind.getSerializedName());
            assertThat(OrganScores.get(form.score())).as("the score of " + form).isNotNull();
        }
    }

    @Test
    void codec_givenBareOrNamespacedName_thenReadsTheSameForm()
    {
        assertThat(FrameForm.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("earth")).getOrThrow()).isSameAs(FrameForm.EARTH);
        assertThat(FrameForm.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("voidheart:metal")).getOrThrow()).isSameAs(FrameForm.METAL);
        assertThat(FrameForm.CODEC.encodeStart(JsonOps.INSTANCE, FrameForm.FLESH).getOrThrow().getAsString()).isEqualTo("flesh");
        assertThat(FrameForm.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("addon:nothing")).isError()).isTrue();
    }

    @Test
    void addonForm_thenNamedAndSkinnedInItsOwnNamespace()
    {
        assertThat(FakeParts.CORAL.getSerializedName()).isEqualTo("addon:coral");
        assertThat(FakeParts.CORAL.translationKey()).isEqualTo("addon.abomination.form.coral");
        assertThat(FakeParts.CORAL.texture("coral.png")).isEqualTo(Identifier.fromNamespaceAndPath("addon", "textures/entity/abomination/coral.png"));
    }

    @Test
    void pack_givenEveryForm_thenComesBack()
    {
        for (var form : FrameForm.values())
            for (var size : FrameSize.values())
            {
                var design = new AbominationDesign(size, form, BloodTier.ICHOR, List.of(AbominationPart.CLAWS), Set.of(OrganStop.values()), Calling.MOUNT, 5);
                assertThat(AbominationDesign.unpack(design.pack(), design.partBits(), 5)).isEqualTo(design);
            }
    }

    @Test
    void stats_givenAddonForm_thenBendsTheFramesNumbersByItsOwn()
    {
        var plain = AbominationStats.of(new AbominationDesign(FrameSize.MEDIUM, FrameForm.METAL, BloodTier.QUICKENED, List.of(), Set.of(), Calling.COMPANION, 0));
        var coral = AbominationStats.of(new AbominationDesign(FrameSize.MEDIUM, FakeParts.CORAL, BloodTier.QUICKENED, List.of(), Set.of(), Calling.COMPANION, 0));
        double frameHealth = plain.health() / AbominationBalance.METAL_HEALTH;

        assertThat(coral.health()).isCloseTo(frameHealth * 1.5, CLOSE);
        assertThat(coral.regen()).isCloseTo(0.002, CLOSE);
        assertThat(coral.fireTaken()).isCloseTo(0.25, CLOSE);
        assertThat(coral.physicalTaken()).isCloseTo(0.9, CLOSE);
        assertThat(coral.armor()).isCloseTo(plain.armor() - AbominationBalance.METAL_ARMOR + 3, CLOSE);
        assertThat(coral.speed()).isCloseTo(plain.speed() / AbominationBalance.METAL_SPEED * 0.8, CLOSE);
    }

    @Test
    void hymn_givenFormWithNoScore_thenPlaysTheSeededHymn()
    {
        for (int tick = 0; tick < 400; tick++)
            assertThat(OrganHymn.at(tick, 400, 9, 3, FakeParts.CORAL)).isEqualTo(OrganHymn.at(tick, 400, 9, 3));
    }
}
