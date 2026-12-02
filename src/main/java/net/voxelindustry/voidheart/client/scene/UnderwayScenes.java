package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Blow;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.underway.HatchBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwayKeyEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPalette;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.HatchOpening;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * A district's hatch opened with an Underway key, laid out and drawn back as the game does it. Which pane each blow takes is the game's own choice. The two
 * minutes of the charge and the twelve seconds of the lull are told, not waited out.
 */
final class UnderwayScenes
{
    private static final int LAST = DistrictPos.CELL - 1;
    private static final BlockPos KEY     = new BlockPos(DistrictPos.CELL / 2, 0, DistrictPos.CELL / 2);
    private static final Vec3     KEY_TOP = new Vec3(KEY.getX(), 1.6, KEY.getZ());
    private static final int      DEPTH   = 5;

    private static final int KEY_STEP    = 1;
    private static final int WAVE_STEP   = 3;
    private static final int BREACH_STEP = 4;
    private static final int DEFEND_STEP = 5;
    private static final int REFORM_STEP = 6;
    private static final int OPEN_STEP   = 7;

    private static final int SET_AT    = 24;
    private static final int REFORM_AT = 30;
    private static final int LEAF_TICKS = HatchBalance.LEAF_STAGE_TICKS;

    // From three sides so that no creature hides another
    private static final Vec3 EAST_START  = new Vec3(12.6, 0, 4.6);
    private static final Vec3 WEST_START  = new Vec3(-3.6, 0, 3.4);
    private static final Vec3 NORTH_START = new Vec3(4.3, 0, -4.8);
    private static final Vec3 EAST_PANE   = new Vec3(8.7, 0, 4.6);
    private static final Vec3 WEST_PANE   = new Vec3(-0.7, 0, 3.4);
    private static final Vec3 NORTH_PANE  = new Vec3(4.3, 0, -1.3);
    private static final Vec3 EAST_KEY    = new Vec3(5.2, 0, 4.4);
    private static final Vec3 WEST_KEY    = new Vec3(2.8, 0, 3.6);
    private static final Vec3 NORTH_KEY   = new Vec3(4.3, 0, 2.4);
    private static final Vec3 FRONT       = new Vec3(4, 0.3, LAST + 1.2);

    private UnderwayScenes()
    {
    }

