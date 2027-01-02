package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.Holds;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;
import net.voxelindustry.voidheart.common.content.conquest.war.WarBalance;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WagedTest
{
    private static final UUID OWNER = new UUID(1, 2), MATE = new UUID(3, 4);

    private static List<Troop> squad;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        EssenceRegistry.bootstrap();
        squad = Collections.nCopies(8, ReviewArmy.mixed().scores().getFirst().bodies().getFirst());
    }

    private static Waged waged()
    {
        return new Waged(3, new Adrift.Drifting(7, WorldSpec.of(42, WorldSize.SMALL, Land.FROZEN, People.WILDS), Past.NONE),
                gate(0, 16, OWNER), 5).of(OWNER);
    }

    private static Waged.Gate gate(int x, int blocks, UUID by)
    {
        return new Waged.Gate(core(x), blocks, 7, Optional.of(by), false);
    }

    private static GlobalPos core(int x)
    {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 0, 0));
    }

    private static Waged reread(Waged waged)
    {
        return Waged.CODEC.parse(JsonOps.INSTANCE, Waged.CODEC.encodeStart(JsonOps.INSTANCE, waged).getOrThrow()).getOrThrow();
    }

    @Test
    void arrive_givenSquadsOfOtherNames_thenTheWarKnowsThemApart()
    {
        var waged = waged();
        waged.arrive(squad, Doctrine.PLAIN, "Ash Choir", Optional.of(OWNER));
        waged.arrive(squad, Doctrine.PLAIN, "", Optional.of(OWNER));
        waged.arrive(squad, Doctrine.PLAIN, "Ash Choir", Optional.of(OWNER));

        assertThat(waged.names()).containsExactly("Ash Choir", "");
        assertThat(waged.war().chronicle()).extracting(line -> line.score()).containsExactly(0, 1, 0);
        assertThat(reread(waged).names()).isEqualTo(waged.names());
    }

    @Test
    void wars_givenASaveWithOneWarAPlayer_thenItIsReadAsTheirOnly()
    {
        var saved = new JsonObject();
        var wars = new JsonObject();
        var owner = "00000000-0000-0001-0000-000000000002";
        var waged = waged();
        waged.deepen(core(0), true);
        wars.add(owner, Waged.CODEC.encodeStart(JsonOps.INSTANCE, waged).getOrThrow());
        saved.add("wars", wars);
        saved.addProperty("last", 3);

        var read = Wars.CODEC.encodeStart(JsonOps.INSTANCE, Wars.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow().getAsJsonObject();

        var theirs = read.getAsJsonObject("wars").getAsJsonArray(owner);
        assertThat(theirs).hasSize(1);
        assertThat(Waged.CODEC.parse(JsonOps.INSTANCE, theirs.get(0)).getOrThrow().deep()).isTrue();
        assertThat(Wars.CODEC.parse(JsonOps.INSTANCE, read).isSuccess()).as("as it is saved now").isTrue();
    }

    @Test
    void read_givenASaveOfOnePortal_thenItIsItsOnlyGate()
    {
        var saved = Waged.CODEC.encodeStart(JsonOps.INSTANCE, waged()).getOrThrow().getAsJsonObject();
        var gate = saved.getAsJsonArray("gate").get(0).getAsJsonObject();
        gate.remove("by");
        gate.remove("deep");
        saved.add("gate", gate);
        saved.remove("hold");
        saved.remove("garrison");

        var read = Waged.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(read.gates()).containsExactly(new Waged.Gate(core(0), 16, 7, Optional.empty(), false));
        assertThat(read.hold()).isEqualTo(Holds.NONE);
        assertThat(read.number()).isEqualTo(7);
    }

    @Test
    void join_givenAMatesPortal_thenTheyShareOneStoreAndPourTogether()
    {
        var waged = waged();
        int room = waged.store().room();
        double pours = waged.pours();
        waged.join(gate(9, 32, MATE));

        assertThat(waged.through(core(9))).isTrue();
        assertThat(waged.through(MATE)).isTrue();
        assertThat(waged.number()).isEqualTo(7);
        assertThat(waged.store().room()).isEqualTo(3 * room);
        assertThat(waged.pours()).isEqualTo(pours + GateBalance.pour(32));
        assertThat(reread(waged).gates()).isEqualTo(waged.gates());

        waged.store().take(true, Integer.MAX_VALUE);
        waged.part(core(0));
        assertThat(waged.through()).as("the other still stands").isTrue();
        assertThat(waged.through(core(0))).isFalse();
        assertThat(waged.store().room()).isEqualTo(2 * room);
        assertThat(waged.store().held(true)).as("what it holds past that is kept").isEqualTo(3 * room);
        assertThat(waged.store().space(true)).isZero();
    }

    @Test
    void deepen_givenOneOfTwoPortals_thenOnlyWhatItPassesIsDrunkTwiceAsFast()
    {
        var waged = waged();
        waged.join(gate(9, 32, MATE));
        waged.deepen(core(9), true);

        assertThat(waged.deep()).isTrue();
        assertThat(waged.pours()).isEqualTo(GateBalance.pour(16) + GateBalance.pour(32) * WarBalance.DEEP);
        waged.deepen(core(9), false);
        assertThat(waged.deep()).isFalse();
    }

    @Test
    void slayers_givenSquadsOfTwoPlayers_thenOnlyThoseWhoFoughtItsChampion()
    {
        var waged = waged();
        assertThat(waged.slayers()).as("nobody's squads fought it").containsExactly(OWNER);
        waged.arrive(squad, Doctrine.PLAIN, "", Optional.of(MATE));
        assertThat(waged.names()).hasSize(1);
        fightChampionAtLanding(waged);
        assertThat(waged.slayers()).containsExactly(MATE);

        waged.arrive(squad, Doctrine.PLAIN, "", Optional.of(OWNER));
        assertThat(waged.names()).as("alike, but another's").hasSize(2);
        assertThat(waged.slayers()).as("which came too late for it").containsExactly(MATE);
        assertThat(reread(waged).of(OWNER).slayers()).containsExactly(MATE);
    }

    private static void fightChampionAtLanding(Waged waged)
    {
        assertThat(waged.war().sendOutChampion(true)).isTrue();
        for (int second = 0; second < 3000 && waged.war().championFoes().isEmpty() && waged.fought(); second++)
            waged.run(1);
        assertThat(waged.war().championFoes()).isNotEmpty();
    }

    @Test
    void account_givenAWarStillFought_thenNoneUntilItIsOver()
    {
        var waged = waged();
        waged.arrive(squad, Doctrine.PLAIN, "", Optional.empty());
        waged.run(4000);
        if (waged.fought())
        {
            assertThat(waged.account()).isEmpty();
            waged.war().lose();
        }

        assertThat(waged.account()).isPresent();
        assertThat(reread(waged).account()).isEqualTo(waged.account());
        assertThat(WarSight.of(waged.war(), waged.names(), waged.account()).account()).isEqualTo(waged.account());
    }
}
