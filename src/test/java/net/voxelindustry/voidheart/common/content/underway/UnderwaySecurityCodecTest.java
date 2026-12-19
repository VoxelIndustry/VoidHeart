package net.voxelindustry.voidheart.common.content.underway;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UnderwaySecurityCodecTest
{
    private static final String SAVED = """
            {"sections": [
              {"x": 3, "z": -2, "section": 1, "cell": true, "charge": 4200, "wake": 2, "alarm": 150, "destroyed": [5, 1], "stripped": [5, 7]},
              {"x": 3, "z": -2, "section": 0, "cell": false, "charge": 0, "wake": 1, "alarm": 0, "destroyed": [],
               "party": {"arrivals": [[0, 0, 0, 1], [0, 0, 0, 2]], "waves": 1, "owed": [91], "stood": [90]}},
              {"x": 0, "z": 0, "section": 9, "cell": true, "charge": 10, "wake": 0, "alarm": 0, "destroyed": []}
            ]}""";

    @Test
    void aSectionSavedMidAlarmComesBackAlarmedAndPowered()
    {
        var loaded = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(SAVED)).getOrThrow();
        var again = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, UnderwaySecurity.CODEC.encodeStart(JsonOps.INSTANCE, loaded).getOrThrow()).getOrThrow();

        for (var security : new UnderwaySecurity[] { loaded, again })
        {
            var living = new UnderwaySecurity.Key(3, -2, UnderwaySection.LIVING);
            assertThat(security.hasCell(living)).isTrue();
            assertThat(security.charge(living)).isEqualTo(4200);
            assertThat(security.isAlarmed(living)).as("the alarm that sounded when it was saved, which is what holds its doors").isTrue();
            assertThat(security.wrecks(living)).containsExactly(1, 5);
            assertThat(security.isStripped(living, 5)).isTrue();
            assertThat(security.isStripped(living, 1)).isFalse();
            assertThat(security.isStripped(living, 7)).as("only a wreck can have been stripped").isFalse();

            var entry = new UnderwaySecurity.Key(3, -2, UnderwaySection.ENTRY);
            assertThat(security.hasCell(entry)).isFalse();
            assertThat(security.isAlarmed(entry)).isFalse();
            assertThat(security.wrecks(entry)).isEmpty();
            var party = security.party(entry);
            assertThat(party.arrivals()).hasSize(2);
            assertThat(party.waves()).isEqualTo(1);
            assertThat(party.owed()).containsExactly(91);
            assertThat(party.stood()).containsExactly(90);
            assertThat(security.party(living)).as("a section saved before parties").isEqualTo(UnderwayParty.NONE);
        }
        assertThat(UnderwaySecurity.CODEC.encodeStart(JsonOps.INSTANCE, again).getOrThrow().getAsJsonObject().getAsJsonArray("sections"))
                .as("a section that names no level of a fort is dropped").hasSize(2);
    }

    @Test
    void aCellsHabitStaysWithItInTheCabinet()
    {
        var state = new SectionState();
        state.insert(500, net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.STILL);
        assertThat(state.cellHabit()).isEqualTo(net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.STILL);
        state.remove();
        assertThat(state.cellHabit()).isEqualTo(net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.NONE);

        var saved = """
                {"sections": [{"x": 1, "z": 1, "section": 1, "cell": true, "charge": 90, "cell_habit": "searing", "wake": 2, "alarm": 0, "destroyed": []}]}""";
        var loaded = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(saved)).getOrThrow();
        var again = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, UnderwaySecurity.CODEC.encodeStart(JsonOps.INSTANCE, loaded).getOrThrow()).getOrThrow();
        assertThat(again.cellHabit(new UnderwaySecurity.Key(1, 1, UnderwaySection.LIVING)))
                .isEqualTo(net.voxelindustry.voidheart.common.content.crystal.CrystalHabit.SEARING);
    }

    @Test
    void aBlownBoardStaysBlownOverASave()
    {
        var saved = """
                {"sections": [{"x": 1, "z": 1, "section": 2, "cell": true, "charge": 9000, "wake": 2, "alarm": 0, "destroyed": [], "blown": 120}]}""";
        var loaded = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(saved)).getOrThrow();
        var again = UnderwaySecurity.CODEC.parse(JsonOps.INSTANCE, UnderwaySecurity.CODEC.encodeStart(JsonOps.INSTANCE, loaded).getOrThrow()).getOrThrow();
        var rail = new UnderwaySecurity.Key(1, 1, UnderwaySection.RAIL);
        assertThat(loaded.isBlown(rail)).isTrue();
        assertThat(again.isBlown(rail)).isTrue();
        assertThat(again.charge(rail)).isEqualTo(9000);
        var resaved = UnderwaySecurity.CODEC.encodeStart(JsonOps.INSTANCE, again).getOrThrow().getAsJsonObject().getAsJsonArray("sections").get(0).getAsJsonObject();
        assertThat(resaved.get("blown").getAsInt()).as("how long the board stays blown, kept through two saves").isEqualTo(120);
    }
}