    static Scene key()
    {
        var key = new ItemStack(VoidHeartItems.UNDERWAY_KEY);
        var whole = new SceneView(200, 38, 15, 4.5F, 0.5F, 3.5F);
        var close = new SceneView(200, 30, 8, 4F, 0.9F, 4F);
        var shield = new SceneView(200, 32, 10.5F, 4F, 0.9F, 4F);
        // Turned a little from the key's view, so the camera circles the lit shield as the step begins
        var circling = new SceneView(225, 32, 9, 4F, 0.9F, 4F);
        var below = new SceneView(200, 58, 11, 4F, -1.5F, 4.5F);

        var scene = Scene.builder(id("underway_key"));
        floor(scene);

        var legionary = VoidHeartEntities.LEGIONARY;
        var centurion = VoidHeartEntities.CENTURION;
        var blows = new ArrayList<Blow>();

        scene.step("hatch", 70, whole, new Vec3(4, 0.2, 4));
        for (int u = 0; u <= LAST; u++)
        {
            for (int v = 0; v <= LAST; v++)
                scene.place(0, new BlockPos(u, -1, v), DaedalusPalette.hatchTop(u, v));
        }
        scene.outline(12, scene.next(), new BlockPos(0, -1, 0), new BlockPos(LAST, -1, LAST), Scene.THEME);

        scene.use("key", 100, close, KEY_TOP);
        scene.flight(4, 14, scene.at(SET_AT), key, new Vec3(5.6, 2.4, 6.2), new Vec3(KEY.getX(), 0.7, KEY.getZ()));
        scene.click(20, new Vec3(KEY.getX(), 0.05, KEY.getZ()));
        scene.label(SET_AT + 10, scene.next(), FRONT, Component.translatable("voidheart.scene.underway_key.charge"));

        scene.step("shield", 90, circling, new Vec3(4, 2.2, 4));
        for (int corner = 0; corner < 4; corner++)
            scene.highlight(4, scene.next(), new BlockPos((corner & 1) == 0 ? 0 : LAST, -1, (corner & 2) == 0 ? 0 : LAST));

        scene.step("wave", 150, whole, new Vec3(4, 1, 4));
        // Spaced no closer than HatchBalance.HIT_INTERVAL_TICKS; the sixth puts out the south pane, which none of them faces
        int[] eastBlows = { 44, 80 };
        int[] westBlows = { 56, 94 };
        int[] northBlows = { 68, 110 };
        strikes(scene, blows, WAVE_STEP, eastBlows, EAST_PANE, true);
        strikes(scene, blows, WAVE_STEP, westBlows, WEST_PANE, true);
        strikes(scene, blows, WAVE_STEP, northBlows, NORTH_PANE, true);

        scene.step("breach", 120, shield, KEY_TOP);
        int[] eastKeyBlows = { 40, 80 };
        int[] westKeyBlows = { 52 };
        int[] northKeyBlows = { 66 };
        strikes(scene, blows, BREACH_STEP, eastKeyBlows, EAST_KEY, false);
        strikes(scene, blows, BREACH_STEP, westKeyBlows, WEST_KEY, false);
        strikes(scene, blows, BREACH_STEP, northKeyBlows, NORTH_KEY, false);
        scene.label(36, scene.next(), FRONT, Component.translatable("voidheart.scene.underway_key.blows"));

        scene.step("defend", 100, shield, new Vec3(4, 1, 4));
        int[] falls = { 18, 32, 48 };
        var standing = List.of(EAST_KEY, WEST_KEY, NORTH_KEY);
        for (int index = 0; index < falls.length; index++)
            scene.puff(falls[index] + SceneFrame.DEATH_TICKS, SceneFx.poof(standing.get(index).add(0, 1, 0), new Vec3(0.4, 0.7, 0.4)));

        var keyPoint = Vec3.atLowerCornerOf(KEY);
        var arrives = new Moment(WAVE_STEP, 0);
        scene.creature(arrives, legionary, EAST_START, List.of(
                        new Leg(new Moment(WAVE_STEP, 0), EAST_PANE, 30),
                        new Leg(new Moment(BREACH_STEP, 8), EAST_KEY, 22)),
                keyPoint, moments(WAVE_STEP, eastBlows, BREACH_STEP, eastKeyBlows), new Moment(DEFEND_STEP, falls[0]));
        scene.creature(arrives, legionary, WEST_START, List.of(
                        new Leg(new Moment(WAVE_STEP, 10), WEST_PANE, 24),
                        new Leg(new Moment(BREACH_STEP, 12), WEST_KEY, 22)),
                keyPoint, moments(WAVE_STEP, westBlows, BREACH_STEP, westKeyBlows), new Moment(DEFEND_STEP, falls[1]));
        scene.creature(arrives, centurion, NORTH_START, List.of(
                        new Leg(new Moment(WAVE_STEP, 12), NORTH_PANE, 34),
                        new Leg(new Moment(BREACH_STEP, 10), NORTH_KEY, 28)),
                keyPoint, moments(WAVE_STEP, northBlows, BREACH_STEP, northKeyBlows), new Moment(DEFEND_STEP, falls[2]));

        scene.step("reform", 100, shield, KEY_TOP);
        scene.label(0, scene.next(), FRONT, Component.translatable("voidheart.scene.underway_key.lull"));

        scene.step("open", 130, below, new Vec3(4, -1, 4));
        int laid = LEAF_TICKS * HatchOpening.STAGES + 2;
        for (int stage = 0; stage < HatchOpening.STAGES; stage++)
        {
            int offset = LEAF_TICKS * (stage + 1) + 2;
            for (int v = 1; v < LAST; v++)
            {
                scene.clear(offset, new BlockPos(LAST / 2 - stage, -1, v));
                scene.clear(offset, new BlockPos(LAST / 2 + 1 + stage, -1, v));
            }
        }
        stairs(scene, laid);
        scene.puff(laid, SceneFx.puff(new Vec3(KEY.getX(), 0.6, KEY.getZ())));

        sortBlows(blows);
        var set = new Moment(KEY_STEP, SET_AT);
        scene.key(set, new Moment(OPEN_STEP, laid), KEY, set, new Moment(OPEN_STEP, 0), blows, List.of(new Moment(REFORM_STEP, REFORM_AT)));
        return scene.build();
    }

