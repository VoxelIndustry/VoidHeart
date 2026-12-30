package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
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

        assertThat(back.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.SMALL, BODY, RosterPlace.LARGE, BODY2));
        assertThat(back.placesOf(OTHER)).isEqualTo(Map.of(RosterPlace.MEDIUM, BODY));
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

    @Test
    void claim_givenMediumGuardiansAndAWatch_thenFillsTheWatchThenTheMediumPlace()
    {
        var roster = new AbominationRoster();

        assertThat(claim(roster, Calling.GUARDIAN, 2, body(1))).contains(RosterPlace.WATCH_1);
        assertThat(claim(roster, Calling.GUARDIAN, 2, body(2))).contains(RosterPlace.WATCH_2);
        assertThat(claim(roster, Calling.GUARDIAN, 2, body(3))).contains(RosterPlace.MEDIUM);
        assertThat(claim(roster, Calling.GUARDIAN, 2, body(4))).isEmpty();
        assertThat(claim(roster, Calling.GUARDIAN, 4, body(4))).contains(RosterPlace.WATCH_3);
        assertThat(roster.placesOf(MAKER)).hasSize(4);
    }

    @Test
    void claim_givenNoWatch_thenKeepsOneOfASize()
    {
        var roster = new AbominationRoster();

        assertThat(claim(roster, Calling.GUARDIAN, 0, body(1))).contains(RosterPlace.MEDIUM);
        assertThat(claim(roster, Calling.GUARDIAN, 0, body(2))).isEmpty();
        assertThat(roster.keptBy(MAKER, FrameSize.MEDIUM)).contains(body(1));
    }

    @Test
    void placeFor_givenAnotherCallingOrSize_thenNeverTheWatch()
    {
        var roster = new AbominationRoster();

        for (var calling : List.of(Calling.COMPANION, Calling.LABOURER, Calling.MOUNT))
            assertThat(roster.placeFor(MAKER, FrameSize.MEDIUM, calling, watch(4))).contains(RosterPlace.MEDIUM);
        assertThat(roster.placeFor(MAKER, FrameSize.LARGE, Calling.GUARDIAN, watch(4))).contains(RosterPlace.LARGE);
        assertThat(roster.placeFor(MAKER, FrameSize.SMALL, Calling.GUARDIAN, watch(4))).contains(RosterPlace.SMALL);
        roster.keep(MAKER, FrameSize.LARGE, BODY);
        assertThat(roster.placeFor(MAKER, FrameSize.LARGE, Calling.GUARDIAN, watch(4))).isEmpty();
    }

    @Test
    void claim_givenAGuardianMadeBeforeTheWatch_thenItMovesThereForACompanion()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.MEDIUM, BODY);
        roster.sight(MAKER, FrameSize.MEDIUM, BODY, medium(Calling.GUARDIAN));

        assertThat(claim(roster, Calling.COMPANION, 0, BODY2)).isEmpty();
        assertThat(claim(roster, Calling.COMPANION, 2, BODY2)).contains(RosterPlace.MEDIUM);

        assertThat(roster.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.MEDIUM, BODY2, RosterPlace.WATCH_1, BODY));
        assertThat(roster.lastSeen(BODY)).isPresent();
    }

    @Test
    void claim_givenAGuardianInTheDepths_thenItKeepsTheMediumPlaceUntilSeenOutOfThem()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.MEDIUM, BODY);
        var home = medium(Calling.GUARDIAN);
        for (var depth : TravelAnchorRules.DEPTHS)
        {
            roster.sight(MAKER, FrameSize.MEDIUM, BODY, new AbominationRoster.Sighting(home.design(), false, depth, BlockPos.ZERO, 0, Optional.empty(), Optional.empty(), Optional.empty()));
            assertThat(claim(roster, Calling.LABOURER, 4, BODY2)).as(depth.toString()).isEmpty();
            assertThat(roster.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.MEDIUM, BODY));
        }

        roster.sight(MAKER, FrameSize.MEDIUM, BODY, home);
        assertThat(claim(roster, Calling.LABOURER, 4, BODY2)).contains(RosterPlace.MEDIUM);
    }

    @Test
    void claim_givenACompanionInTheMediumPlace_thenItStays()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.MEDIUM, BODY);
        roster.sight(MAKER, FrameSize.MEDIUM, BODY, medium(Calling.COMPANION));

        assertThat(claim(roster, Calling.LABOURER, 4, BODY2)).isEmpty();
        assertThat(roster.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.MEDIUM, BODY));
    }

    @Test
    void watch_givenItsBodies_thenEachIsSeenNamedAndFreedByItself()
    {
        var roster = new AbominationRoster();
        claim(roster, Calling.GUARDIAN, 2, BODY);
        claim(roster, Calling.GUARDIAN, 2, BODY2);
        roster.sight(MAKER, FrameSize.MEDIUM, BODY, medium(Calling.GUARDIAN));
        roster.sight(MAKER, FrameSize.MEDIUM, BODY2, medium(Calling.GUARDIAN));

        assertThat(roster.rename(MAKER, RosterPlace.WATCH_2, "Sill")).contains(BODY2);
        assertThat(roster.givenName(BODY)).isEmpty();
        var json = AbominationRoster.CODEC.encodeStart(JsonOps.INSTANCE, roster).getOrThrow();
        var back = AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(back.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.WATCH_1, BODY, RosterPlace.WATCH_2, BODY2));

        back.release(MAKER, FrameSize.MEDIUM, BODY);
        assertThat(back.placesOf(MAKER)).isEqualTo(Map.of(RosterPlace.WATCH_2, BODY2));
        assertThat(back.dismiss(MAKER, RosterPlace.WATCH_2)).contains(BODY2);
        assertThat(back.doomed(BODY2)).isTrue();
        assertThat(back.doomed(BODY)).isFalse();
    }

    @Test
    void claim_givenASecondLargePlace_thenAnyCallingTakesItOnceTheFirstIsHeld()
    {
        var roster = new AbominationRoster();
        var open = EnumSet.copyOf(watch(4));
        open.add(RosterPlace.LARGE_2);

        assertThat(roster.claim(MAKER, FrameSize.LARGE, Calling.MOUNT, open, body(1))).contains(RosterPlace.LARGE);
        assertThat(roster.claim(MAKER, FrameSize.LARGE, Calling.COMPANION, open, body(2))).contains(RosterPlace.LARGE_2);
        assertThat(roster.claim(MAKER, FrameSize.LARGE, Calling.GUARDIAN, open, body(3))).isEmpty();
        assertThat(roster.claim(MAKER, FrameSize.SMALL, Calling.GUARDIAN, open, body(4))).contains(RosterPlace.SMALL);

        roster.release(MAKER, FrameSize.LARGE, body(1));
        assertThat(roster.placeOf(MAKER, body(2))).contains(RosterPlace.LARGE_2);
        assertThat(roster.claim(MAKER, FrameSize.LARGE, Calling.GUARDIAN, open, body(3))).contains(RosterPlace.LARGE);
    }

    /** The places every maker has and this many of the watch. */
    private static Set<RosterPlace> watch(int places)
    {
        var open = EnumSet.of(RosterPlace.SMALL, RosterPlace.MEDIUM, RosterPlace.LARGE);
        Arrays.stream(RosterPlace.values()).filter(RosterPlace::watch).limit(places).forEach(open::add);
        return open;
    }

    private static UUID body(int id)
    {
        return new UUID(1, id);
    }

    private static Optional<RosterPlace> claim(AbominationRoster roster, Calling calling, int watch, UUID body)
    {
        return roster.claim(MAKER, FrameSize.MEDIUM, calling, watch(watch), body);
    }

    private static AbominationRoster.Sighting medium(Calling calling)
    {
        var design = new AbominationDesign(FrameSize.MEDIUM, FrameForm.EARTH, BloodTier.QUICKENED, List.of(), Set.of(), calling, 7L);
        var overworld = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));
        return new AbominationRoster.Sighting(design, false, overworld, BlockPos.ZERO, 0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static AbominationRoster.Sighting loose(int wound)
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 7L);
        var overworld = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));
        return new AbominationRoster.Sighting(design, false, overworld, new BlockPos(4, 64, -9), wound, Optional.of(OTHER), Optional.of("Grist"), Optional.of(1200L));
    }
}
