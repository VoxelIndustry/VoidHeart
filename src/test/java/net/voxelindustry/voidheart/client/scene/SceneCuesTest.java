package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.HeadStrike;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * What a scene writes over its blocks, worked out from the time alone: two steps of a hundred ticks each.
 */
class SceneCuesTest
{
    private static final SceneView     VIEW     = new SceneView(0, 30, 10, 0, 0, 0);
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 100, 100 });
    private static final Vec3          FAR      = new Vec3(10, 0, 0);

    private static Scene.Builder scene()
    {
        var scene = Scene.builder(Identifier.fromNamespaceAndPath("voidheart", "test"));
        scene.step("first", 100, VIEW, Vec3.ZERO);
        return scene;
    }

    private static SceneFrame at(Scene.Builder scene, float ticks)
    {
        return SceneFrame.of(scene.build(), TIMELINE, ticks);
    }

    @Test
    void reach_spreadsFromItsMiddleToItsRadius()
    {
        var scene = scene().reach(10, new Scene.Moment(1, 0), Vec3.ZERO, 16, Scene.THEME);

        assertThat(at(scene, 9).reaches()).isEmpty();
        assertThat(at(scene, 14).reaches().getFirst().radius()).isBetween(0F, 8F);
        assertThat(at(scene, 60).reaches().getFirst().radius()).isEqualTo(16);
        assertThat(at(scene, 60).reaches().getFirst().alpha()).isEqualTo(1);
    }

    @Test
    void reach_fadesBeforeItsEndAndIsGoneAfter()
    {
        var scene = scene().reach(10, new Scene.Moment(1, 0), Vec3.ZERO, 16, Scene.THEME);

        assertThat(at(scene, 98).reaches().getFirst().alpha()).isLessThan(0.5F);
        assertThat(at(scene, 100).reaches()).isEmpty();
    }

    @Test
    void link_reachesItsEndAndKeepsCountingItsAge()
    {
        var scene = scene().link(20, Scene.Moment.NEVER, Vec3.ZERO, FAR, Scene.THEME, Scene.Flow.PULSE);

        assertThat(at(scene, 19).links()).isEmpty();
        assertThat(at(scene, 22).links().getFirst().growth()).isBetween(0F, 0.5F);

        var settled = at(scene, 150).links().getFirst();
        assertThat(settled.growth()).isEqualTo(1);
        assertThat(settled.age()).isEqualTo(130);
    }

    /**
     * Jumping to a step has to show what playing up to it would have, or a held scene and a played one would differ.
     */
    @Test
    void frame_isTheSameHoweverItsTickWasReached()
    {
        var scene = scene().link(20, Scene.Moment.NEVER, Vec3.ZERO, FAR, Scene.THEME, Scene.Flow.ARC)
                .reach(10, Scene.Moment.NEVER, Vec3.ZERO, 6, Scene.THEME);

        at(scene, 30);
        var played = at(scene, 77.5F);
        var jumped = SceneFrame.of(scene.build(), TIMELINE, 77.5F);

        assertThat(jumped).isEqualTo(played);
    }

    @Test
    void click_showsOnceAndBriefly()
    {
        var scene = scene().click(30, Vec3.ZERO).sneakClick(60, FAR);

        assertThat(at(scene, 29).clicks()).isEmpty();
        assertThat(at(scene, 31).clicks()).singleElement().matches(click -> !click.sneak() && click.progress() < 0.2F);
        assertThat(at(scene, 55).clicks()).isEmpty();
        assertThat(at(scene, 61).clicks()).singleElement().matches(SceneFrame.ShownClick::sneak);
    }

    @Test
    void measure_writesItsLengthAtTheMiddleOfItsLine()
    {
        var scene = scene().measure(10, Scene.Moment.NEVER, Vec3.ZERO, FAR, Component.literal("10"), Scene.THEME);
        var frame = at(scene, 50);

        assertThat(frame.links()).singleElement().matches(link -> link.flow() == Scene.Flow.STILL);
        assertThat(frame.labels().getFirst().at().x).isCloseTo(5, within(0.001));
        assertThat(frame.labels().getFirst().text().getString()).isEqualTo("10");
    }

    @Test
    void outline_goesAroundBothCornersWhicheverComesFirst()
    {
        var scene = scene().outline(0, Scene.Moment.NEVER, new BlockPos(1, 2, 0), new BlockPos(-1, 0, 0), Scene.THEME);
        var outline = at(scene, 50).outlines().getFirst();

        assertThat(outline.min()).isEqualTo(new Vec3(-1, 0, 0));
        assertThat(outline.max()).isEqualTo(new Vec3(2, 3, 1));
    }

    @Test
    void actor_onlyWorksFromItsMoment()
    {
        var scene = scene().actor(10, new Scene.Moment(1, 50), BlockPos.ZERO, Scene.Role.SPIKE, new Scene.Moment(1, 0), FAR, Scene.THEME, 1);

        assertThat(at(scene, 5).actors()).isEmpty();
        assertThat(at(scene, 50).actors().getFirst().working()).isNegative();
        assertThat(at(scene, 120).actors().getFirst().working()).isEqualTo(20);
        assertThat(at(scene, 150).actors()).isEmpty();
    }

    @Test
    void clear_takesWhatWasPlacedOutOfWhatStandsAtTheEnd()
    {
        var scene = scene().place(0, BlockPos.ZERO, null).place(0, BlockPos.ZERO.above(), null).clear(50, BlockPos.ZERO);

        assertThat(scene.build().finished()).extracting(Scene.Place::pos).containsExactly(BlockPos.ZERO.above());
        assertThat(at(scene, 40).blocks()).hasSize(2);
        assertThat(at(scene, 60).blocks()).hasSize(1);
    }

    @Test
    void strike_countsItsAgeFromItsHeadLettingGoAndIsGoneAWhileAfter()
    {
        var strike = new Scene.Strike(new Scene.Moment(0, 10), BlockPos.ZERO, new HeadStrike(Allele.CARPET, Allele.THORNED, false), Allele.LIGHT,
                FAR, 0.6F, 1.9F);
        var scene = scene().strike(strike);

        assertThat(at(scene, 9).strikes()).isEmpty();
        assertThat(at(scene, 14).strikes()).containsExactly(new SceneFrame.ShownStrike(strike, 4));
        assertThat(at(scene, 60).strikes()).isEmpty();
    }

    @Test
    void thicket_standsAsLongAsTheGames()
    {
        var scene = scene().thicket(10, BlockPos.ZERO, true, new HeadStrike(Allele.ROOT, Allele.THORNED, false), Allele.LIGHT);

        assertThat(at(scene, 9).thickets()).isEmpty();
        var shown = at(scene, 40).thickets().getFirst();
        assertThat(shown.age()).isEqualTo(30);
        assertThat(shown.left()).isEqualTo(GlebeBalance.THICKET_TICKS - 30);
        assertThat(at(scene, 10 + GlebeBalance.THICKET_TICKS).thickets()).isEmpty();
    }

    @Test
    void depth_putsWhatIsNearerTheViewerInFront()
    {
        var above = new SceneView(0, 30, 10, 0, 0, 0);

        assertThat(above.depth(0, 1, 0)).isLessThan(above.depth(0, 0, 0));
    }

    @Test
    void nursery_tellsWhatItWasAtAnyTickBeforeToo()
    {
        var nursery = new Scene.Nursery(new Scene.Moment(0, 5), Scene.Moment.NEVER, BlockPos.ZERO, new Scene.Moment(0, 10), new Scene.Moment(1, 0),
                List.of(new Scene.Change(new Scene.Moment(0, 20), new Scene.Moment(1, 0), 1)), List.of(new Scene.Change(new Scene.Moment(1, 20), new Scene.Moment(1, 40), 0.9F)),
                List.of(), List.of(), List.of(), List.of(new Scene.Beaming(new Scene.Moment(0, 20), new Scene.Moment(1, 0))),
                List.of(new Scene.Feed(new Scene.Moment(1, 20), new Scene.Moment(1, 40), 2, EssenceRegistry.FIERY, 3)),
                List.of(new Scene.Stained(new Scene.Moment(1, 50), List.of(new StarLook.Stain(Sin.WRATH, 1)))), List.of(new Scene.Moment(1, 60)));
        var scene = scene().nursery(nursery);

        assertThat(at(scene, 4).nurseries()).isEmpty();
        var shown = at(scene, 170).nurseries().getFirst();
        assertThat(shown.look(9)).isNull();
        assertThat(shown.look(15).lit()).isFalse();
        assertThat(shown.look(15).kindled()).isZero();
        assertThat(shown.look(60).kindled()).isBetween(0.1F, 0.9F);
        assertThat(shown.look(100).lit()).isTrue();
        assertThat(shown.look(145).heat()).isCloseTo(0.9F, within(1E-4F));
        assertThat(shown.look(149).stains()).isEmpty();
        assertThat(shown.look(150).stains()).hasSize(1);
        assertThat(shown.beams(19)).isFalse();
        assertThat(shown.beams(50)).isTrue();
        assertThat(shown.beams(100)).isFalse();
        assertThat(shown.pouring(2, 130)).isEqualTo(EssenceRegistry.FIERY);
        assertThat(shown.width(2, 130)).isEqualTo(3);
        assertThat(shown.pouring(1, 130)).isEqualTo(EssenceRegistry.EMPTY);
        assertThat(shown.width(2, 140)).isZero();
        assertThat(shown.sinceFlare()).isEqualTo(10);
        assertThat(at(scene, 159).nurseries().getFirst().sinceFlare()).isNegative();
    }

    @Test
    void flower_losesItsColourOpensAndWithersByItsChanges()
    {
        var strain = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
        var scene = scene().flower(new Scene.Flower(new Scene.Moment(0, 5), Scene.Moment.NEVER, BlockPos.ZERO, 0, 1, strain, List.of(), new Scene.Moment(0, 20), 0,
                List.of(new Scene.Moment(0, 40)), List.of(new Scene.Change(new Scene.Moment(0, 20), new Scene.Moment(0, 60), 1)),
                List.of(new Scene.Change(new Scene.Moment(0, 60), new Scene.Moment(0, 80), 1)), List.of(new Scene.Change(new Scene.Moment(1, 0), new Scene.Moment(1, 40), 1)),
                List.of(new Scene.Beaming(new Scene.Moment(1, 0), new Scene.Moment(1, 40))), new Scene.Moment(1, 50)));

        assertThat(at(scene, 4).flowers()).isEmpty();
        assertThat(at(scene, 19).flowers().getFirst().grafted()).isFalse();
        var takes = at(scene, 40).flowers().getFirst();
        assertThat(takes.grafted()).isTrue();
        assertThat(takes.dull()).isBetween(0.3F, 0.7F);
        assertThat(takes.open()).isZero();
        assertThat(at(scene, 90).flowers().getFirst().open()).isEqualTo(1);
        assertThat(at(scene, 120).flowers().getFirst().knit()).isBetween(0.3F, 0.7F);
        assertThat(at(scene, 120).flowers().getFirst().withers()).isNegative();
        assertThat(at(scene, 170).flowers().getFirst().withers()).isEqualTo(20);
    }
}
