package net.voxelindustry.voidheart.common.content.theatre;

import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Act;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Blow;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UnderstudyRepertoireTest
{
    @Test
    void aBlankDummy_onlySlaps_upClose()
    {
        assertThat(UnderstudyRepertoire.known(0)).isEmpty();
        assertThat(UnderstudyRepertoire.playable(0, 2)).containsExactly(Act.SLAP);
        assertThat(UnderstudyRepertoire.playable(0, 6)).isEmpty();
        assertThat(UnderstudyRepertoire.keepsDistance(0)).isFalse();
    }

    @Test
    void eachKindOfBlow_teachesItsAct_once()
    {
        int known = UnderstudyRepertoire.learn(0, Blow.SWORD);
        assertThat(UnderstudyRepertoire.known(known)).containsExactly(Act.SWORD);
        assertThat(UnderstudyRepertoire.learn(known, Blow.SWORD)).isEqualTo(known);
        assertThat(UnderstudyRepertoire.learn(known, Blow.OTHER)).isEqualTo(known);
        known = UnderstudyRepertoire.learn(known, Blow.SPEAR);
        assertThat(UnderstudyRepertoire.learn(known, Blow.TRIDENT)).isEqualTo(known);
        known = UnderstudyRepertoire.learn(UnderstudyRepertoire.learn(UnderstudyRepertoire.learn(known, Blow.AXE), Blow.ARROW), Blow.MACE);
        assertThat(UnderstudyRepertoire.known(known)).containsExactly(Act.SWORD, Act.AXE, Act.BOW, Act.TRIDENT, Act.MACE);
    }

    @Test
    void aLearnedAct_takesTheSlapsPlace()
    {
        int sword = UnderstudyRepertoire.learn(0, Blow.SWORD);
        assertThat(UnderstudyRepertoire.playable(sword, 2)).containsExactly(Act.SWORD);
        // Knowing only the bow, it still slaps whoever comes too close to shoot
        int bow = UnderstudyRepertoire.learn(0, Blow.ARROW);
        assertThat(UnderstudyRepertoire.playable(bow, 2)).containsExactly(Act.SLAP);
        assertThat(UnderstudyRepertoire.playable(bow, 10)).containsExactly(Act.BOW);
        assertThat(UnderstudyRepertoire.keepsDistance(bow)).isTrue();
        assertThat(UnderstudyRepertoire.keepsDistance(UnderstudyRepertoire.learn(bow, Blow.MACE))).isFalse();
    }

    @Test
    void aWideRepertoire_coversEveryRange()
    {
        int all = 0;
        for (var blow : Blow.values())
            all = UnderstudyRepertoire.learn(all, blow);
        for (double distance = 0; distance <= 16; distance += 0.5)
            assertThat(UnderstudyRepertoire.playable(all, distance)).as("acts at %s", distance).isNotEmpty();
        assertThat(UnderstudyRepertoire.playable(all, 4)).containsExactlyInAnyOrder(Act.TRIDENT, Act.MACE);
    }

    @Test
    void inTheLight_itFlourishes_thenRecoversInHalfTheTime()
    {
        assertThat(UnderstudyRepertoire.strikeAt(Act.AXE, true)).isEqualTo(UnderstudyRepertoire.FLOURISH_TICKS + Act.AXE.windup / 2);
        assertThat(UnderstudyRepertoire.strikeAt(Act.AXE, false)).isEqualTo(Act.AXE.windup);
        assertThat(UnderstudyRepertoire.recovery(Act.MACE, true)).isEqualTo(Act.MACE.recovery / 2);
        // Over a whole cycle the light makes it quicker for every act
        for (var act : Act.values())
            assertThat(UnderstudyRepertoire.length(act, true) + UnderstudyRepertoire.recovery(act, true))
                    .as(act.name()).isLessThan(UnderstudyRepertoire.length(act, false) + UnderstudyRepertoire.recovery(act, false));
    }

    @Test
    void itsSwing_reachesBeforeIt_notBehind()
    {
        assertThat(UnderstudyRepertoire.inFront(0, 2, 0)).isTrue();
        assertThat(UnderstudyRepertoire.inFront(1.5, 1.5, 0)).isTrue();
        assertThat(UnderstudyRepertoire.inFront(2, 0, 0)).isFalse();
        assertThat(UnderstudyRepertoire.inFront(0, -2, 0)).isFalse();
        assertThat(UnderstudyRepertoire.inFront(-2, 0, 90)).isTrue();
    }

    @Test
    void theSlam_fadesToHalf_atItsEdge()
    {
        assertThat(UnderstudyRepertoire.slamDamage(0)).isEqualTo(Act.MACE.damage);
        assertThat(UnderstudyRepertoire.slamDamage(UnderstudyRepertoire.MACE_RADIUS)).isEqualTo(Act.MACE.damage / 2);
        assertThat(UnderstudyRepertoire.slamDamage(UnderstudyRepertoire.MACE_RADIUS + 0.1)).isZero();
    }

    @Test
    void acts_encodeAndDecode()
    {
        assertThat(UnderstudyRepertoire.decode(0)).isNull();
        for (var act : Act.values())
            assertThat(UnderstudyRepertoire.decode(UnderstudyRepertoire.encode(act))).isEqualTo(act);
    }
}
