package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AbominationRosterTest
{
    private static final UUID MAKER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID BODY  = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BODY2 = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void keep_givenOneBodyPerSize_thenEachSizeHoldsItsOwn()
    {
        var roster = new AbominationRoster();

        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.keep(MAKER, FrameSize.MEDIUM, BODY2);

        assertThat(roster.keptBy(MAKER, FrameSize.SMALL)).contains(BODY);
        assertThat(roster.keptBy(MAKER, FrameSize.MEDIUM)).contains(BODY2);
        assertThat(roster.keptBy(MAKER, FrameSize.LARGE)).isEmpty();
        assertThat(roster.keptBy(OTHER, FrameSize.SMALL)).isEmpty();
        assertThat(roster.isDirty()).isTrue();
    }

    @Test
    void release_givenTheBodyHoldingThePlace_thenFreesIt()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);

        roster.release(MAKER, FrameSize.SMALL, BODY);

        assertThat(roster.keptBy(MAKER, FrameSize.SMALL)).isEmpty();
        assertThat(roster.placesOf(MAKER)).isEmpty();
    }

    @Test
    void release_givenAnOlderBody_thenLeavesTheNewOne()
    {
        // A body lost and then replaced must not free its successor's place when its own removal comes through late
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY2);

        roster.release(MAKER, FrameSize.SMALL, BODY);

        assertThat(roster.keptBy(MAKER, FrameSize.SMALL)).contains(BODY2);
    }

    @Test
    void free_givenAnyHolder_thenFreesAndTellsWhetherAnythingWasKept()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.LARGE, BODY);

        assertThat(roster.free(MAKER, FrameSize.LARGE)).isTrue();
        assertThat(roster.free(MAKER, FrameSize.LARGE)).isFalse();
        assertThat(roster.free(OTHER, FrameSize.SMALL)).isFalse();
    }

    @Test
    void codec_givenKeptBodies_thenRoundTrips()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.keep(MAKER, FrameSize.LARGE, BODY2);
        roster.keep(OTHER, FrameSize.MEDIUM, BODY);

        var json = AbominationRoster.CODEC.encodeStart(JsonOps.INSTANCE, roster).getOrThrow();
        var back = AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(back.placesOf(MAKER)).isEqualTo(Map.of(FrameSize.SMALL, BODY, FrameSize.LARGE, BODY2));
        assertThat(back.placesOf(OTHER)).isEqualTo(Map.of(FrameSize.MEDIUM, BODY));
        // A loaded roster can still change
        back.keep(OTHER, FrameSize.SMALL, BODY2);
        assertThat(back.keptBy(OTHER, FrameSize.SMALL)).contains(BODY2);
    }

    @Test
    void sight_givenTheKeptBody_thenRemembersItUntilItsPlaceFrees()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);

        roster.sight(MAKER, FrameSize.SMALL, BODY, loose(3));
        roster.sight(MAKER, FrameSize.SMALL, BODY2, loose(1));

        assertThat(roster.lastSeen(BODY)).contains(loose(3));
        assertThat(roster.lastSeen(BODY2)).isEmpty();
        roster.release(MAKER, FrameSize.SMALL, BODY);
        assertThat(roster.lastSeen(BODY)).isEmpty();
    }

    @Test
    void keep_givenANewBodyInAPlace_thenForgetsTheOldOnesSighting()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.LARGE, BODY);
        roster.sight(MAKER, FrameSize.LARGE, BODY, loose(0));

        roster.keep(MAKER, FrameSize.LARGE, BODY2);

        assertThat(roster.lastSeen(BODY)).isEmpty();
    }

    @Test
    void free_givenASightedBody_thenForgetsItsSighting()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.MEDIUM, BODY);
        roster.sight(MAKER, FrameSize.MEDIUM, BODY, loose(2));

        roster.free(MAKER, FrameSize.MEDIUM);

        assertThat(roster.lastSeen(BODY)).isEmpty();
    }

    @Test
    void codec_givenSightings_thenRoundTripsThem()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.sight(MAKER, FrameSize.SMALL, BODY, loose(2));

        var json = AbominationRoster.CODEC.encodeStart(JsonOps.INSTANCE, roster).getOrThrow();
        var back = AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(back.lastSeen(BODY)).contains(loose(2));
    }

    @Test
    void codec_givenARosterSavedBeforeSightings_thenLoadsItsPlacesWithNone()
    {
        var json = JsonParser.parseString("{\"kept\":{\"" + MAKER + "\":{\"small\":\"" + BODY + "\"}}}");

        var back = AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(back.keptBy(MAKER, FrameSize.SMALL)).contains(BODY);
        assertThat(back.lastSeen(BODY)).isEmpty();
    }

    private static AbominationRoster.Sighting loose(int wound)
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 7L);
        var overworld = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));
        return new AbominationRoster.Sighting(design, false, overworld, new BlockPos(4, 64, -9), wound, Optional.of(OTHER), Optional.of("Grist"));
    }
}
