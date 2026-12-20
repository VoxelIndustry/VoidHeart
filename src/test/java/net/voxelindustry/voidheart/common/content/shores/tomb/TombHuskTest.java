package net.voxelindustry.voidheart.common.content.shores.tomb;

import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class TombHuskTest
{
    /** A room seven across from x 0 to 6 and z 0 to 6, its floor at y -1 and its walls round it, open from y 0 to 4. */
    private static final VeilStep.Stone ROOM = (x, y, z) -> y < 0 || y > 4 || x < 0 || x > 6 || z < 0 || z > 6;

    @Test
    void everyHuskCarriesARuneItsStaffCanCast()
    {
        var seen = new HashSet<String>();
        for (long seed = 0; seed < 400; seed++)
        {
            var rune = TombRunes.of(seed);
            var cast = RuneEffects.resolve(rune, RuneCarrier.STAFF);
            assertThat(cast).as("seed %d", seed).isNotNull();
            assertThat(RuneGrammar.reads(rune, RuneCarrier.STAFF)).isTrue();
            assertThat(TombRunes.ELEMENTS).contains(cast.element());
            assertThat(TombRunes.FORMS).contains(cast.form());
            seen.add(cast.element() + " " + cast.form());
        }
        // Every element turns up in every form across the tombs
        assertThat(seen).hasSize(TombRunes.ELEMENTS.size() * 3);
    }

    @Test
    void itSinksIntoTheNearestWall()
    {
        var face = VeilStep.entry(ROOM, 1.5, 0, 3.5, null);
        assertThat(face).isNotNull();
        assertThat(face.standX()).isEqualTo(0);
        assertThat(face.wallX()).isEqualTo(-1);
        assertThat(face.outX()).isEqualTo(1);
        // From the middle of the room every wall is three away, but one is found
        assertThat(VeilStep.entry(ROOM, 3.5, 0, 3.5, null)).isNotNull();
        // Out in the open, with no wall within reach, there is none
        assertThat(VeilStep.entry((x, y, z) -> y < 0, 3.5, 0, 3.5, null)).isNull();
    }

    @Test
    void itComesOutOfAWallBehindItsQuarry()
    {
        // Looking south, along +z, from near the room's north wall: it comes out of that wall, at their back
        var face = VeilStep.exit(ROOM, 3.5, 0, 2.5, 0, null);
        assertThat(face).isNotNull();
        assertThat(face.standZ()).isLessThan(2);
        assertThat(face.wallZ()).isEqualTo(-1);
        assertThat(face.outZ()).isEqualTo(1);
        double apart = Math.hypot(face.standX() + 0.5 - 3.5, face.standZ() + 0.5 - 2.5);
        assertThat(apart).isGreaterThanOrEqualTo(VeilStep.LEAST_APART);

        // Turned about, looking north, the wall at their back is the south one
        var back = VeilStep.exit(ROOM, 3.5, 0, 4.5, 180, null);
        assertThat(back).isNotNull();
        assertThat(back.wallZ()).isEqualTo(7);
        assertThat(back.outZ()).isEqualTo(-1);
    }

    @Test
    void itNeverComesOutBeforeItsQuarryOrOutsideItsTomb()
    {
        for (float yaw = 0; yaw < 360; yaw += 15)
        {
            var face = VeilStep.exit(ROOM, 3.5, 0, 3.5, yaw, null);
            if (face == null)
                continue;
            double radians = Math.toRadians(yaw);
            double ahead = (face.standX() + 0.5 - 3.5) * -Math.sin(radians) + (face.standZ() + 0.5 - 3.5) * Math.cos(radians);
            assertThat(ahead).as("yaw %f", yaw).isLessThanOrEqualTo(0);
        }
        // Held to its tomb's box, it finds no wall outside it
        int[] bounds = { 3, 0, 3, 6, 4, 6 };
        var face = VeilStep.exit(ROOM, 3.5, 0, 3.5, 180, bounds);
        assertThat(face).isNotNull();
        assertThat(face.standX()).isBetween(3, 6);
        assertThat(face.standZ()).isBetween(3, 6);
    }
}
