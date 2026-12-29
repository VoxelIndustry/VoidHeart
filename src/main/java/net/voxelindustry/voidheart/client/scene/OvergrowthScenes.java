package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Beaming;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Turn;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GraftRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/** How an overgrowth is closed: a Barren scion of its founder's strain made at the bench, then that grafted into its stem, defended, and the wound sutured. */
final class OvergrowthScenes
{
    private static final Vec3 HAND = new Vec3(0, 1.3, 0);
    /** The strain the shown overgrowth came of, whose habit, spread and feed its graft has to show. */
    private static final Genome FOUNDER = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
    private static final Genome SCION   = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.BARREN);
    /** Another strain that shows the same three. */
    private static final Genome KIN     = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    /**
     * How far out its Verdure lies round it, in blocks, and how long its autumn takes from one block to the next and to clear one, in ticks,
     * and that one patch of it in so many bears.
     */
    private static final int    SPREAD = 5, TURNS = 16, CLEARS = 34, BEARS = 9;

    private OvergrowthScenes()
    {
    }

    private static Vec3 ground(double x, double z)
    {
        return new Vec3(x, 0, z);
    }

    /** Two scions showing the founder's habit, spread and feed at the bench, Fallow Salt beside them, and the child it leaves Barren. */
    static Scene barren()
    {
        var player = ground(0.5, 3.2);
        var bench = BlockPos.ZERO;
        var near = new SceneView(205, 30, 5, 0.5F, 0.6F, 0.8F);
        var scene = Scene.builder(id("barren_scion"))
                .floor(-3, -2, 3, 4, -1, ResearchScenes.FLOOR.defaultBlockState());

        scene.use("parents", 110, near, above(bench, 1.1F));
        scene.place(0, bench, GlebeContent.GRAFTING_BENCH.defaultBlockState());
        scene.flight(10, 12, scene.at(22), ScionItem.of(FOUNDER), player.add(HAND), above(bench, 1.1F));
        scene.flight(26, 12, scene.at(38), ScionItem.of(KIN), player.add(HAND), above(bench, 1.1F));
        scene.click(36, above(bench, 1.02F));

        scene.use("salt", 90, near, above(bench, 1.1F));
        scene.flight(6, 12, scene.at(18), new ItemStack(GlebeContent.FALLOW_SALT), player.add(HAND), above(bench, 1.1F));
        scene.click(16, above(bench, 1.02F));
        scene.highlight(20, scene.next(), bench);

        scene.step("graft", 110, near, above(bench, 1.1F));
        scene.puff(40, SceneFx.glint(above(bench, 1.15F)));
        scene.flight(44, 14, scene.at(64), ScionItem.of(SCION), above(bench, 1.15F), player.add(HAND));

        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, player, List.of(), above(bench, 1), List.of(), Moment.NEVER);
        return scene.build();
    }

    /** A patch of its Verdure, most of it leaves alone. */
    private static BlockState verdure(BlockPos at)
    {
        int drawn = Math.floorMod(at.getX() * 7 + at.getZ() * 11 + at.getX() * at.getZ() * 3, BEARS);
        return GlebeContent.GLEBE_CARPET.defaultBlockState().setValue(GlebeCellBlock.STAGE, drawn == 0 ? 2 : 1)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(FOUNDER.expressed(Locus.FEED)))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(drawn == 0 ? FOUNDER.expressed(Locus.YIELD) : Allele.NOTHING));
    }

    /**
     * The scion cut into the stem; a Changeling coming to tear it out, beaten to its knees and cut free while the flower's colour goes; the wound left open
     * by its eye; relays pouring Contravoid in as the filaments are sewn over it; and the flower falling apart, its Verdure turning from the stem out.
     */
    static Scene closing()
    {
        var foot = BlockPos.ZERO;
        var cut = new Vec3(0.5, 1.45, 1);
        var whole = new SceneView(205, 24, 11, 0.5F, 3.1F, 0.5F);
        var low = new SceneView(205, 26, 7.5F, 0.2F, 1.7F, 1.4F);
        var high = new SceneView(205, 14, 6.5F, 0.5F, 5.2F, 1);
        var scene = Scene.builder(id("overgrowth_graft"))
                .floor(-6, -5, 6, 6, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        var player = ground(2.6, 3.4);
        scene.use("graft", 110, whole, cut);
        var patches = new ArrayList<BlockPos>();
        for (int x = -SPREAD; x <= SPREAD; x++)
            for (int z = -SPREAD; z <= SPREAD; z++)
                if ((x != 0 || z != 0) && x * x + z * z <= SPREAD * SPREAD + 1)
                    patches.add(new BlockPos(x, 0, z));
        patches.sort(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ()));
        for (var patch : patches)
            scene.place(0, patch, verdure(patch));
        scene.flight(30, 14, scene.at(44), ScionItem.of(SCION), player.add(HAND), cut);
        scene.click(42, cut);
        var grafted = scene.at(44);

        // One of its own comes for the graft, and is cut free of the strain rather than killed
        var comes = ground(-5.4, 4.6);
        var beside = ground(-0.7, 2.1);
        scene.step("defend", 250, low, cut);
        scene.label(8, scene.at(100), cut.add(0, 1.2, 0), Component.translatable("voidheart.scene.overgrowth_graft.takes", GraftRules.TAKES / 1200));
        var takes = new Change(scene.at(0), scene.at(240), 1);
        var walks = new Leg(scene.at(4), beside, 60);
        var turns = new ArrayList<Turn>();
        var blows = new ArrayList<Moment>();
        for (int at : new int[] { 76, 112 })
        {
            turns.add(new Turn(scene.at(at), Mood.ROUSED));
            turns.add(new Turn(scene.at(at + 12), Mood.WALKING));
            blows.add(scene.at(at + 15));
        }
        var strikes = new Leg(scene.at(100), ground(1, 3.2), 24);
        var bouts = List.of(Bout.hurt(scene.at(130)), Bout.hurt(scene.at(146)), Bout.hurt(scene.at(162)));
        turns.add(new Turn(scene.at(164), Mood.KNEELING));
        scene.flight(186, 12, scene.at(200), new ItemStack(GlebeContent.SICKLE), ground(1, 3.2).add(HAND), beside.add(0, 0.9, 0));
        scene.click(198, beside.add(0, 0.9, 0));
        turns.add(new Turn(scene.at(200), Mood.CUT));

        scene.step("wound", 120, high, new Vec3(0.5, 5.4, 1.4));
        var opens = new Change(scene.at(10), scene.at(60), 1);
        // Out of the way of what comes after
        var leaves = new Leg(scene.at(6), ground(-3.6, 4.4), 60);

        var relay = new BlockPos(4, 0, -1);
        int contravoid = EssenceRegistry.CONTRAVOID.colour();
        scene.step("suture", 220, whole, cut);
        scene.place(0, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.link(12, scene.next(), Vec3.atCenterOf(relay).add(4, 1.5, -2), Vec3.atCenterOf(relay), contravoid, Scene.Flow.PULSE);
        scene.link(24, scene.next(), Vec3.atCenterOf(relay), new Vec3(0.5, 1.2, 0.5), contravoid, Scene.Flow.PULSE);
        var fed = new Beaming(scene.at(30), scene.next());
        var knits = new Change(scene.at(34), scene.at(200), 1);

        scene.step("autumn", 260, whole, new Vec3(0.5, 4, 0.5));
        var shuts = new Change(scene.at(0), scene.at(40), 2);
        var withers = scene.at(46);
        for (var patch : patches)
        {
            if (patch.equals(relay))
                continue;
            int at = 50 + (int) (Math.sqrt(patch.getX() * patch.getX() + patch.getZ() * patch.getZ()) * TURNS);
            scene.place(at, patch, Blocks.LEAF_LITTER.defaultBlockState());
            scene.clear(at + CLEARS, patch);
        }

        scene.flower(new Scene.Flower(new Moment(0, 0), Moment.NEVER, foot, 12, 1, FOUNDER, petals("cow", "sheep", "chicken", "pig"), grafted, 0, blows,
                List.of(takes), List.of(opens), List.of(knits, shuts), List.of(fed), withers));
        scene.changeling(takes.from(), EntityTypes.COW, comes, List.of(walks, leaves), cut, bouts, new Scene.Walked(FOUNDER, 5, turns));
        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, player, List.of(strikes), beside, List.of(), Moment.NEVER);
        return scene.build();
    }

    private static List<KindTally.Petal> petals(String... kinds)
    {
        var petals = new ArrayList<KindTally.Petal>();
        for (var kind : kinds)
            petals.add(new KindTally.Petal(List.of("minecraft:" + kind), false));
        return petals;
    }
}
