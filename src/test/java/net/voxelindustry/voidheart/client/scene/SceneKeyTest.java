package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Blow;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.underway.HatchBalance;
import net.voxelindustry.voidheart.common.content.underway.KeyDefence;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A key at work and the creatures sent at it, as a scene plays them: the same shield the game raises, losing the panes the game picks, and creatures walking
 * their legs at one pace.
 */
class SceneKeyTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 100, 100, 100, 100, 100 });
    private static final BlockPos      KEY      = new BlockPos(4, 0, 4);
    private static final Vec3          EAST     = new Vec3(9, 0, 4.5);

    /** Set in at 10, struck six times from the east in step 1 and once more on the bare key, whole again in step 3, charged at the start of step 4. */
    private static Scene.Key key()
    {
        var blows = new ArrayList<Blow>();
        for (int blow = 0; blow < KeyDefence.PANES + 1; blow++)
            blows.add(new Blow(new Moment(1, 10 + blow * 12), EAST));
        return new Scene.Key(new Moment(0, 10), new Moment(4, 60), KEY, new Moment(0, 10), new Moment(4, 0), blows, List.of(new Moment(3, 0)));
    }

    private static SceneFrame.ShownKey at(float ticks)
    {
        return SceneFrame.key(key(), TIMELINE, ticks);
    }

    @Test
    void key_raisesItsShieldOnceSetIn()
    {
        assertThat(at(10).rise()).isLessThan(0.2F);
        var risen = at(60);
        assertThat(risen.rise()).isEqualTo(1);
        for (float light : risen.light())
            assertThat(light).isEqualTo(1);
    }

    @Test
    void key_losesThePaneTheGameChoosesForEachBlow()
    {
        var struck = at(100 + 11);
        // From the east the east side goes first, as the game picks it
        assertThat(struck.flare()[1]).isGreaterThan(0.5F);
        assertThat(at(100 + 20).light()[1]).isZero();
        assertThat(at(100 + 20).light()[0]).isEqualTo(1);
        assertThat(at(100 + 23).flare()[1]).isZero();
    }

    @Test
    void key_sinksItsPostsOnceEveryPaneIsDarkAndThenTakesTheBlows()
    {
        // The sixth blow lands at 170 and puts out the last pane, the seventh at 182 is the key's own
        assertThat(at(175).keyHits()).isEqualTo(HatchBalance.KEY_HITS);
        assertThat(at(200).rise()).isZero();
        assertThat(at(200).keyHits()).isEqualTo(HatchBalance.KEY_HITS - 1);
    }

    @Test
    void key_comesBackWholeAfterItsLullButKeepsItsHits()
    {
        var whole = at(300 + 40);
        assertThat(whole.rise()).isEqualTo(1);
        for (float light : whole.light())
            assertThat(light).isEqualTo(1);
        assertThat(whole.keyHits()).isEqualTo(HatchBalance.KEY_HITS - 1);
    }

    @Test
    void key_turnsFasterAsItChargesAndLowersItsShieldToOpen()
    {
        float early = at(21).turn() - at(20).turn();
        float late = at(395).turn() - at(394).turn();
        assertThat(late).isGreaterThan(early * 3);
        assertThat(at(400 + 20).rise()).isZero();
    }

    private static Scene.Creature creature(Moment falls)
    {
        return new Scene.Creature(new Moment(0, 0), null, new Vec3(10, 0, 0), List.of(
                new Leg(new Moment(0, 10), new Vec3(6, 0, 0), 20),
                new Leg(new Moment(1, 0), new Vec3(5, 0, 0), 10)),
                new Vec3(0, 0, 0), List.of(new Moment(0, 60)), falls);
    }

    @Test
    void creature_walksEachLegAtOnePace()
    {
        var creature = creature(Moment.NEVER);
        assertThat(SceneFrame.creature(creature, TIMELINE, 5).pos().x).isEqualTo(10);
        assertThat(SceneFrame.creature(creature, TIMELINE, 20).pos().x).isCloseTo(8, within(1.0E-6));
        assertThat(SceneFrame.creature(creature, TIMELINE, 50).pos().x).isCloseTo(6, within(1.0E-6));
        assertThat(SceneFrame.creature(creature, TIMELINE, 105).pos().x).isCloseTo(5.5, within(1.0E-6));
        assertThat(SceneFrame.creature(creature, TIMELINE, 20).walkSpeed()).isGreaterThan(0.5F);
        assertThat(SceneFrame.creature(creature, TIMELINE, 50).walkSpeed()).isZero();
    }

    @Test
    void creature_facesWhatItGoesForOnceItStops()
    {
        var creature = creature(Moment.NEVER);
        // Walking west it faces west, and the key lies west of it too
        assertThat(SceneFrame.creature(creature, TIMELINE, 20).yaw()).isCloseTo(90, within(0.5F));
        assertThat(SceneFrame.creature(creature, TIMELINE, 50).yaw()).isCloseTo(90, within(0.5F));
    }

    @Test
    void creature_strikesAroundItsBlowOnly()
    {
        var creature = creature(Moment.NEVER);
        assertThat(SceneFrame.creature(creature, TIMELINE, 30).strike()).isNaN();
        assertThat(SceneFrame.creature(creature, TIMELINE, 55).strike()).isEqualTo(-5);
        assertThat(SceneFrame.creature(creature, TIMELINE, 62).strike()).isEqualTo(2);
    }

    @Test
    void creature_isGoneOnceItHasFallen()
    {
        var creature = creature(new Moment(1, 30));
        assertThat(SceneFrame.creature(creature, TIMELINE, 120).dying()).isNegative();
        assertThat(SceneFrame.creature(creature, TIMELINE, 135).dying()).isEqualTo(5);
        assertThat(SceneFrame.creature(creature, TIMELINE, 130 + SceneFrame.DEATH_TICKS)).isNull();
    }
}
