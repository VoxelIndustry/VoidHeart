package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebePotItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.HeadStrike;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.PottedCutting;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * Armed glebes: the gene forced at the bench, heads ripening apart, striking a foe and ripening again, a Sessile clump's great head and a Nourishing one
 * mending its planter; then how each other habit strikes. Last, cuttings potted, set down where no glebe grows, spent and filled again. In each a single foe
 * walks through, falling to the blow that would have killed it.
 */
public final class GlebeArmedScenes
{
    private static final Vec3  HAND  = new Vec3(0, 1.3, 0);
    private static final int   ROSE  = 0xC8485A;
    // A zombie's size
    private static final float FOE_WIDTH  = 0.6F;
    private static final float FOE_HEIGHT = 1.95F;
    private static final float PLAYER_HEIGHT = 1.8F;

    private GlebeArmedScenes()
    {
    }

    private static Vec3 ground(double x, double z)
    {
        return new Vec3(x, 0, z);
    }

    private static BlockState cell(Block habit, int stage, boolean great)
    {
        return habit.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(Allele.LIGHT))
                .setValue(GlebeCellBlock.YIELD, great ? GlebeCellBlock.GREAT : Allele.of(Locus.YIELD).indexOf(Allele.ARMED));
    }

    private static BlockState carpet(int stage)
    {
        return cell(GlebeContent.GLEBE_CARPET, stage, false);
    }

    /** A head letting go at a moment of the step and standing spent from then on, returning when it lands. */
    private static int strike(Scene.Builder scene, int at, BlockPos head, BlockState spent, HeadStrike strike, Vec3 feet, float height)
    {
        var cue = new Scene.Strike(scene.at(at), head, strike, Allele.LIGHT, feet, FOE_WIDTH, height);
        scene.strike(cue);
        scene.place(at, head, spent);
        return at + cue.lands();
    }

    /** The gene forced, heads rising apart, a foe struck by each in turn and felled by a great one, all of them ripening again, and a planter mended. */
    static Scene heads()
    {
        var bench = new BlockPos(1, 0, -2);
        var first = new BlockPos(4, 0, 2);
        var second = new BlockPos(1, 0, 1);
        var great = new BlockPos(-3, 0, 2);
        var mending = new BlockPos(6, 0, -1);
        var player = ground(3.4, -1.3);
        var near = new SceneView(205, 32, 6, 1.8F, 0.6F, -1);
        var field = new SceneView(205, 38, 7.6F, 3.4F, 0.5F, 1.4F);
        var whole = new SceneView(205, 38, 9.5F, 0.8F, 0.3F, 1.4F);
        var left = new SceneView(205, 34, 6.5F, -2, 0.7F, 1.8F);
        var right = new SceneView(205, 34, 5.4F, 5.6F, 0.6F, -0.3F);
        var scene = Scene.builder(id("glebe_armed"))
                .floor(-6, -4, 8, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        var child = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.ARMED, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
        scene.use("forced", 110, near, above(bench, 1.1F));
        scene.place(0, bench, GlebeContent.GRAFTING_BENCH.defaultBlockState());
        scene.flight(6, 12, scene.at(18), new ItemStack(Items.CACTUS), player.add(HAND), above(bench, 1.1F));
        scene.click(16, above(bench, 1.02F));
        scene.puff(60, SceneFx.glint(above(bench, 1.15F)));
        scene.flight(64, 14, scene.at(84), ScionItem.of(child), above(bench, 1.15F), player.add(HAND));

        scene.step("heads", 170, field, above(second, 0.5F));
        var patch = new ArrayList<BlockPos>();
        for (int x = 0; x <= 5; x++)
            for (int z = 0; z <= 3; z++)
                patch.add(new BlockPos(x, 0, z));
        patch.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(new BlockPos(2, 0, 1))));
        for (int index = 0; index < patch.size(); index++)
        {
            scene.place(4 + index * 3, patch.get(index), carpet(0));
            scene.place(30 + index * 3, patch.get(index), carpet(1));
        }
        scene.place(110, second, carpet(2));
        scene.place(122, first, carpet(2));
        scene.highlight(112, scene.next(), second);
        scene.highlight(124, scene.next(), first);
        scene.label(130, scene.next(), ground(3, 4.7), Component.translatable("voidheart.scene.glebe_armed.apart", GlebeBalance.ARMED_SPACING + 1));

        // One foe walks past both heads, then up to the great one
        var thorned = new HeadStrike(Allele.CARPET, Allele.THORNED, false);
        var legs = new ArrayList<Leg>();
        var hurts = new ArrayList<Bout>();
        var comes = ground(8.4, 2.9);
        var byFirst = ground(5.9, 2.7);
        var bySecond = ground(2.7, 2.2);
        var byGreat = ground(-0.9, 2.4);
        scene.step("strike", 150, field, above(first, 0.6F));
        var enters = scene.at(0);
        legs.add(new Leg(scene.at(6), byFirst, 30));
        hurts.add(Bout.hurt(scene.at(strike(scene, 38, first, carpet(1), thorned, byFirst, FOE_HEIGHT))));
        legs.add(new Leg(scene.at(62), bySecond, 38));
        hurts.add(Bout.hurt(scene.at(strike(scene, 102, second, carpet(1), thorned, bySecond, FOE_HEIGHT))));

        scene.step("great", 170, left, above(great, 0.8F));
        var clump = new ArrayList<BlockPos>();
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                clump.add(great.offset(x, 0, z));
        for (int index = 0; index < clump.size(); index++)
        {
            scene.place(2 + index * 2, clump.get(index), carpet(0));
            scene.place(24 + index * 2, clump.get(index), carpet(1));
        }
        var greatHead = cell(GlebeContent.GLEBE_CARPET, 2, true);
        scene.place(60, great, greatHead);
        scene.highlight(62, scene.next(), great);
        legs.add(new Leg(scene.at(70), byGreat, 38));
        var falls = scene.at(strike(scene, 112, great, carpet(1), new HeadStrike(Allele.CARPET, Allele.THORNED, true), byGreat, FOE_HEIGHT));
        scene.creature(enters, EntityTypes.ZOMBIE, comes, legs, player, List.of(), falls, java.util.Map.of(), hurts);

        scene.step("ripen", 140, whole, above(great, 0.9F));
        scene.place(50, first, carpet(2));
        scene.place(66, second, carpet(2));
        scene.place(82, great, greatHead);
        scene.highlight(52, scene.next(), first);
        scene.highlight(68, scene.next(), second);
        scene.highlight(84, scene.next(), great);
        scene.label(24, scene.next(), ground(2.5, 4.9), Component.translatable("voidheart.scene.glebe_armed.seconds",
                (GlebeBalance.RIPE_STEPS - GlebeBalance.GROWN_STEPS) * GlebeBalance.STEP_TICKS / 20));

        // A Nourishing head goes for its planter, wounded, once they come near
        var mended = ground(5.2, 0.2);
        scene.step("temper", 150, right, above(mending, 0.6F));
        for (int x = 0; x <= 1; x++)
            for (int z = -1; z <= 0; z++)
            {
                scene.place(2 + (x - z) * 3, mending.offset(x, 0, z), carpet(0));
                scene.place(22 + (x - z) * 3, mending.offset(x, 0, z), carpet(1));
            }
        scene.place(48, mending, carpet(2));
        scene.highlight(50, scene.next(), mending);
        var walks = List.of(new Leg(scene.at(56), mended, 30));
        strike(scene, 92, mending, carpet(1), new HeadStrike(Allele.CARPET, Allele.NOURISHING, false), mended, PLAYER_HEIGHT);
        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, player, walks, above(bench, 0), List.of(), Moment.NEVER);
        return scene.build();
    }

    /** One foe shot by a stalk across the ground, lashed by a creeper on a wall, struck by a canopy's falling pod, and held and pricked by a root's thicket. */
    static Scene habits()
    {
        var stalk = new BlockPos(-6, 2, -1);
        var creeper = new BlockPos(3, 1, 0);
        var canopy = new BlockPos(0, 3, 1);
        var root = new BlockPos(-4, -1, 2);
        var scene = Scene.builder(id("glebe_armed_habits"))
                .floor(-8, -3, 7, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        var wide = new SceneView(205, 28, 11, 0, 1, 1);
        var wall = new SceneView(215, 24, 7, 3, 1, 1);
        var under = new SceneView(205, 14, 7.5F, 0, 1.7F, 1.4F);
        var surface = new SceneView(215, 28, 7, -3.4F, 0.7F, 2);

        // Everything stands from the start, so nothing springs up behind the foe
        scene.step("stalk", 150, wide, above(stalk, 0.8F));
        var spentStalk = cell(GlebeContent.GLEBE_STALK, 1, false).setValue(GlebeStalkBlock.TOP, true);
        for (int y = 0; y < 2; y++)
            scene.place(2 + y * 4, stalk.atY(y), cell(GlebeContent.GLEBE_STALK, 1, false).setValue(GlebeStalkBlock.TOP, false));
        scene.place(10, stalk, spentStalk);
        scene.place(24, stalk, cell(GlebeContent.GLEBE_STALK, 2, false).setValue(GlebeStalkBlock.TOP, true));
        scene.highlight(26, scene.next(), stalk);

        var clings = GlebeCreeperBlock.FACES.get(Direction.NORTH);
        for (int x = 2; x <= 4; x++)
            for (int y = 0; y <= 2; y++)
            {
                scene.place(0, new BlockPos(x, y, -1), Blocks.COBBLESTONE.defaultBlockState());
                scene.place(4, new BlockPos(x, y, 0), cell(GlebeContent.GLEBE_CREEPER, 1, false).setValue(clings, true));
            }
        for (int y = 0; y < 3; y++)
            scene.place(2 + y, new BlockPos(0, y, 0), GlebeContent.GLEBE_TRUNK.defaultBlockState()
                    .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(Allele.LIGHT)).setValue(GlebeTrunkBlock.TOP, y == 2));
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                scene.place(6, new BlockPos(x, 3, z), cell(GlebeContent.GLEBE_CANOPY, 1, false));
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                scene.place(4, root.offset(x, 0, z), cell(GlebeContent.GLEBE_ROOT, 1, false));
        scene.place(24, creeper, cell(GlebeContent.GLEBE_CREEPER, 2, false).setValue(clings, true));
        scene.place(24, canopy, cell(GlebeContent.GLEBE_CANOPY, 2, false));
        scene.place(24, root, cell(GlebeContent.GLEBE_ROOT, 2, false));

        var legs = new ArrayList<Leg>();
        var hurts = new ArrayList<Bout>();
        var comes = ground(7.4, 2.6);
        var shot = ground(4.9, 2.6);
        var lashed = ground(3.6, 2.6);
        var below = ground(0.2, 2.2);
        var barred = ground(-1.9, 2.5);
        var pricked = ground(-2.65, 2.5);
        legs.add(new Leg(scene.at(50), shot, 30));
        hurts.add(Bout.hurt(scene.at(strike(scene, 84, stalk, spentStalk, new HeadStrike(Allele.STALK, Allele.THORNED, false), shot, FOE_HEIGHT))));

        scene.step("creeper", 110, wall, above(creeper, 0.5F));
        legs.add(new Leg(scene.at(20), lashed, 18));
        hurts.add(Bout.hurt(scene.at(strike(scene, 42, creeper, cell(GlebeContent.GLEBE_CREEPER, 1, false).setValue(clings, true),
                new HeadStrike(Allele.CREEPER, Allele.THORNED, false), lashed, FOE_HEIGHT))));

        scene.step("canopy", 120, under, above(canopy, 0.6F));
        legs.add(new Leg(scene.at(8), below, 36));
        hurts.add(Bout.hurt(scene.at(strike(scene, 50, canopy, cell(GlebeContent.GLEBE_CANOPY, 1, false),
                new HeadStrike(Allele.CANOPY, Allele.THORNED, false), below, FOE_HEIGHT))));

        scene.step("root", 190, surface, above(root, 1));
        var thorned = new HeadStrike(Allele.ROOT, Allele.THORNED, false);
        legs.add(new Leg(scene.at(10), barred, 24));
        scene.place(36, root, cell(GlebeContent.GLEBE_ROOT, 1, false));
        scene.thicket(36, root.above(), false, thorned, Allele.LIGHT);
        legs.add(new Leg(scene.at(70), pricked, 12));
        // It pricks whoever touches it, its head having let go long since
        scene.strike(new Scene.Strike(scene.at(82), root, thorned, Allele.LIGHT, pricked, FOE_WIDTH, FOE_HEIGHT));
        scene.creature(new Moment(0, 30), EntityTypes.ZOMBIE, comes, legs, ground(-8, 2.5), List.of(), scene.at(83), java.util.Map.of(), hurts);
        return scene.build();
    }

    /** A potted stalk through a scene: each stage of its head from the moment it shows, up to the next. */
    private static final class Potted
    {
        private final BlockPos pos;
        private final List<Moment> moments = new ArrayList<>();
        private final List<Integer> stages = new ArrayList<>();
        private static final int WILTED = -1;
        private static final int GONE   = -2;

        private Potted(BlockPos pos)
        {
            this.pos = pos;
        }

        private void show(Moment at, int stage)
        {
            moments.add(at);
            stages.add(stage);
        }

        /** Sets it down, a sprout until it has rooted. */
        private void set(Scene.Builder scene, int at)
        {
            show(scene.at(at), 0);
            show(scene.at(at + GlebeBalance.POT_ROOT_TICKS), 2);
        }

        /** @return when its thorn lands */
        private int strike(Scene.Builder scene, int at, Vec3 feet, boolean last)
        {
            var cue = new Scene.Strike(scene.at(at), pos, new HeadStrike(Allele.STALK, Allele.THORNED, false), Allele.LIGHT, feet, FOE_WIDTH, FOE_HEIGHT, Direction.DOWN);
            scene.strike(cue);
            show(scene.at(at), last ? WILTED : 1);
            return at + cue.lands();
        }

        private void build(Scene.Builder scene)
        {
            for (int i = 0; i < stages.size(); i++)
            {
                int stage = stages.get(i);
                if (stage != GONE)
                    scene.pot(new Scene.Pot(moments.get(i), i + 1 < moments.size() ? moments.get(i + 1) : Moment.NEVER, pos, Direction.DOWN,
                            cell(GlebeContent.GLEBE_STALK, stage == WILTED ? 1 : stage, false).setValue(GlebeStalkBlock.TOP, true), stage == WILTED));
            }
        }
    }

    /** A cutting taken off a stalk's head, set down with two more on stone no glebe grows on, where they hold a foe off until one is spent and filled again. */
    static Scene pots()
    {
        var stalk = new BlockPos(-3, 2, 0);
        var first = new Potted(new BlockPos(2, 0, 0));
        var second = new Potted(new BlockPos(4, 0, -1));
        var third = new Potted(new BlockPos(3, 0, 2));
        var player = ground(-0.6, 1.4);
        var beside = ground(1.1, 1.2);
        var garden = new SceneView(205, 24, 7, -2, 1.3F, 0.6F);
        var hold = new SceneView(205, 32, 7, 2.2F, 0.6F, 0.8F);
        var wide = new SceneView(205, 30, 9.6F, 3.2F, 0.7F, 1);
        var whole = new SceneView(205, 28, 9.4F, 0.2F, 1, 0.8F);
        var strain = Genome.pure(Allele.STALK, Allele.RUNNER, Allele.LIGHT, Allele.ARMED, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
        var filled = GlebePotItem.of(new PottedCutting(strain, GlebeBalance.POT_STRIKES, false));
        var spent = GlebePotItem.of(new PottedCutting(strain, 0, false));
        var ripe = cell(GlebeContent.GLEBE_STALK, 2, false).setValue(GlebeStalkBlock.TOP, true);
        var cut = cell(GlebeContent.GLEBE_STALK, 1, false).setValue(GlebeStalkBlock.TOP, true);
        var scene = Scene.builder(id("walking_garden"))
                .floor(-5, -4, -1, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState())
                .floor(0, -4, 9, 5, -1, Blocks.DEEPSLATE_TILES.defaultBlockState());

        scene.use("cut", 130, garden, above(stalk, 1.1F));
        for (int y = 0; y < 2; y++)
            scene.place(0, stalk.atY(y), cell(GlebeContent.GLEBE_STALK, 1, false).setValue(GlebeStalkBlock.TOP, false));
        scene.place(0, stalk, ripe);
        cutting(scene, 24, stalk, cut, new ItemStack(GlebeContent.GLEBE_POT), filled, player);

        scene.use("root", 170, hold, above(first.pos, 1.3F));
        scene.flight(6, 12, scene.at(18), filled, player.add(HAND), above(first.pos, 0.4F));
        scene.click(16, above(first.pos, 0.2F));
        first.set(scene, 18);
        scene.flight(50, 12, scene.at(62), filled, player.add(HAND), above(second.pos, 0.4F));
        second.set(scene, 62);
        scene.flight(74, 12, scene.at(86), filled, player.add(HAND), above(third.pos, 0.4F));
        third.set(scene, 86);
        scene.label(100, scene.next(), ground(3.5, 4.6), Component.translatable("voidheart.scene.walking_garden.three", GlebeBalance.POTS_STANDING));

        var comes = ground(9.2, 1.6);
        var held = ground(6.4, 1.2);
        var closer = ground(4.9, 0.8);
        var hurts = new ArrayList<Bout>();
        scene.step("strike", 210, wide, above(first.pos, 1.2F));
        var enters = scene.at(0);
        var legs = List.of(new Leg(scene.at(4), held, 34), new Leg(scene.at(60), closer, 40));
        hurts.add(Bout.hurt(scene.at(first.strike(scene, 44, held, false))));
        hurts.add(Bout.hurt(scene.at(second.strike(scene, 54, held, false))));
        hurts.add(Bout.hurt(scene.at(third.strike(scene, 104, closer, false))));
        // Its head is up again as long after as the game takes to raise it
        int again = 44 + GlebeBalance.POT_STRIKE_TICKS;
        first.show(scene.at(again), 2);
        second.show(scene.at(again + 10), 2);
        var falls = scene.at(first.strike(scene, again + 6, closer, true));
        third.show(scene.at(204), 2);
        scene.creature(enters, EntityTypes.ZOMBIE, comes, legs, above(first.pos, 0), List.of(), falls, java.util.Map.of(), hurts);
        scene.label(56, scene.at(again), ground(3.5, 4.6), Component.translatable("voidheart.scene.walking_garden.seconds", GlebeBalance.POT_STRIKE_TICKS / 20));

        scene.use("spent", 170, whole, above(first.pos, 1.1F));
        // The head cut first has ripened again meanwhile
        scene.place(0, stalk, ripe);
        scene.click(30, above(first.pos, 0.6F));
        first.show(scene.at(32), Potted.GONE);
        scene.flight(32, 12, scene.at(46), spent, above(first.pos, 0.4F), beside.add(HAND));
        cutting(scene, 90, stalk, cut, spent, filled, player);
        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, player, List.of(new Leg(scene.at(4), beside, 18), new Leg(scene.at(60), player, 18)), above(stalk, 0), List.of(),
                Moment.NEVER);
        for (var pot : List.of(first, second, third))
            pot.build(scene);
        return scene.build();
    }

    /** A pot used on a head: it takes the cutting and the head stands spent. */
    private static void cutting(Scene.Builder scene, int at, BlockPos head, BlockState left, ItemStack before, ItemStack after, Vec3 player)
    {
        scene.highlight(at - 16, scene.next(), head);
        scene.flight(at, 12, scene.at(at + 14), before, player.add(HAND), above(head, 0.9F));
        scene.click(at + 12, above(head, 0.7F));
        scene.place(at + 14, head, left);
        scene.puff(at + 14, SceneFx.glint(above(head, 1)));
        scene.flight(at + 16, 12, scene.at(at + 32), after, above(head, 0.9F), player.add(HAND));
    }
}