    private static void sortBlows(List<Blow> blows)
    {
        blows.sort((first, second) -> first.at().step() != second.at().step()
                ? Integer.compare(first.at().step(), second.at().step())
                : Integer.compare(first.at().offset(), second.at().offset()));
    }

    private static void strikes(Scene.Builder scene, List<Blow> blows, int step, int[] offsets, Vec3 from, boolean onShield)
    {
        var key = Vec3.atLowerCornerOf(KEY);
        var toward = new Vec3(from.x - key.x, 0, from.z - key.z).normalize();
        double reach = onShield ? UnderwayKeyEntity.SHIELD_WIDTH / 2 : UnderwayKeyEntity.WIDTH / 2;
        var lands = key.add(toward.scale(reach)).add(0, 1, 0);
        for (int offset : offsets)
        {
            blows.add(new Blow(new Moment(step, offset), from));
            scene.puff(offset, SceneFx.sparks(lands));
        }
    }

    private static List<Moment> moments(int firstStep, int[] first, int secondStep, int[] second)
    {
        var moments = new ArrayList<Moment>();
        for (int offset : first)
            moments.add(new Moment(firstStep, offset));
        for (int offset : second)
            moments.add(new Moment(secondStep, offset));
        return moments;
    }

    /** The district's floor over the Underway's shell, cut away at the stage's edge, and under the hatch the shaft down to its first landing. */
    private static void floor(Scene.Builder scene)
    {
        var shell = VoidHeartBlocks.UNDERWAY_CONCRETE.defaultBlockState();
        for (int y = -DEPTH - 1; y <= -1; y++)
        {
            var ground = y == -1 ? FLOOR.defaultBlockState() : shell;
            scene.floor(-4, -6, 13, -1, y, ground)
                    .floor(-4, DistrictPos.CELL, 13, 11, y, ground)
                    .floor(-4, 0, -1, LAST, y, ground)
                    .floor(DistrictPos.CELL, 0, 13, LAST, y, ground);
        }

        var wall = VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState();
        for (int y = -DEPTH; y <= -2; y++)
        {
            scene.floor(0, 0, LAST, 0, y, wall)
                    .floor(0, LAST, LAST, LAST, y, wall)
                    .floor(0, 1, 0, LAST - 1, y, wall)
                    .floor(LAST, 1, LAST, LAST - 1, y, wall);
        }
        scene.floor(1, 1, LAST - 1, LAST - 1, -DEPTH, VoidHeartBlocks.UNDERWAY_GRATING.defaultBlockState());
        scene.floor(0, 0, LAST, LAST, -DEPTH - 1, shell);
    }

    /** A stair for every block of rise, the top one level with the district's floor. */
    private static void stairs(Scene.Builder scene, int offset)
    {
        var step = VoidHeartBlocks.UNDERWAY_STEEL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        var support = VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState();
        for (int v = 1; v < DEPTH; v++)
        {
            for (int u = 1; u <= 2; u++)
            {
                scene.place(offset + v * 2, new BlockPos(u, -v, v), step);
                for (int y = -DEPTH + 1; y < -v; y++)
                    scene.place(offset + v * 2, new BlockPos(u, y, v), support);
            }
        }
    }
}
