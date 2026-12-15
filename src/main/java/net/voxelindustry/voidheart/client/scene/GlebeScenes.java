package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

import java.util.List;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * The Glebe: a weed cut for its scion, planted and spreading over the ground, ripening and reaching a Trellis's build; a graft at the bench; and the habits
 * that climb, stand, hang overhead and run under the ground.
 */
public final class GlebeScenes
{
    private static final Vec3 HAND = new Vec3(0, 1.3, 0);

    private GlebeScenes()
    {
    }

    private static Vec3 ground(double x, double z)
    {
        return new Vec3(x, 0, z);
    }

    /** A cell of the habit's block at a stage, fed by Light and giving the yield. */
    private static BlockState cell(BlockState base, int stage, Allele yield)
    {
        return base.setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(Allele.LIGHT))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(yield));
    }

    private static BlockState carpet(int stage)
    {
        return cell(GlebeContent.GLEBE_CARPET.defaultBlockState(), stage, Allele.FRUIT);
    }

    /** Lays a cell at each moment: a sprout, grown after {@code grows} more ticks and ripe after {@code ripens}. */
    private static void grow(Scene.Builder scene, int at, int grows, int ripens, BlockPos pos, java.util.function.IntFunction<BlockState> stage)
    {
        scene.place(at, pos, stage.apply(0));
        scene.place(at + grows, pos, stage.apply(1));
        if (ripens > 0)
            scene.place(at + ripens, pos, stage.apply(2));
    }

    /**
     * A weed cut with a sickle for its scion, the scion planted, the glebe spreading from it, then ripening; and a Trellis letting it onto a plank floor.
     */
    static Scene furrow()
    {
        var player = ground(-2.6, 3.4);
        var weed = new BlockPos(-2, 0, 0);
        var seed = new BlockPos(1, 0, 1);
        var near = new SceneView(205, 32, 7, 0, 0.3F, 1.2F);
        var field = new SceneView(205, 40, 10, 1, 0.2F, 1.6F);
        var grass = Blocks.GRASS_BLOCK.defaultBlockState();
        var scene = Scene.builder(id("glebe_furrow"))
                .floor(-4, -2, 6, 5, -1, grass);

        scene.use("cut", 70, near, above(weed, 0.4F));
        scene.place(0, weed, GlebeContent.VOID_WEED.defaultBlockState());
        scene.flight(4, 10, scene.at(16), new ItemStack(GlebeContent.SICKLE), player.add(HAND), above(weed, 0.5F));
        scene.click(14, above(weed, 0.3F));
        scene.clear(16, weed);
        scene.puff(16, SceneFx.poof(above(weed, 0.3F), new Vec3(0.3, 0.2, 0.3)));
        scene.flight(22, 12, scene.at(36), ScionItem.of(WildStock.PLAIN), above(weed, 0.4F), player.add(HAND));

        scene.use("plant", 60, near, above(seed, 0.2F));
        scene.flight(6, 12, scene.at(18), ScionItem.of(WildStock.PLAIN), player.add(HAND), above(seed, 0.1F));
        scene.click(16, above(seed, 0.05F));
        scene.place(18, seed, carpet(0));
        scene.highlight(20, scene.next(), seed);

        scene.step("spread", 160, field, above(seed, 0));
        // Each cell grows out of its sprout and passes the spread on, edge first, until the planting fills its ground
        List<BlockPos> spread = List.of(new BlockPos(2, 0, 1), new BlockPos(1, 0, 2), new BlockPos(0, 0, 1), new BlockPos(1, 0, 0), new BlockPos(2, 0, 2),
                new BlockPos(3, 0, 1), new BlockPos(0, 0, 2), new BlockPos(2, 0, 0), new BlockPos(1, 0, 3), new BlockPos(3, 0, 2), new BlockPos(0, 0, 0),
                new BlockPos(-1, 0, 1), new BlockPos(2, 0, 3), new BlockPos(3, 0, 0), new BlockPos(4, 0, 1));
        scene.place(10, seed, carpet(1));
        for (int index = 0; index < spread.size(); index++)
            grow(scene, 12 + index * 8, 30, 0, spread.get(index), GlebeScenes::carpet);

        scene.step("ripen", 90, field, above(seed, 0));
        scene.place(6, seed, carpet(2));
        for (int index = 0; index < spread.size(); index++)
            scene.place(10 + index * 4, spread.get(index), carpet(2));

        // The Trellis lets the planter's glebe onto planks, filling the air over them and leaving them whole
        var trellis = new BlockPos(5, 0, 3);
        scene.use("trellis", 140, field, above(new BlockPos(4, 0, 3), 0));
        for (int x = 3; x <= 5; x++)
            for (int z = 3; z <= 4; z++)
                if (x != trellis.getX() || z != trellis.getZ())
                    scene.place(0, new BlockPos(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState());
        scene.place(0, trellis.below(), Blocks.OAK_PLANKS.defaultBlockState());
        scene.flight(6, 12, scene.at(18), new ItemStack(GlebeContent.TRELLIS), player.add(HAND), above(trellis, 0.4F));
        scene.click(16, above(trellis, 0.2F));
        scene.place(18, trellis, GlebeContent.TRELLIS.defaultBlockState());
        scene.reach(22, scene.next(), above(trellis, 0.05F), 3.5F, 0xB58ABB);
        List<BlockPos> planks = List.of(new BlockPos(3, 0, 3), new BlockPos(4, 0, 3), new BlockPos(3, 0, 4), new BlockPos(4, 0, 4), new BlockPos(5, 0, 4));
        for (int index = 0; index < planks.size(); index++)
            grow(scene, 34 + index * 12, 34, 70, planks.get(index), GlebeScenes::carpet);

        scene.creature(new Scene.Moment(0, 0), EntityTypes.PLAYER, player, List.of(), above(seed, 0), List.of(), Scene.Moment.NEVER);
        return scene.build();
    }

    /** Two parents laid on the bench, grafting turned on, Offering drawn from a relay and a child laid out beside them. */
    static Scene graft()
    {
        var player = ground(0.5, 3.2);
        var bench = BlockPos.ZERO;
        var near = new SceneView(205, 30, 5, 0.5F, 0.6F, 0.8F);
        var scene = Scene.builder(id("grafting_bench"))
                .floor(-3, -2, 3, 4, -1, ResearchScenes.FLOOR.defaultBlockState());

        scene.step("bench", 50, near, above(bench, 1));
        scene.place(6, bench, GlebeContent.GRAFTING_BENCH.defaultBlockState());
        scene.highlight(10, scene.next(), bench);

        var mother = WildStock.cut(WildStock.Source.SNARE_ROOT, new java.util.SplittableRandom(3));
        var father = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
        scene.use("parents", 70, near, above(bench, 1.1F));
        scene.flight(6, 12, scene.at(18), ScionItem.of(mother), player.add(HAND), above(bench, 1.1F));
        scene.flight(22, 12, scene.at(34), ScionItem.of(father), player.add(HAND), above(bench, 1.1F));
        scene.click(32, above(bench, 1.02F));

        var relay = new BlockPos(-2, 0, 0);
        scene.step("graft", 130, near, above(bench, 1.1F));
        scene.place(0, relay, net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.link(8, scene.at(100), above(relay, 0.6F), above(bench, 0.6F), 0xE6C27A, Scene.Flow.PULSE);
        var child = Genome.cross(mother, father, new java.util.SplittableRandom(5));
        scene.puff(100, SceneFx.glint(above(bench, 1.15F)));
        scene.flight(104, 14, scene.at(124), ScionItem.of(child), above(bench, 1.15F), player.add(HAND));

        scene.creature(new Scene.Moment(0, 0), EntityTypes.PLAYER, player, List.of(), above(bench, 1), List.of(), Scene.Moment.NEVER);
        return scene.build();
    }

    /** A creeper climbing a wall, a stalk rising into a column, a canopy spreading over open air from it, and a root surfacing as bulbs. */
    static Scene habits()
    {
        var view = new SceneView(205, 30, 9, 1, 0.8F, 1);
        var scene = Scene.builder(id("glebe_habits"))
                .floor(-3, -2, 5, 4, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        scene.step("creeper", 110, view, ground(-1, -0.5));
        for (int x = -2; x <= 0; x++)
            for (int y = 0; y <= 2; y++)
                scene.place(0, new BlockPos(x, y, -1), Blocks.COBBLESTONE.defaultBlockState());
        var clings = GlebeCreeperBlock.FACES.get(Direction.NORTH);
        int at = 6;
        for (int y = 0; y <= 2; y++)
            for (int x = -1; x >= -2 + (y == 2 ? 1 : 0); x--)
            {
                var pos = new BlockPos(x, y, 0);
                grow(scene, at, 36, 0, pos, stage -> cell(GlebeContent.GLEBE_CREEPER.defaultBlockState(), stage, Allele.NOTHING).setValue(clings, true));
                at += 10;
            }

        scene.step("stalk", 90, view, ground(2.5, 0.5));
        for (int y = 0; y < 3; y++)
            grow(scene, 6 + y * 14, 30, 0, new BlockPos(2, y, 0), stage -> cell(GlebeContent.GLEBE_STALK.defaultBlockState(), stage, Allele.GLOW));

        scene.step("canopy", 100, view, ground(2.5, 1.5));
        int leaf = 6;
        for (var pos : List.of(new BlockPos(2, 3, 1), new BlockPos(3, 3, 1), new BlockPos(2, 3, 2), new BlockPos(3, 3, 2), new BlockPos(1, 3, 1),
                new BlockPos(3, 3, 0)))
        {
            grow(scene, leaf, 30, 60, pos, stage -> cell(GlebeContent.GLEBE_CANOPY.defaultBlockState(), stage, Allele.FRUIT));
            leaf += 6;
        }

        scene.step("root", 100, view, ground(0, 2.5));
        int root = 6;
        for (var pos : List.of(new BlockPos(-1, -1, 2), new BlockPos(0, -1, 2), new BlockPos(-1, -1, 3), new BlockPos(0, -1, 3), new BlockPos(1, -1, 3)))
        {
            grow(scene, root, 30, 60, pos, stage -> cell(GlebeContent.GLEBE_ROOT.defaultBlockState(), stage, Allele.ESSENCE));
            root += 8;
        }
        return scene.build();
    }
}
