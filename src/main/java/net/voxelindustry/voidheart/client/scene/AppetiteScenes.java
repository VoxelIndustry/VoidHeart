package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * The outer rings of a Ravenous tool's appetite, shown on its upgrade screen and with Loyal Tools: the maw sealing what flows beside its bite, ores scented
 * through the walls of the hole, and the second mouth eating on down a held tunnel. Every bite is a square of radius 1 and depth 2, struck at the front of a
 * body that faces the viewer from the south.
 */
public final class AppetiteScenes
{
    public static final Identifier RESEARCH = id("loyal_tools");

    /** The upgrades with a scene, in the order of the research's tabs. */
    private static final List<AppetiteUpgrade> SHOWN = List.of(AppetiteUpgrade.SEALING_MAW, AppetiteUpgrade.ORE_SCENT, AppetiteUpgrade.SECOND_MOUTH);

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final int        DEPTH = 2;
    /** Ticks between a bite's rings, its middle first. */
    private static final int        RING_TICKS = 5;
    /** Ticks between the second mouth's layers while held. */
    private static final int        LAYER_TICKS = 12;
    private static final Vec3       BLOCK_DUST  = new Vec3(0.4, 0.4, 0.4);

    private AppetiteScenes()
    {
    }

    /** The tab of the research's scenes that shows this upgrade, if any does. */
    public static Optional<Integer> sceneOf(AppetiteUpgrade upgrade)
    {
        int index = SHOWN.indexOf(upgrade);
        return index < 0 ? Optional.empty() : Optional.of(index);
    }

    /**
     * Water and lava open to the sky above the stone, one behind the bite and one beside it, turned to cobblestone as the bite takes the blocks they touch.
     */
    static Scene sealing()
    {
        var whole = new SceneView(205, 34, 9, 0.5F, 1.4F, -1F);
        var scene = Scene.builder(id("appetite_sealing"));
        scene.floor(-4, -5, 4, 3, -1, FLOOR.defaultBlockState());

        var water = List.of(new BlockPos(-1, 2, -2), new BlockPos(0, 2, -2), new BlockPos(1, 2, -2));
        var lava = List.of(new BlockPos(2, 2, -1), new BlockPos(2, 2, 0));

        scene.step("body", 60, whole, new Vec3(0.5, 2.9, -1.5));
        for (int x = -2; x <= 2; x++)
            for (int y = 0; y <= 2; y++)
                for (int z = -3; z <= 0; z++)
                    scene.place(0, new BlockPos(x, y, z), STONE);
        for (var pos : water)
            scene.place(0, pos, Blocks.WATER.defaultBlockState());
        for (var pos : lava)
            scene.place(0, pos, Blocks.LAVA.defaultBlockState());
        for (var pos : water)
            scene.highlight(14, scene.next(), pos);
        for (var pos : lava)
            scene.highlight(14, scene.next(), pos);

        scene.use("bite", 70, whole, new Vec3(0.5, 1.5, 1));
        scene.click(10, new Vec3(0.5, 1.5, 1));
        int done = bite(scene, 14, new BlockPos(0, 1, 0), 1);
        for (var pos : water)
            seal(scene, done, pos, Blocks.COBBLESTONE.defaultBlockState());
        for (var pos : lava)
            seal(scene, done, pos, Blocks.COBBLESTONE.defaultBlockState());

        scene.step("sealed", 80, whole, new Vec3(0.5, 2.5, -1.5));
        scene.label(8, scene.next(), new Vec3(0.5, 3.6, -2), Component.translatable("voidheart.scene.appetite_sealing.cobble"));
        return scene.build();
    }

