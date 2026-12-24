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
 * The Glebe: a weed cut for its scion, planted and spreading over the ground, ripening and reaching a Trellis's build; a graft at the bench; the habits
 * that climb, stand, hang overhead and run under the ground; and what they lend each other, grown in layers.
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

    /** A carpet cell at a stage, fed by the given feed and bearing fruit. */
    private static BlockState carpet(int stage, Allele feed, Allele yield)
    {
        return GlebeContent.GLEBE_CARPET.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(yield));
    }

    /**
     * An ink sac laid beside the parents forcing Dark on the child, the child planted and growing dark beside its Light-fed parent; a Wild strain by
     * water throwing a sport that feeds on it and spreads along it; and a scion burnt to Rogation Ash in a Void Furnace.
     */
    static Scene sport()
    {
        var player = ground(0.5, 4.2);
        var bench = BlockPos.ZERO;
        var near = new SceneView(205, 30, 5, 0.5F, 0.6F, 0.8F);
        var field = new SceneView(205, 42, 9, 1, 0.2F, 1.4F);
        // A channel lies along the far side, for the sport its water calls for
        var grass = Blocks.GRASS_BLOCK.defaultBlockState();
        var scene = Scene.builder(id("glebe_sport"))
                .floor(-4, -2, 4, 5, -1, grass)
                .floor(6, -2, 6, 5, -1, grass)
                .floor(5, -2, 5, -1, -1, grass)
                .floor(5, 4, 5, 5, -1, grass)
                .floor(5, 0, 5, 3, -1, Blocks.WATER.defaultBlockState())
                .floor(5, 0, 5, 3, -2, Blocks.DIRT.defaultBlockState());

        var mother = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
        var father = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.WATER, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED);
        scene.use("mutagen", 70, near, above(bench, 1.1F));
        scene.place(0, bench, GlebeContent.GRAFTING_BENCH.defaultBlockState());
        scene.flight(6, 12, scene.at(18), new ItemStack(net.minecraft.world.item.Items.INK_SAC), player.add(HAND), above(bench, 1.1F));
        scene.click(16, above(bench, 1.02F));
        scene.highlight(20, scene.next(), bench);

        // The child shows Dark at both genes, whichever parent it took after
        var child = Genome.cross(mother, father, new java.util.SplittableRandom(5)).with(Locus.FEED, Allele.DARK, true).with(Locus.FEED, Allele.DARK, false);
        scene.step("graft", 90, near, above(bench, 1.1F));
        scene.puff(50, SceneFx.glint(above(bench, 1.15F)));
        scene.flight(54, 14, scene.at(74), ScionItem.of(child), above(bench, 1.15F), player.add(HAND));

        // Planted beside a Light-fed patch of its mother, it spreads in the dark one's colour
        var plot = new BlockPos(2, 0, 2);
        scene.step("forced", 130, field, above(new BlockPos(2, 0, 1), 0));
        List<BlockPos> light = List.of(new BlockPos(-2, 0, 1), new BlockPos(-1, 0, 1), new BlockPos(-2, 0, 2), new BlockPos(-1, 0, 2), new BlockPos(-2, 0, 0),
                new BlockPos(-1, 0, 0), new BlockPos(0, 0, 2), new BlockPos(0, 0, 1));
        for (var pos : light)
            scene.place(0, pos, carpet(2, Allele.LIGHT, Allele.FRUIT));
        scene.flight(4, 12, scene.at(16), ScionItem.of(child), player.add(HAND), above(plot, 0.1F));
        scene.click(14, above(plot, 0.05F));
        List<BlockPos> dark = List.of(plot, new BlockPos(3, 0, 2), new BlockPos(2, 0, 1), new BlockPos(2, 0, 3), new BlockPos(1, 0, 2), new BlockPos(3, 0, 1),
                new BlockPos(3, 0, 3), new BlockPos(1, 0, 3), new BlockPos(4, 0, 2), new BlockPos(1, 0, 1));
        for (int index = 0; index < dark.size(); index++)
            grow(scene, 16 + index * 8, 24, 60, dark.get(index), stage -> carpet(stage, Allele.DARK, Allele.FRUIT));

        // A Wild strain by water throws a sport that feeds on it: one odd plant, whose kind takes the cells the water reaches
        var turned = new BlockPos(4, 0, 2);
        scene.step("wild", 130, field, above(turned, 0.4F));
        scene.puff(20, SceneFx.glint(above(turned, 0.4F)));
        scene.highlight(20, scene.at(60), turned);
        scene.place(20, turned, carpet(2, Allele.WATER, Allele.FRUIT).setValue(GlebeCellBlock.ODD, true));
        List<BlockPos> taken = List.of(new BlockPos(3, 0, 2), new BlockPos(3, 0, 3), new BlockPos(3, 0, 1), new BlockPos(2, 0, 2));
        for (int index = 0; index < taken.size(); index++)
            scene.place(40 + index * 16, taken.get(index), carpet(2, Allele.WATER, Allele.FRUIT));

        // A scion burnt on void energy leaves Rogation Ash, a mutagen of its own
        var furnace = new BlockPos(-2, 0, -1);
        scene.use("ash", 110, near, above(furnace, 0.6F));
        var cold = net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent.VOID_FURNACE.defaultBlockState()
                .setValue(net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceBlock.FACING, Direction.SOUTH);
        scene.place(0, furnace, cold);
        scene.flight(6, 12, scene.at(18), ScionItem.of(mother), player.add(HAND), above(furnace, 0.6F));
        scene.click(16, above(furnace, 0.5F));
        scene.place(18, furnace, cold.setValue(net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceBlock.FLAME,
                net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceBlock.Flame.VOID));
        scene.place(80, furnace, cold);
        scene.flight(84, 14, scene.at(104), new ItemStack(GlebeContent.ROGATION_ASH), above(furnace, 0.6F), player.add(HAND));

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
        {
            // Only the column's last segment wears the crown
            var segment = GlebeContent.GLEBE_STALK.defaultBlockState().setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, y == 2);
            grow(scene, 6 + y * 14, 30, 0, new BlockPos(2, y, 0), stage -> cell(segment, stage, Allele.GLOW));
        }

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

    private static BlockState fedBy(Allele feed, BlockState cell)
    {
        return cell.setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed));
    }

    /**
     * Sprouts of a Water strain waiting away from a channel until a root brings its water inland under them, a Dark strain growing by day under a canopy,
     * and a creeper climbing a stalk where there is no wall, binding what grows beside it.
     */
    static Scene storeys()
    {
        var wide = new SceneView(205, 34, 10, 1, 0.3F, 1.6F);
        var grass = Blocks.GRASS_BLOCK.defaultBlockState();
        var scene = Scene.builder(id("glebe_storeys"))
                .floor(-4, -2, 4, 5, -1, grass)
                .floor(6, -2, 6, 5, -1, grass)
                .floor(5, -2, 5, 0, -1, grass)
                .floor(5, 5, 5, 5, -1, grass)
                .floor(5, 1, 5, 4, -1, Blocks.WATER.defaultBlockState())
                .floor(5, 1, 5, 4, -2, Blocks.DIRT.defaultBlockState());

        List<BlockPos> inland = List.of(new BlockPos(-1, 0, 3), new BlockPos(-2, 0, 3), new BlockPos(-1, 0, 2), new BlockPos(-2, 0, 2), new BlockPos(-3, 0, 3));
        scene.step("dry", 70, wide, above(inland.getFirst(), 0.2F));
        for (var pos : inland)
            scene.place(0, pos, fedBy(Allele.WATER, carpet(0)));
        scene.highlight(16, scene.next(), inland.getFirst());

        scene.step("root", 170, wide, ground(1.5, 3));
        int at = 4;
        for (int x = 4; x >= -3; x--)
        {
            for (int z = 2; z <= 3; z++)
                grow(scene, at + (z - 2) * 4, 18, 90, new BlockPos(x, -1, z),
                        stage -> fedBy(Allele.WATER, cell(GlebeContent.GLEBE_ROOT.defaultBlockState(), stage, Allele.NOTHING)));
            at += 9;
        }
        for (int index = 0; index < inland.size(); index++)
        {
            scene.place(80 + index * 6, inland.get(index), fedBy(Allele.WATER, carpet(1)));
            scene.place(125 + index * 6, inland.get(index), fedBy(Allele.WATER, carpet(2)));
        }

        var trunk = GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(Allele.LIGHT));
        scene.step("canopy", 150, new SceneView(205, 20, 9, 2, 1.2F, 0.6F), ground(2.5, 1.5));
        for (int y = 0; y < 3; y++)
            scene.place(2, new BlockPos(2, y, 0), trunk.setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, y == 2));
        int leaf = 2;
        for (var pos : List.of(new BlockPos(2, 3, 0), new BlockPos(1, 3, 0), new BlockPos(3, 3, 0), new BlockPos(2, 3, 1), new BlockPos(2, 3, -1),
                new BlockPos(1, 3, 1), new BlockPos(3, 3, 1), new BlockPos(1, 3, -1), new BlockPos(3, 3, -1)))
        {
            grow(scene, leaf, 24, 90, pos, stage -> cell(GlebeContent.GLEBE_CANOPY.defaultBlockState(), stage, Allele.FRUIT));
            leaf += 4;
        }
        int shaded = 50;
        for (var pos : List.of(new BlockPos(2, 0, 1), new BlockPos(1, 0, 1), new BlockPos(3, 0, 1), new BlockPos(1, 0, 0), new BlockPos(3, 0, 0)))
        {
            grow(scene, shaded, 26, 60, pos, stage -> fedBy(Allele.DARK, cell(GlebeContent.GLEBE_CARPET.defaultBlockState(), stage, Allele.GLOW)));
            shaded += 7;
        }

        scene.step("creeper", 150, new SceneView(205, 24, 8, -1.5F, 0.9F, 0.8F), ground(-1.5, 0.5));
        for (int y = 0; y < 3; y++)
        {
            var segment = GlebeContent.GLEBE_STALK.defaultBlockState().setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, y == 2);
            scene.place(0, new BlockPos(-2, y, 0), cell(segment, 1, Allele.NOTHING));
        }
        List<BlockPos> beside = List.of(new BlockPos(-1, 0, 1), new BlockPos(-3, 0, 1));
        for (var pos : beside)
            scene.place(0, pos, carpet(1));
        int climbs = 8;
        for (int y = 0; y < 3; y++)
        {
            for (var side : List.of(Direction.NORTH, Direction.WEST))
            {
                var pos = new BlockPos(-2, y, 0).relative(side.getOpposite());
                grow(scene, climbs, 26, 0, pos, stage -> cell(GlebeContent.GLEBE_CREEPER.defaultBlockState(), stage, Allele.NOTHING)
                        .setValue(GlebeCreeperBlock.FACES.get(side), true));
                climbs += 9;
            }
        }
        for (var pos : beside)
            scene.highlight(80, scene.next(), pos);
        return scene.build();
    }

    private static final int BOWER_LEAVES = 0xD8586A;

    /** A canopy cell of a temper's strain, which shows nothing of it. */
    private static BlockState leaves(int stage)
    {
        return cell(GlebeContent.GLEBE_CANOPY.defaultBlockState(), stage, Allele.NOTHING);
    }

    private static void stalk(Scene.Builder scene, int at, int grows, int ripens, BlockPos foot, Allele yield)
    {
        for (int y = 0; y < 3; y++)
        {
            var segment = GlebeContent.GLEBE_STALK.defaultBlockState().setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock.TOP, y == 2);
            var pos = foot.above(y);
            if (grows == 0)
                scene.place(at, pos, cell(segment, 2, yield));
            else
                grow(scene, at + y * 8, grows, ripens, pos, stage -> cell(segment, stage, yield));
        }
    }

    /**
     * A bower raised round a Trellis: its floor under its leaves, its stalks, the Trellis blooming, someone resting there as their hold on the void loosens,
     * then the same garden over stalks in sap, its dew spent on an athanor, a creeper adding to it and a pool of black blood hurrying it on.
     */
    static Scene bower()
    {
        var wide = new SceneView(205, 26, 10, 0.5F, 1, 1);
        var close = new SceneView(205, 24, 7.5F, 1.5F, 0.9F, 1);
        var trellis = new BlockPos(1, 0, 1);
        var bare = GlebeContent.TRELLIS.defaultBlockState();
        var scene = Scene.builder(id("glebe_bower"))
                .floor(-5, -3, 6, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        scene.step("floor", 150, wide, ground(-2, 0.5));
        scene.place(0, trellis, bare);
        scene.highlight(10, scene.at(40), trellis);
        var trunk = GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(Allele.LIGHT));
        var under = new BlockPos(-2, 0, 0);
        for (int y = 0; y < 2; y++)
            scene.place(4, under.above(y), trunk.setValue(net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock.TOP, y == 1));
        int at = 4;
        for (int out = 0; out <= 2; out++)
        {
            for (int x = -4; x <= 0; x++)
                for (int z = -1; z <= 2; z++)
                {
                    var over = new BlockPos(x, 2, z);
                    if (Math.max(Math.abs(x - under.getX()), Math.abs(z - under.getZ())) != out)
                        continue;
                    grow(scene, at, 24, 70, over, GlebeScenes::leaves);
                    if (x != under.getX() || z != under.getZ())
                        grow(scene, at + 30, 26, 76, over.below(2), stage -> fedBy(Allele.DARK, carpet(stage, Allele.DARK, Allele.NOTHING)));
                    at += 2;
                }
        }

        var stalks = List.of(new BlockPos(3, 0, 0), new BlockPos(3, 0, 2));
        scene.step("stalks", 130, close, above(trellis, 0.5F));
        for (var foot : stalks)
            stalk(scene, 4, 24, 64, foot, Allele.FRUIT);
        var lent = bare.setValue(net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.BLOOM, net.voxelindustry.voidheart.common.content.glebe.BowerBloom.HUNGRY);
        scene.place(92, trellis, lent);
        scene.puff(92, SceneFx.poof(above(trellis, 0.6F), new Vec3(0.3, 0.3, 0.3)));

        scene.step("rest", 130, wide, ground(-1.5, 1.5));
        var enters = scene.at(0);
        var comes = scene.at(6);
        scene.reach(44, scene.next(), new Vec3(-0.8, 0.05, 1.6), 1.2F, BOWER_LEAVES);

        var steeping = bare.setValue(net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.BLOOM,
                net.voxelindustry.voidheart.common.content.glebe.BowerBloom.THORNED);
        var dew = net.voxelindustry.voidheart.common.content.glebe.TrellisBlock.DEW;
        scene.step("dew", 170, wide, above(trellis, 0.8F));
        for (var foot : stalks)
            stalk(scene, 0, 0, 0, foot, Allele.SAP);
        for (int drops = 0; drops <= 3; drops++)
            scene.place(drops * 22, trellis, steeping.setValue(dew, drops));
        var athanor = new BlockPos(-1, 0, 4);
        scene.place(30, athanor, net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.ATHANOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        scene.highlight(80, scene.at(120), athanor);
        var goes = scene.at(10);
        scene.place(120, trellis, steeping.setValue(dew, 2));
        scene.puff(120, SceneFx.poof(above(athanor, 1.2F), new Vec3(0.25, 0.3, 0.25)));

        scene.step("creeper", 120, close, above(stalks.getFirst(), 1));
        int climbs = 6;
        for (int y = 0; y < 3; y++)
        {
            for (var side : List.of(Direction.NORTH, Direction.WEST))
            {
                var pos = stalks.getFirst().above(y).relative(side.getOpposite());
                grow(scene, climbs, 22, 50, pos, stage -> cell(GlebeContent.GLEBE_CREEPER.defaultBlockState(), stage, Allele.NOTHING)
                        .setValue(GlebeCreeperBlock.FACES.get(side), true));
                climbs += 6;
            }
        }
        scene.puff(100, SceneFx.poof(above(trellis, 0.6F), new Vec3(0.3, 0.3, 0.3)));

        scene.step("feed", 110, wide, ground(-2, 1));
        for (int x = -4; x <= 0; x++)
            for (int z = -1; z <= 2; z++)
                if (x != under.getX() || z != under.getZ())
                    scene.place(20 + (x + 4) * 5 + (z + 1) * 3, new BlockPos(x, 0, z), fedBy(Allele.BLOOD, carpet(2, Allele.BLOOD, Allele.NOTHING)));
        scene.place(60, trellis, steeping.setValue(dew, 3));
        scene.place(85, trellis, steeping.setValue(dew, 4));
        scene.creature(enters, EntityTypes.PLAYER, ground(1.5, 4.8), List.of(new Scene.Leg(comes, ground(-0.8, 1.6), 30), new Scene.Leg(goes, ground(0.9, 4.6), 30)),
                above(athanor, 0.5F), List.of(), Scene.Moment.NEVER);
        return scene.build();
    }
}
