package net.voxelindustry.voidheart.common.content.abomination;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir.Event;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir.Moment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class AbominationMemoirTest
{
    private static final UUID MAKER = new UUID(0, 10);
    private static final UUID BODY  = new UUID(0, 1);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void remember_givenAMomentTwice_thenKeepsTheFirst()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.remember(MAKER, BODY, event(Moment.KILL, 5));
        roster.remember(MAKER, BODY, event(Moment.BRINK, 7));
        roster.remember(MAKER, BODY, event(Moment.KILL, 9));

        assertThat(roster.lifeOf(BODY)).containsExactly(event(Moment.KILL, 5), event(Moment.BRINK, 7));
    }

    @Test
    void remember_givenABodyWithNoPlace_thenKeepsNothing()
    {
        var roster = new AbominationRoster();
        roster.remember(MAKER, BODY, event(Moment.KILL, 5));
        assertThat(roster.lifeOf(BODY)).isEmpty();

        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.remember(MAKER, BODY, event(Moment.KILL, 5));
        roster.free(MAKER, FrameSize.SMALL);
        assertThat(roster.lifeOf(BODY)).isEmpty();
    }

    @Test
    void codec_givenALife_thenRoundTripsAndDropsOnlyTheUnreadable()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.remember(MAKER, BODY, new Event(Moment.NAMED, 3, Optional.of(Component.literal("Grist"))));
        roster.remember(MAKER, BODY, event(Moment.KILL, 5));
        var json = AbominationRoster.CODEC.encodeStart(JsonOps.INSTANCE, roster).getOrThrow();
        assertThat(AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().lifeOf(BODY)).isEqualTo(roster.lifeOf(BODY));

        JsonObject first = json.getAsJsonObject().getAsJsonObject("lives").getAsJsonArray(BODY.toString()).get(0).getAsJsonObject();
        first.add("moment", new JsonPrimitive("gone"));
        assertThat(AbominationRoster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().lifeOf(BODY)).containsExactly(event(Moment.KILL, 5));
    }

    @Test
    void of_givenALostCreature_thenTellsItFromItsMakingToItsDeath()
    {
        var cause = Component.literal("Grist fell");
        var told = AbominationMemoir.of(entry(cause, Optional.of(500L)));

        assertThat(told).extracting(AbominationMemoir.Told::moment).containsExactly(Moment.BORN, Moment.KILL, Moment.SLAIN);
        assertThat(told).extracting(AbominationMemoir.Told::age).containsExactly(Optional.empty(), Optional.of(200L), Optional.of(500L));
        assertThat(told.getLast().title()).isEqualTo(cause);
        assertThat(told).allMatch(moment -> moment.words().getStyle().isItalic());
    }

    @Test
    void of_givenAnAgeNeverCounted_thenTellsNoAges()
    {
        assertThat(AbominationMemoir.of(entry(Component.literal("Grist fell"), Optional.empty()))).allMatch(told -> told.age().isEmpty());
    }

    @Test
    void of_givenEachWayToBeLost_thenEndsByIt()
    {
        var name = Component.literal("Grist");
        assertEnds(AbominationDeaths.dismissed(name), Moment.DISMISSED);
        assertEnds(AbominationDeaths.jarLost(name), Moment.JAR_LOST);
        assertEnds(AbominationDeaths.gaveItsBody(name, name), Moment.SPENT);
        assertEnds(AbominationDeaths.vanished(name), Moment.VANISHED);
        assertEnds(Component.translatable("death.attack.lava", name), Moment.SLAIN);
    }

    @Test
    void telling_givenManySeeds_thenUsesEveryTelling()
    {
        for (var moment : Moment.values())
            assertThat(LongStream.range(0, 200).mapToObj(seed -> AbominationMemoir.telling(moment, seed)).collect(Collectors.toSet()))
                    .as(moment.getSerializedName()).isEqualTo(Set.of(0, 1, 2));
    }

    @Test
    void moments_givenEachTelling_thenHaveTheirText() throws IOException
    {
        var texts = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        for (var moment : Moment.values())
        {
            if (!moment.ends())
                assertThat(texts.has(moment.titleKey())).as(moment.titleKey()).isTrue();
            for (int telling = 0; telling < AbominationMemoir.TELLINGS; telling++)
                assertThat(texts.has(moment.tellingKey(telling))).as(moment.tellingKey(telling)).isTrue();
        }
    }

    private static void assertEnds(Component cause, Moment end)
    {
        var last = AbominationMemoir.of(entry(cause, Optional.of(500L))).getLast();
        assertThat(last.moment()).isEqualTo(end);
        assertThat(((TranslatableContents) last.words().getContents()).getKey()).startsWith(end.titleKey() + ".");
    }

    private static Event event(Moment moment, long at)
    {
        return new Event(moment, at, Optional.empty());
    }

    private static AbominationLegacy.Entry entry(Component cause, Optional<Long> lived)
    {
        var design = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 7);
        return new AbominationLegacy.Entry(BODY, design, Optional.of("Grist"), cause, lived, List.of(event(Moment.KILL, 200)));
    }
}