    /**
     * A bite into a wide body with three ores buried round it, none touching the hole or the air: once it is eaten they show through the stone, to the one
     * who bit alone.
     */
    static Scene scent()
    {
        var front = new SceneView(200, 24, 12, 0.5F, 2.2F, -1.5F);
        var scene = Scene.builder(id("appetite_scent"));
        scene.floor(-6, -6, 6, 3, -1, FLOOR.defaultBlockState());

        var ores = List.of(new BlockPos(-3, 2, -1), new BlockPos(3, 3, -2), new BlockPos(0, 2, -3));
        var oreStates = List.of(Blocks.IRON_ORE.defaultBlockState(), Blocks.GOLD_ORE.defaultBlockState(), Blocks.DIAMOND_ORE.defaultBlockState());

        scene.use("bite", 70, front, new Vec3(0.5, 2.5, 1));
        for (int x = -4; x <= 4; x++)
            for (int y = 0; y <= 4; y++)
                for (int z = -4; z <= 0; z++)
                    scene.place(0, new BlockPos(x, y, z), STONE);
        for (int index = 0; index < ores.size(); index++)
            scene.place(0, ores.get(index), oreStates.get(index));
        scene.click(10, new Vec3(0.5, 2.5, 1));
        bite(scene, 14, new BlockPos(0, 2, 0), 1);

        scene.step("scent", 120, front, Vec3.atCenterOf(ores.get(1)));
        for (var ore : ores)
        {
            scene.seeThrough(0, scene.next(), Vec3.atCenterOf(ore), 1.1F);
            scene.highlight(4, scene.next(), ore);
        }
        // From the hole's side out along the stone's front edge, as far as the scent reaches, clear of the ores
        scene.measure(20, scene.next(), new Vec3(-1, 5.2, 1), new Vec3(-1 - AppetiteBalance.SCENT_REACH, 5.2, 1),
                Component.translatable("voidheart.scene.within", AppetiteBalance.SCENT_REACH), Scene.THEME);
        return scene.build();
    }

    /**
     * A long slab of stone as tall as a bite, eaten into a trench a layer at a time while the attack is held after the first bite, until the mouth's reach
     * runs out short of its end.
     */
    static Scene mouth()
    {
        int reach = AppetiteBalance.MOUTH_REACH;
        int length = reach + DEPTH;
        var side = new SceneView(235, 40, 21, 0.5F, 1.4F, -length / 2F);
        var scene = Scene.builder(id("appetite_mouth"));
        scene.floor(-4, -length - 2, 4, 3, -1, FLOOR.defaultBlockState());

        scene.use("bite", 60, side, new Vec3(0.5, 1.5, 1));
        for (int x = -2; x <= 2; x++)
            for (int y = 0; y <= 2; y++)
                for (int z = -length + 1; z <= 0; z++)
                    scene.place(0, new BlockPos(x, y, z), STONE);
        scene.click(10, new Vec3(0.5, 1.5, 1));
        bite(scene, 14, new BlockPos(0, 1, 0), 1);
        // Held from the first bite to the last layer
        scene.label(14, new Scene.Moment(2, 0), new Vec3(0.5, 3.4, 1.5), Component.translatable("voidheart.scene.appetite_mouth.held"));

        int layers = reach / DEPTH - 1;
        scene.step("deeper", 30 + LAYER_TICKS * layers, side, new Vec3(0.5, 2.5, -reach / 2F));
        for (int layer = 1; layer <= layers; layer++)
            bite(scene, LAYER_TICKS * layer, new BlockPos(0, 1, -DEPTH * layer), 0);

        scene.step("stop", 90, side, new Vec3(0.5, 2.5, -reach + 0.5F));
        scene.measure(10, scene.next(), new Vec3(0.5, 3.3, 1), new Vec3(0.5, 3.3, 1 - reach),
                Component.translatable("voidheart.scene.within", reach), Scene.THEME);
        return scene.build();
    }

    /**
     * Takes a square bite of radius 1 and depth 2 into the body's front at {@code middle}, its middle block {@code firstRing} ticks before the rest, and
     * gives when the last block went.
     */
    private static int bite(Scene.Builder scene, int at, BlockPos middle, int firstRing)
    {
        int last = at;
        for (int dz = 0; dz < DEPTH; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    var pos = middle.offset(dx, dy, -dz);
                    boolean first = dx == 0 && dy == 0 && dz == 0;
                    int when = at + (first ? 0 : firstRing * RING_TICKS) + dz * RING_TICKS;
                    scene.clear(when, pos);
                    last = Math.max(last, when);
                }
            }
            scene.puff(at + firstRing * RING_TICKS + dz * RING_TICKS, SceneFx.poof(Vec3.atCenterOf(middle.offset(0, 0, -dz)), new Vec3(1.2, 1.2, 0.4)));
        }
        return last;
    }

    private static void seal(Scene.Builder scene, int at, BlockPos pos, BlockState state)
    {
        scene.place(at, pos, state);
        scene.puff(at, SceneFx.poof(Vec3.atCenterOf(pos), BLOCK_DUST));
    }

    static List<Supplier<Scene>> scripts()
    {
        return List.of(AppetiteScenes::sealing, AppetiteScenes::scent, AppetiteScenes::mouth);
    }
}
