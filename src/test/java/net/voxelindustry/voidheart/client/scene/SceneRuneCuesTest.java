package net.voxelindustry.voidheart.client.scene;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Look;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Shape;
import net.voxelindustry.voidheart.client.scene.Scene.Spell;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SceneRuneCuesTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 100, 100 });

    private static Spell spell(Shape shape, int from, int to)
    {
        return new Spell(new Moment(0, from), new Moment(0, to), shape, Vec3.ZERO, new Vec3(10, 0, 0), 3, 0xFF8A3D, 2);
    }

    @Test
    void bolt_fliesStraightAndIsGoneAsItLands()
    {
        var bolt = spell(Shape.BOLT, 10, 30);
        assertThat(SceneFrame.spell(bolt, TIMELINE, 9)).isNull();
        assertThat(SceneFrame.spell(bolt, TIMELINE, 10).at().x).isZero();
        assertThat(SceneFrame.spell(bolt, TIMELINE, 20).at().x).isCloseTo(5, within(1.0E-6));
        assertThat(SceneFrame.spell(bolt, TIMELINE, 29.5F).alpha()).isEqualTo(1);
        assertThat(SceneFrame.spell(bolt, TIMELINE, 30)).isNull();
    }

    @Test
    void line_runsToItsEndThenBurnsOut()
    {
        var line = spell(Shape.LINE, 0, 16);
        assertThat(SceneFrame.spell(line, TIMELINE, 1).progress()).isLessThan(1);
        assertThat(SceneFrame.spell(line, TIMELINE, 4).progress()).isEqualTo(1);
        assertThat(SceneFrame.spell(line, TIMELINE, 12).alpha()).isLessThan(SceneFrame.spell(line, TIMELINE, 4).alpha());
        assertThat(SceneFrame.spell(line, TIMELINE, 16)).isNull();
    }

    @Test
    void burst_burnsOutOverItsTime()
    {
        var burst = spell(Shape.BURST, 0, 16);
        assertThat(SceneFrame.spell(burst, TIMELINE, 0).alpha()).isEqualTo(1);
        assertThat(SceneFrame.spell(burst, TIMELINE, 8).alpha()).isBetween(0.5F, 0.9F);
        assertThat(SceneFrame.spell(burst, TIMELINE, 15.9F).alpha()).isLessThan(0.05F);
    }

    @Test
    void ward_opensHoldsAndFades()
    {
        var ward = spell(Shape.WARD, 0, 200);
        assertThat(SceneFrame.spell(ward, TIMELINE, 5).progress()).isBetween(0.1F, 0.9F);
        assertThat(SceneFrame.spell(ward, TIMELINE, 50).progress()).isEqualTo(1);
        assertThat(SceneFrame.spell(ward, TIMELINE, 50).alpha()).isEqualTo(1);
        assertThat(SceneFrame.spell(ward, TIMELINE, 197).alpha()).isLessThan(1);
    }

    @Test
    void spell_spansSteps()
    {
        var ward = new Spell(new Moment(0, 90), new Moment(1, 20), Shape.WARD, Vec3.ZERO, Vec3.ZERO, 3, 0, 0);
        assertThat(SceneFrame.spell(ward, TIMELINE, 110)).isNotNull();
        assertThat(SceneFrame.spell(ward, TIMELINE, 120)).isNull();
    }

    private static Scene.Creature creature(List<Bout> bouts)
    {
        return new Scene.Creature(new Moment(0, 0), null, new Vec3(4, 0, 0), List.of(new Leg(new Moment(0, 0), new Vec3(0, 0, 0), 40)), Vec3.ZERO,
                List.of(), Moment.NEVER, Map.of(), bouts);
    }

    @Test
    void creature_wearsALookOnlyInItsTime()
    {
        var burning = creature(List.of(new Bout(new Moment(0, 20), new Moment(0, 60), Look.BURNING)));
        assertThat(SceneFrame.creature(burning, TIMELINE, 10).wears(Look.BURNING)).isFalse();
        assertThat(SceneFrame.creature(burning, TIMELINE, 40).wears(Look.BURNING)).isTrue();
        assertThat(SceneFrame.creature(burning, TIMELINE, 40).looks().getFirst().strength()).isEqualTo(1);
        assertThat(SceneFrame.creature(burning, TIMELINE, 60).wears(Look.BURNING)).isFalse();
    }

    @Test
    void hurt_flashesFullyAtOnce()
    {
        var hurt = creature(List.of(Bout.hurt(new Moment(0, 20))));
        assertThat(SceneFrame.creature(hurt, TIMELINE, 20).looks().getFirst().strength()).isEqualTo(1);
        assertThat(SceneFrame.creature(hurt, TIMELINE, 29).wears(Look.HURT)).isTrue();
        assertThat(SceneFrame.creature(hurt, TIMELINE, 31).wears(Look.HURT)).isFalse();
    }

    @Test
    void pinned_stopsItsWalk()
    {
        var free = creature(List.of());
        var pinned = creature(List.of(new Bout(new Moment(0, 10), new Moment(0, 80), Look.PINNED)));
        assertThat(SceneFrame.creature(free, TIMELINE, 20).walkSpeed()).isGreaterThan(0);
        assertThat(SceneFrame.creature(pinned, TIMELINE, 20).walkSpeed()).isZero();
    }

    @Test
    void creature_writtenWithoutGearOrLooksHasNone()
    {
        var plain = new Scene.Creature(new Moment(0, 0), null, Vec3.ZERO, List.of(), Vec3.ZERO, List.of(), Moment.NEVER);
        var shown = SceneFrame.creature(plain, TIMELINE, 5);
        assertThat(shown.gear()).isEmpty();
        assertThat(shown.looks()).isEmpty();
    }

    @Test
    void frame_collectsSpells()
    {
        var scene = new Scene(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "test"), List.of(), List.of(spell(Shape.MARK, 0, 10)),
                List.of(), null, null, null);
        assertThat(SceneFrame.of(scene, TIMELINE, 5).spells()).hasSize(1);
        assertThat(SceneFrame.of(scene, TIMELINE, 11).spells()).isEmpty();
    }
}
