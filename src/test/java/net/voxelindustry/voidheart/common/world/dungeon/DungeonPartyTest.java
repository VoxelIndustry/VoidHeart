package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DungeonPartyTest
{
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);
    private static final long SEED = 5150L;

    @Test
    void firstArrival_findsTheDungeonAsItGenerated()
    {
        assertThat(DungeonParty.fresh(30).bringsWave(FIRST)).isFalse();
    }

    @Test
    void everyNewcomerAfter_bringsAWave()
    {
        var party = DungeonParty.fresh(30).arrive(FIRST);
        assertThat(party.bringsWave(SECOND)).isTrue();
        party = party.arrive(SECOND).reinforced(18);
        assertThat(party.bringsWave(THIRD)).isTrue();
        assertThat(party.held()).isEqualTo(48);
        assertThat(party.waves()).isEqualTo(1);
    }

    @Test
    void comingBack_bringsNothing()
    {
        var party = DungeonParty.fresh(30).arrive(FIRST).arrive(SECOND).reinforced(18);
        assertThat(party.bringsWave(FIRST)).isFalse();
        assertThat(party.bringsWave(SECOND)).isFalse();
    }

    @Test
    void mostOfItDead_clearsIt()
    {
        var party = DungeonParty.fresh(10).arrive(FIRST);
        for (int i = 0; i < 7; i++)
            party = party.kill();
        assertThat(party.isCleared()).isFalse();
        assertThat(party.bringsWave(SECOND)).isTrue();

        party = party.kill();
        assertThat(party.isCleared()).isTrue();
        assertThat(party.bringsWave(SECOND)).isFalse();
    }

    @Test
    void aWave_pushesClearingBackOut()
    {
        var party = DungeonParty.fresh(10).arrive(FIRST);
        for (int i = 0; i < 7; i++)
            party = party.kill();
        party = party.arrive(SECOND).reinforced(6);
        assertThat(party.isCleared()).isFalse();
    }

    @Test
    void reinforcementsWithNoRoom_leaveTheCount()
    {
        var party = DungeonParty.fresh(10).arrive(FIRST).arrive(SECOND).reinforced(6).withdrawn(2);
        assertThat(party.held()).isEqualTo(14);
    }

    @Test
    void aCreature_bringsItsShareOnce_evenBesideTheFirstPlayer()
    {
        var creature = new UUID(1, 1);
        var party = DungeonParty.fresh(30).arrive(FIRST);
        assertThat(party.bringsShare(creature)).isTrue();
        party = party.creatureArrives(creature).reinforced(5);
        assertThat(party.bringsShare(creature)).isFalse();
        assertThat(party.held()).isEqualTo(35);
        assertThat(party.waves()).isEqualTo(1);
    }

    @Test
    void aCreature_neverCountsAsAPlayerArriving()
    {
        var party = DungeonParty.fresh(30).creatureArrives(new UUID(1, 1));
        assertThat(party.bringsWave(FIRST)).isFalse();
        assertThat(party.arrivals()).isEmpty();
    }

    @Test
    void aClearedDungeon_takesNoShare()
    {
        var party = DungeonParty.fresh(10).arrive(FIRST);
        for (int i = 0; i < 8; i++)
            party = party.kill();
        assertThat(party.bringsShare(new UUID(1, 1))).isFalse();
    }

    @Test
    void creatures_surviveTheCodec_andOldPartiesReadWithoutThem()
    {
        var party = DungeonParty.fresh(30).arrive(FIRST).creatureArrives(new UUID(1, 1)).reinforced(4);
        var encoded = DungeonParty.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, party).getOrThrow();
        assertThat(DungeonParty.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow()).isEqualTo(party);

        encoded.getAsJsonObject().remove("creatures");
        var old = DungeonParty.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow();
        assertThat(old.creatures()).isEmpty();
        assertThat(old.held()).isEqualTo(34);
    }

    @Test
    void anEmptyDungeon_isNeverClearedByNothing()
    {
        assertThat(DungeonParty.fresh(0).isCleared()).isFalse();
    }

    @Test
    void reinforcements_bringAShareOfTheBaseCount_awayFromTheEntry()
    {
        for (var size : DungeonSize.values())
        {
            var blueprint = new DungeonBlueprint(size, DungeonTheme.CATHEDRAL, 4, DungeonLayout.values()[0], SEED);
            var plan = DungeonPlan.generate(blueprint);
            int wanted = (int) Math.round(DungeonMobTable.budget(size, 4) * DungeonBalance.REINFORCEMENT_SHARE);
            var wave = plan.reinforcements(0);

            assertThat(wave.size()).as(size.name()).isBetween(wanted * 3 / 4, wanted + 6);
            int[] entry = plan.entry();
            assertThat(wave).allMatch(placement -> Math.hypot(Math.hypot(placement.x() - entry[0], placement.y() - entry[1]), placement.z() - entry[2]) >= 10);
        }
    }

    @Test
    void waves_differFromEachOther_andStayTheSame()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.FOREST, 3, DungeonLayout.values()[0], SEED);
        var plan = DungeonPlan.generate(blueprint);
        assertThat(plan.reinforcements(0)).isNotEqualTo(plan.reinforcements(1));
        assertThat(plan.reinforcements(1)).isEqualTo(DungeonPlan.generate(blueprint).reinforcements(1));
    }
}
