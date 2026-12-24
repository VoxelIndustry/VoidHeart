package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AbominationDesignTest
{
    /** Every subset of the values, each in their order. */
    private static <E> List<List<E>> subsets(E[] values)
    {
        var subsets = new ArrayList<List<E>>();
        for (int mask = 0; mask < 1 << values.length; mask++)
        {
            var subset = new ArrayList<E>();
            for (int i = 0; i < values.length; i++)
                if ((mask & 1 << i) != 0)
                    subset.add(values[i]);
            subsets.add(subset);
        }
        return subsets;
    }

    @Test
    void pack_givenEveryDesign_thenUnpacksToTheSame()
    {
        var partSets = new ArrayList<List<AbominationPart>>();
        partSets.add(List.of());
        partSets.add(List.of(AbominationPart.values()));
        for (var part : AbominationPart.values())
            partSets.add(List.of(part));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (var blood : BloodTier.values())
                    for (var calling : Calling.values())
                        for (var parts : partSets)
                            for (var stops : subsets(OrganStop.values()))
                            {
                                var design = new AbominationDesign(size, form, blood, parts, Set.copyOf(stops), calling, 1234L);
                                assertThat(AbominationDesign.unpack(design.pack(), design.partBits(), 1234L)).isEqualTo(design);
                            }
    }

    @Test
    void pack_givenEverySetOfParts_thenUnpacksToTheSame()
    {
        for (var parts : subsets(AbominationPart.values()))
        {
            var design = new AbominationDesign(FrameSize.LARGE, FrameForm.EARTH, BloodTier.QUICKENED, parts, Set.of(OrganStop.VIGIL), Calling.MOUNT, 99L);
            assertThat(AbominationDesign.unpack(design.pack(), design.partBits(), 99L).parts()).isEqualTo(parts);
        }
    }

    @Test
    void shape_givenAnUprightBody_thenKeptPackedAndSavedApartFromTheRest()
    {
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (var calling : Calling.values())
                {
                    var beast = new AbominationDesign(size, form, BloodTier.ICHOR, List.of(AbominationPart.CLAWS), Set.of(OrganStop.VIGIL), calling, 99L);
                    var upright = beast.withShape(BodyShape.BIPED);

                    assertThat(beast.biped()).isFalse();
                    assertThat(upright.pack()).isNotEqualTo(beast.pack());
                    assertThat(AbominationDesign.unpack(upright.pack(), upright.partBits(), 99L)).isEqualTo(upright);
                    var json = AbominationDesign.CODEC.encodeStart(JsonOps.INSTANCE, upright).getOrThrow();
                    assertThat(AbominationDesign.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(upright);
                }
    }

    @Test
    void codec_givenFullDesign_thenRoundTrips()
    {
        var design = new AbominationDesign(FrameSize.MEDIUM, FrameForm.METAL, BloodTier.QUICKENED, List.of(AbominationPart.MAW, AbominationPart.LEGS),
                Set.of(OrganStop.VIGIL, OrganStop.BULK), Calling.COMPANION, -987654321L);

        var json = AbominationDesign.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow();
        var back = AbominationDesign.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(back).isEqualTo(design);
        // Parts keep the order they were set in
        assertThat(back.parts()).containsExactly(AbominationPart.MAW, AbominationPart.LEGS);
    }

    @Test
    void codec_givenOnlyTheFrameAndBlood_thenFillsTheRest()
    {
        var json = com.google.gson.JsonParser.parseString("{\"size\":\"small\",\"form\":\"earth\",\"blood\":\"maker\"}");

        var design = AbominationDesign.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(design).isEqualTo(new AbominationDesign(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 0));
    }

    @Test
    void new_givenRepeatedPart_thenKeepsItOnce()
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER,
                List.of(AbominationPart.CLAWS, AbominationPart.CLAWS, AbominationPart.LEGS), Set.of(), Calling.COMPANION, 0);

        assertThat(design.parts()).containsExactly(AbominationPart.CLAWS, AbominationPart.LEGS);
        assertThat(design.weight()).isEqualTo(AbominationPart.CLAWS.weight() + AbominationPart.LEGS.weight());
    }

    @Test
    void equals_givenStopsInAnotherSetType_thenStillEqual()
    {
        var a = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), EnumSet.of(OrganStop.HASTE, OrganStop.BULK),
                Calling.COMPANION, 0);
        var b = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(OrganStop.BULK, OrganStop.HASTE),
                Calling.COMPANION, 0);

        assertThat(a).isEqualTo(b);
        assertThat(a.pack()).isEqualTo(b.pack());
    }

    @Test
    void withSeed_givenNewSeed_thenOnlyTheSeedChanges()
    {
        var design = new AbominationDesign(FrameSize.LARGE, FrameForm.EARTH, BloodTier.ICHOR, List.of(AbominationPart.MAW), Set.of(OrganStop.FEROCITY),
                Calling.COMPANION, 1);

        var reseeded = design.withSeed(2);

        assertThat(reseeded.seed()).isEqualTo(2);
        assertThat(reseeded.withSeed(1)).isEqualTo(design);
    }

    @Test
    void unpack_givenBitsPastAnEnumsEnd_thenClampsToItsLast()
    {
        // Three sizes in two bits leave one value unused, which a stray packet must not turn into a crash
        var design = AbominationDesign.unpack(3, 0, 0);

        assertThat(design.size()).isEqualTo(FrameSize.LARGE);
    }

    @Test
    void pack_givenEveryPartAndStop_thenUnpacksTheSame()
    {
        var design = new AbominationDesign(FrameSize.LARGE, FrameForm.METAL, BloodTier.ICHOR, List.of(AbominationPart.values()),
                java.util.EnumSet.allOf(OrganStop.class), Calling.MOUNT, 77);

        var back = AbominationDesign.unpack(design.pack(), design.partBits(), 77);

        assertThat(back.parts()).containsExactlyInAnyOrder(AbominationPart.values());
        assertThat(back.stops()).isEqualTo(design.stops());
        assertThat(back.calling()).isEqualTo(Calling.MOUNT);
        assertThat(back.size()).isEqualTo(FrameSize.LARGE);
        assertThat(back.form()).isEqualTo(FrameForm.METAL);
        assertThat(back.blood()).isEqualTo(BloodTier.ICHOR);
    }
}
