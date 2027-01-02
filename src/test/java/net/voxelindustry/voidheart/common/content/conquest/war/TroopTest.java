package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationStats;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TroopTest
{
    @Test
    void of_givenADesign_thenItFightsWithItsOwnNumbers()
    {
        var design = Army.medium(FrameForm.EARTH, AbominationPart.CLAWS, AbominationPart.SPINES);
        var stats = AbominationStats.of(design);

        var troop = Troop.of(design);

        assertThat(troop.health()).isEqualTo(stats.health());
        assertThat(troop.blow()).isEqualTo(stats.damage());
        assertThat(troop.spines()).isEqualTo(stats.spinesShare());
        assertThat(troop.taken(Harm.MAGIC)).isEqualTo(stats.magicTaken());
    }

    @Test
    void of_givenParts_thenTheTraitsTheyGive()
    {
        assertThat(Troop.of(Army.medium(FrameForm.FLESH, AbominationPart.HOOKED_LEGS)).traits()).contains(Trait.CLIMBS, Trait.BURNS_EASILY);
        assertThat(Troop.of(Army.medium(FrameForm.FLESH, AbominationPart.HORNS)).traits()).contains(Trait.CHARGES, Trait.RAMS);
        assertThat(Troop.of(Army.medium(FrameForm.WRAITH)).traits()).containsExactly(Trait.PHASES);
        assertThat(Troop.of(Army.medium(FrameForm.METAL)).traits()).contains(Trait.SINKS, Trait.MENDS_ONLY_AT_LANDING);
        assertThat(Troop.of(Army.medium(FrameForm.METAL, AbominationPart.FINS)).traits()).contains(Trait.SWIMS).doesNotContain(Trait.SINKS);
    }

    @Test
    void of_givenAWeapon_thenItsBlowIsAddedAndItsPaceKept()
    {
        var bare = Troop.of(Army.upright(FrameForm.FLESH));
        var armed = Troop.of(Army.upright(FrameForm.FLESH), Army.SWORD);

        assertThat(armed.blow()).isEqualTo(bare.blow() + Army.SWORD.addedBlow());
        assertThat(armed.interval()).isEqualTo(Army.SWORD.secondsBetweenBlows());
        assertThat(armed.taken(Harm.PHYSICAL)).isEqualTo(bare.taken(Harm.PHYSICAL) * WarBalance.SHIELDED);
        assertThat(armed.taken(Harm.FIRE)).isEqualTo(bare.taken(Harm.FIRE));
        assertThat(armed.shoots()).isFalse();
    }

    @Test
    void of_givenABow_thenItShootsUnlessItSpits()
    {
        var archer = Troop.of(Army.upright(FrameForm.FLESH), Army.BOW);

        assertThat(archer.shoots()).isTrue();
        assertThat(archer.reachesFliers()).isTrue();
        assertThat(archer.has(Trait.SPITS)).isFalse();
        assertThat(Troop.of(Army.upright(FrameForm.FLESH, AbominationPart.SPIT), Army.BOW)).isEqualTo(Troop.of(Army.upright(FrameForm.FLESH, AbominationPart.SPIT)));
    }

    @Test
    void passesWalls_givenAWayOverOrThrough_thenTrue()
    {
        assertThat(Troop.of(Army.medium(FrameForm.FLESH, AbominationPart.WINGS)).passesWalls()).isTrue();
        assertThat(Troop.of(Army.medium(FrameForm.FLESH, AbominationPart.HOOKED_LEGS)).passesWalls()).isTrue();
        assertThat(Troop.of(Army.medium(FrameForm.WRAITH)).passesWalls()).isTrue();
        assertThat(Troop.of(Army.medium(FrameForm.EARTH, AbominationPart.HORNS)).passesWalls()).isFalse();
    }
}
