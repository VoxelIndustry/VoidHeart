package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AbominationLegacyTest
{
    private static final UUID MAKER = new UUID(0, 10);
    private static final UUID OTHER = new UUID(0, 11);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void record_givenSeveralLosses_thenListsEachMakersNewestFirst()
    {
        var legacy = new AbominationLegacy();
        legacy.record(MAKER, lost(1));
        legacy.record(MAKER, lost(2));
        legacy.record(OTHER, lost(3));

        assertThat(legacy.of(MAKER)).containsExactly(lost(2), lost(1));
        assertThat(legacy.of(OTHER)).containsExactly(lost(3));
        assertThat(legacy.isDirty()).isTrue();
    }

    @Test
    void record_givenTheSameBodyLostAgain_thenListsItOnce()
    {
        var legacy = new AbominationLegacy();
        legacy.record(MAKER, lost(1));
        legacy.record(MAKER, lost(2));
        legacy.record(MAKER, lost(1));

        assertThat(legacy.of(MAKER)).containsExactly(lost(1), lost(2));
    }

    @Test
    void record_givenMoreThanAreRemembered_thenForgetsTheOldest()
    {
        var legacy = new AbominationLegacy();
        for (int body = 0; body <= AbominationLegacy.REMEMBERED; body++)
            legacy.record(MAKER, lost(body));

        assertThat(legacy.of(MAKER)).hasSize(AbominationLegacy.REMEMBERED).doesNotContain(lost(0)).startsWith(lost(AbominationLegacy.REMEMBERED));
    }

    @Test
    void forget_givenABodyGrownBack_thenTakesItOffTheList()
    {
        var legacy = new AbominationLegacy();
        legacy.record(MAKER, lost(1));
        legacy.record(MAKER, lost(2));

        legacy.forget(MAKER, new UUID(0, 1));

        assertThat(legacy.of(MAKER)).containsExactly(lost(2));
    }

    @Test
    void codec_givenLosses_thenRoundTripsAndDropsOnlyTheUnreadable()
    {
        var legacy = new AbominationLegacy();
        legacy.record(MAKER, lost(1));
        legacy.record(MAKER, lost(2));
        var json = AbominationLegacy.CODEC.encodeStart(JsonOps.INSTANCE, legacy).getOrThrow();
        assertThat(AbominationLegacy.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().of(MAKER)).containsExactly(lost(2), lost(1));

        JsonObject newest = json.getAsJsonObject().getAsJsonObject("lost").getAsJsonArray(MAKER.toString()).get(0).getAsJsonObject();
        newest.getAsJsonObject("design").add("form", new JsonPrimitive("gone:form"));
        assertThat(AbominationLegacy.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().of(MAKER)).containsExactly(lost(1));
    }

    @Test
    void lifespan_givenTicks_thenTellsTheTwoLargestUnits()
    {
        long minute = 20 * 60;
        assertSpan(minute - 1, "moment");
        assertSpan(minute * 59, "minutes", 59L);
        assertSpan(minute * (3 * 60 + 12), "hours", 3L, 12L);
        assertSpan(minute * 60 * 51, "days", 2L, 3L);
    }

    private static void assertSpan(long ticks, String unit, Object... values)
    {
        var contents = (TranslatableContents) AbominationLegacy.lifespan(ticks).getContents();
        assertThat(contents.getKey()).isEqualTo("voidheart.organ.legacy.span." + unit);
        assertThat(contents.getArgs()).containsExactly(values);
    }

    private static AbominationLegacy.Entry lost(int body)
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of(OrganStop.HASTE), Calling.COMPANION, body);
        return new AbominationLegacy.Entry(new UUID(0, body), design, Optional.of("Grist"), Component.literal("Grist fell"), Optional.of(500L),
                List.of(new AbominationMemoir.Event(AbominationMemoir.Moment.KILL, 200, Optional.of(Component.literal("Zombie")))));
    }
}
