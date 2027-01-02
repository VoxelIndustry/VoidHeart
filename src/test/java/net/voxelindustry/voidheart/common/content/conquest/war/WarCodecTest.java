package net.voxelindustry.voidheart.common.content.conquest.war;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WarCodecTest
{
    private static final WorldPlan PEOPLED = WorldPlan.of(WorldSpec.of(8, WorldSize.MIDDLING, Land.VERDANT, People.FEUDAL));

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static War reread(War war)
    {
        var saved = War.CODEC.encodeStart(NbtOps.INSTANCE, war).getOrThrow();
        return War.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    /** Fights on with the same squads coming in at the same seconds. */
    private static void fightOn(War war, int seconds)
    {
        var army = Army.made().stream().filter(made -> made.name().equals("combined")).findFirst().orElseThrow();
        for (int second = 0; second < seconds && war.outcome() == War.Outcome.FOUGHT; second++)
        {
            if (war.second() % 200 == 0)
            {
                int score = war.second() / 200 % army.scores().size();
                war.land(army.scores().get(score).troops(), army.scores().get(score).doctrine(), score);
            }
            war.step();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 7, 603, 1811, 4004 })
    void aWarReadBackGoesOnExactlyAsItWouldHave(int savedAt)
    {
        var war = new War(PEOPLED, 5, Army.POUR);
        fightOn(war, savedAt);

        var read = reread(war);
        assertThat(read.second()).isEqualTo(war.second());
        fightOn(war, 2500);
        fightOn(read, 2500);

        assertThat(read.chronicle()).isEqualTo(war.chronicle());
        assertThat(read.steepedShare()).isEqualTo(war.steepedShare());
        assertThat(read.essenceDrunk()).isEqualTo(war.essenceDrunk());
        assertThat(read.bodies()).isEqualTo(war.bodies());
        assertThat(read.outcome()).isEqualTo(war.outcome());
    }

    @Test
    void aWorldThatThrewAnArmyBackKeepsHalfItsSteepingAndStartsWatchful()
    {
        var war = new War(PEOPLED, 5, Army.POUR);
        fightOn(war, 4000);
        double steeped = war.steepedShare();
        war.lose();

        var past = war.past();
        var next = new War(PEOPLED, 6, Army.POUR, past);

        assertThat(war.outcome()).isEqualTo(War.Outcome.LOST);
        assertThat(past.beaten()).isOne();
        assertThat(next.steepedShare()).isBetween(steeped * 0.4, steeped * 0.6).isPositive();
        assertThat(next.alarm().ordinal()).isOne();
        assertThat(reread(next).steepedShare()).isEqualTo(next.steepedShare());
    }

    @Test
    void whatIsLeftOfThePastNeverHeals()
    {
        var war = new War(PEOPLED, 5, Army.POUR);
        fightOn(war, 4000);
        war.lose();
        var next = new War(PEOPLED, 6, Army.POUR, war.past());
        double kept = next.steepedShare();
        for (int second = 0; second < 1200; second++)
            next.step();

        assertThat(next.steepedShare()).isGreaterThanOrEqualTo(kept - 1e-9);
    }

    @Test
    void aWarWithNoPastIsTheOneItAlwaysWas()
    {
        var one = new War(PEOPLED, 5, Army.POUR);
        var other = new War(PEOPLED, 5, Army.POUR, new Past(0, List.of()));
        fightOn(one, 1500);
        fightOn(other, 1500);

        assertThat(other.chronicle()).isEqualTo(one.chronicle());
    }
}
