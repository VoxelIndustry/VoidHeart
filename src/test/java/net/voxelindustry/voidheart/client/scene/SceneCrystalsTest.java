package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile.Source;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SceneCrystalsTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 100, 100, 100 });

    @Test
    void level_startsAtNothingAndGoesOnFromWhereTheLastChangeLeftIt()
    {
        var changes = List.of(new Change(new Moment(0, 20), new Moment(0, 60), 0.4F), new Change(new Moment(1, 0), new Moment(1, 50), 1));

        assertThat(SceneFrame.level(changes, TIMELINE, 10)).isZero();
        assertThat(SceneFrame.level(changes, TIMELINE, 40)).isCloseTo(0.2F, within(1E-4F));
        assertThat(SceneFrame.level(changes, TIMELINE, 80)).isCloseTo(0.4F, within(1E-4F));
        assertThat(SceneFrame.level(changes, TIMELINE, 125)).isCloseTo(0.7F, within(1E-4F));
        assertThat(SceneFrame.level(changes, TIMELINE, 250)).isEqualTo(1);
    }

    @Test
    void level_jumpsAtAChangeWithNoLength()
    {
        var changes = List.of(new Change(new Moment(0, 30), new Moment(0, 30), 2));

        assertThat(SceneFrame.level(changes, TIMELINE, 29)).isZero();
        assertThat(SceneFrame.level(changes, TIMELINE, 30)).isEqualTo(2);
    }

    private static Scene.Pearl pearl(List<Change> rings, Moment draws, List<Scene.Pour> pours)
    {
        return new Scene.Pearl(new Moment(0, 0), Moment.NEVER, BlockPos.ZERO, List.of(new Change(new Moment(0, 0), new Moment(0, 0), 1)), Moment.NEVER,
                Moment.NEVER, null, Moment.NEVER, rings, pours, draws, null);
    }

    @Test
    void pearl_windsItsRingsInTheGamesUnits()
    {
        var shown = SceneFrame.pearl(pearl(List.of(new Change(new Moment(0, 0), new Moment(0, 100), 0.25F)), Moment.NEVER, List.of()), TIMELINE, 100);

        assertThat(shown).isNotNull();
        assertThat(shown.units()).isCloseTo(SuperfluidBalance.RING_UNITS, within(1.0));
        assertThat(shown.draw()).isNegative();
    }

    @Test
    void pearl_unspoolsOverTheDrawAndNeverAfter()
    {
        var script = pearl(List.of(), new Moment(1, 0), List.of());

        assertThat(SceneFrame.pearl(script, TIMELINE, 99).draw()).isNegative();
        assertThat(SceneFrame.pearl(script, TIMELINE, 100 + HangingPearlTile.DRAW_TICKS / 2F).draw()).isCloseTo(0.5F, within(1E-4F));
        assertThat(SceneFrame.pearl(script, TIMELINE, 100 + HangingPearlTile.DRAW_TICKS).draw()).isNegative();
    }

    @Test
    void pearl_streamFormsWhilePouringAndFadesOnceItStops()
    {
        var script = pearl(List.of(), Moment.NEVER, List.of(new Scene.Pour(new BlockPos(3, -2, 0), new Moment(0, 0), new Moment(1, 0))));

        var forming = SceneFrame.pearl(script, TIMELINE, 50).pours();
        assertThat(forming).singleElement().satisfies(pour ->
        {
            assertThat(pour.forming()).isTrue();
            assertThat(pour.shown()).isEqualTo(1);
        });
        assertThat(SceneFrame.pearl(script, TIMELINE, 105).pours()).singleElement().satisfies(pour -> assertThat(pour.forming()).isFalse());
        assertThat(SceneFrame.pearl(script, TIMELINE, 150).pours()).isEmpty();
    }

    @Test
    void pearl_fallsIntoStepWithItsChoir()
    {
        var alone = new Scene.Pearl(new Moment(0, 0), Moment.NEVER, BlockPos.ZERO, List.of(), Moment.NEVER, Moment.NEVER, null, Moment.NEVER, List.of(),
                List.of(), Moment.NEVER, null);
        var joining = new Scene.Pearl(new Moment(0, 0), Moment.NEVER, new BlockPos(2, 0, 0), List.of(), Moment.NEVER, Moment.NEVER, BlockPos.ZERO,
                new Moment(1, 0), List.of(), List.of(), Moment.NEVER, null);

        assertThat(SceneFrame.pearl(alone, TIMELINE, 250).sync()).isZero();
        assertThat(SceneFrame.pearl(joining, TIMELINE, 50).sync()).isZero();
        assertThat(SceneFrame.pearl(joining, TIMELINE, 250).sync()).isEqualTo(1);
        assertThat(SceneFrame.pearl(joining, TIMELINE, 250).choirSeed()).isEqualTo(SceneFrame.pearl(alone, TIMELINE, 250).seed());
    }

    @Test
    void pearl_isFedOnlyUntilRipe()
    {
        var script = new Scene.Pearl(new Moment(0, 0), Moment.NEVER, BlockPos.ZERO, List.of(new Change(new Moment(0, 0), new Moment(1, 0), 1)),
                new Moment(0, 0), Moment.NEVER, null, Moment.NEVER, List.of(), List.of(), Moment.NEVER, null);

        assertThat(SceneFrame.pearl(script, TIMELINE, 50).fed()).isTrue();
        assertThat(SceneFrame.pearl(script, TIMELINE, 150).fed()).isFalse();
    }

    @Test
    void cradle_neverShowsMoreGrownThanItHolds()
    {
        var script = new Scene.Cradle(new Moment(0, 0), Moment.NEVER, BlockPos.ZERO, CrystalKind.MEMORIAM, List.of(new Change(new Moment(0, 10), new Moment(0, 10), 2)),
                List.of(new Change(new Moment(0, 0), new Moment(0, 20), 4)), Source.THOUGHT, new Moment(0, 0), new Moment(1, 0));

        var shown = SceneFrame.cradle(script, TIMELINE, 40);
        assertThat(shown).isNotNull();
        assertThat(shown.held()).isEqualTo(2);
        assertThat(shown.grown()).isEqualTo(2);
        assertThat(shown.draining()).isFalse();
        assertThat(shown.pool()).isEqualTo(1);
        assertThat(SceneFrame.cradle(script, TIMELINE, 150).pool()).isZero();
    }

    @Test
    void cradle_pouringDrainsWithoutAPool()
    {
        var script = new Scene.Cradle(new Moment(0, 0), Moment.NEVER, BlockPos.ZERO, CrystalKind.AZURIUM, List.of(), List.of(), Source.POURING, new Moment(1, 0),
                new Moment(2, 0));

        assertThat(SceneFrame.cradle(script, TIMELINE, 50).draining()).isFalse();
        assertThat(SceneFrame.cradle(script, TIMELINE, 150).draining()).isTrue();
        assertThat(SceneFrame.cradle(script, TIMELINE, 150).pool()).isZero();
    }
}
