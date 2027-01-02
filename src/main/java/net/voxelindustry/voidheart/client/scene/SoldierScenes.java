package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Skull;
import net.voxelindustry.voidheart.client.scene.Scene.Beaming;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Flow;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.factory.HookRailBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.Ranks;
import net.voxelindustry.voidheart.common.content.conquest.factory.SoldierScoreItem;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.muster.Departure;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchBlock;
import net.voxelindustry.voidheart.common.content.conquest.muster.PunchCard;
import net.voxelindustry.voidheart.common.content.conquest.muster.Roll;
import net.voxelindustry.voidheart.common.content.conquest.muster.WaymarkBlock;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/** The scenes of soldiers: the line they are made on and the squads they leave in. */
final class SoldierScenes
{
    static final AbominationDesign SOLDIER = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(AbominationPart.HORNS, AbominationPart.SPINES),
            Set.of(), Calling.SOLDIER, 4).withShape(BodyShape.BIPED);
    /** How long a soldier takes over a block. */
    private static final int WALK = 9;

    private static final BlockPos      DRUM     = new BlockPos(13, 0, 0);
    private static final List<Station> STATIONS = List.of(Station.PRESS, Station.VAT, Station.ARMS, Station.ARMOURY, Station.KILN);

    private static final BlockPos PERCH = new BlockPos(6, 0, 0);
    private static final int      SQUAD = MusterBalance.LEAST;
    /** How far along its road the squad is held up, with a pair right at the corner, as two on either side of it would crowd its inner file. */
    static final double           HALTS = 17.6;

    private SoldierScenes()
    {
    }

    static Map<EquipmentSlot, ItemStack> arms()
    {
        return Map.of(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD), EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
    }

    private static void block(Scene.Builder scene, BlockPos pos, BlockState state)
    {
        scene.floor(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), pos.getY(), state);
    }

    /** Every block of a line, its drum and the rail between its stations. */
    static void line(Scene.Builder scene, StagedLine line)
    {
        station(scene, line.drum(), FactoryContent.SCORE_DRUM, Station.DRUM, line.front());
        var along = line.along();
        for (int i = 0; i < line.stations().size(); i++)
        {
            var station = line.stations().get(i);
            station(scene, line.foot(i), FactoryContent.block(station), station, line.front());
            var rail = FactoryContent.HOOK_RAIL.defaultBlockState().setValue(HookRailBlock.RUN, HookRailBlock.Run.of(along, along.getOpposite()));
            for (int back = 2; back < StagedLine.APART - 1; back++)
                block(scene, line.foot(i).relative(along, -back).above(StationGeometry.RAIL_ROW), rail);
        }
    }

    private static void station(Scene.Builder scene, BlockPos foot, StationBlock block, Station station, Direction front)
    {
        for (int part = 0; part < StationGeometry.parts(station); part++)
            block(scene, foot.offset(StationGeometry.offset(part, front)), block.defaultBlockState().setValue(StationBlock.FRONT, front).setValue(block.partProperty(), part));
    }

    private static Change beaten(Scene.Builder scene, int from, int to, int beat)
    {
        return new Change(scene.at(from), scene.at(to), beat);
    }

    /** A station's work on the first body from its coming in to its going on, the middle of it hurried through. */
    private static void work(Scene.Builder scene, StagedLine line, List<Change> beaten, int station, int ends)
    {
        int into = line.comesInto(station), done = line.doneWith(station);
        int starts = Math.min(into + 5, done), slows = Math.max(starts, done - 3);
        beaten.add(beaten(scene, 4, 30, into));
        beaten.add(beaten(scene, 30, 74, starts));
        beaten.add(beaten(scene, 74, ends - 34, slows));
        beaten.add(beaten(scene, ends - 34, ends, done + 1));
    }

    private static SceneView at(StagedLine line, int station)
    {
        var foot = line.foot(station);
        return new SceneView(-25, 16, 7.5F, foot.getX() + 0.5F, 2, 0.5F);
    }

    /** A line from its drum to the door of its kiln, and one soldier all the way along it. */
    static Scene line()
    {
        var given = HeldArms.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.SHIELD));
        var line = new StagedLine(DRUM, Direction.NORTH, STATIONS, SOLDIER, List.of(given, given, given), 260);
        int kiln = STATIONS.size() - 1;
        var door = line.foot(kiln);
        var wide = new SceneView(-25, 24, 22.5F, 0.6F, 1.8F, 0.5F);

        var scene = Scene.builder(id("abomination_factory"));
        scene.floor(-21, -4, 15, 3, -1, FLOOR.defaultBlockState());
        line(scene, line);
        var beaten = new ArrayList<Change>();

        scene.step("line", 120, wide, Vec3.atCenterOf(line.foot(2).above(3)));

        var drum = Vec3.atCenterOf(DRUM).add(0, 1, 0);
        scene.use("drum", 130, new SceneView(-25, 18, 7.5F, DRUM.getX() - 1.5F, 2, 0.5F), drum);
        scene.flight(8, 18, scene.at(44), SoldierScoreItem.of(SOLDIER), drum.add(-0.4, 1.6, -3), drum.add(0, 0, -1));
        scene.click(30, drum.add(0, 0, -1.5));
        beaten.add(beaten(scene, 50, 110, 3));

        scene.step("press", 150, at(line, 0), Vec3.atCenterOf(line.foot(0).above(2)));
        work(scene, line, beaten, 0, 140);
        scene.step("vat", 150, at(line, 1), Vec3.atCenterOf(line.foot(1).above(1)));
        work(scene, line, beaten, 1, 140);
        scene.step("arms", 170, at(line, 2), Vec3.atCenterOf(line.foot(2).above(2)));
        work(scene, line, beaten, 2, 160);
        scene.step("armoury", 150, at(line, 3), Vec3.atCenterOf(line.foot(3).above(2)));
        work(scene, line, beaten, 3, 140);

        scene.step("kiln", 210, new SceneView(-35, 20, 11, door.getX() - 4.4F, 1.6F, 0.5F), Vec3.atCenterOf(door.above(1)));
        work(scene, line, beaten, kiln, 110);
        var opens = scene.at(106);
        var inside = Vec3.atBottomCenterOf(door).add(0, StationGeometry.HEARTH / 16D, 0);
        var step = Vec3.atBottomCenterOf(door).add(-Ranks.DOORSTEP, 0, 0);
        var post = Ranks.at(door, Direction.WEST, 0);
        scene.soldier(opens, SOLDIER, arms(), inside, List.of(new Leg(scene.at(124), step, 26), new Leg(scene.at(150), post, (int) (post.distanceTo(step) * WALK))), post.add(-9, 0, 0),
                List.of());
        scene.conquest(new ConquestCue.Line(new Moment(0, -400), Moment.NEVER, line, beaten, moulds(SOLDIER), opens, scene.at(190)));

        scene.step("fed", 170, wide, Vec3.atCenterOf(line.foot(1).above(1)));
        beaten.add(beaten(scene, 0, 170, line.doneWith(kiln) + 12));
        int laid = 6;
        var flesh = AmalgamationOrganTile.essenceOf(SOLDIER.form());
        for (var essence : List.of(flesh, EssenceRegistry.SUFFERING, flesh))
        {
            int station = (laid - 6) / 14;
            var relay = line.foot(station).offset(0, 0, -3);
            scene.place(laid, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
            scene.link(laid + 10, Moment.NEVER, Vec3.atCenterOf(relay).add(0.8, 0.2, -3), Vec3.atCenterOf(relay), essence.colour(), Flow.PULSE);
            scene.link(laid + 16, Moment.NEVER, Vec3.atCenterOf(relay), Vec3.atCenterOf(line.foot(station).above()).add(0, 0, -1.5), essence.colour(), Flow.PULSE);
            laid += 14;
        }
        return scene.build();
    }

    static List<ItemStack> moulds(AbominationDesign design)
    {
        return design.parts().stream().map(part -> MakingIngredients.reagent(design, part)).toList();
    }

    static void perch(Scene.Builder scene, BlockPos foot, Direction front)
    {
        var perch = MusterContent.PERCH.defaultBlockState().setValue(PerchBlock.FRONT, front);
        block(scene, foot, perch.setValue(PerchBlock.HALF, DoubleBlockHalf.LOWER));
        block(scene, foot.above(), perch.setValue(PerchBlock.HALF, DoubleBlockHalf.UPPER));
    }

    static Scene.Creature goes(Vec3 start, List<Leg> legs, Vec3 faces)
    {
        return Scene.Builder.soldierOf(new Moment(0, -400), SOLDIER, Map.of(), start, legs, faces, List.of());
    }

    static long card()
    {
        return PunchCard.punch(Doctrine.PLAIN, new Roll(List.of(new Roll.Entry(SOLDIER, SQUAD))), 1);
    }

    private static BlockState mark(float yaw, boolean walked)
    {
        return MusterContent.WAYMARK.defaultBlockState().setValue(WaymarkBlock.POINTS, RotationSegment.convertToSegment(yaw)).setValue(WaymarkBlock.LIT, walked);
    }

    /** A squad called before its perch, its skull cast, its road laid, and all of it gone along that road but for what bars it. */
    static Scene muster()
    {
        var before = new Moment(0, -400);
        var front = Direction.WEST;
        var near = new SceneView(-30, 20, 10, 2.5F, 1.4F, 0.5F);
        var road = new SceneView(-30, 30, 17, -2, 0.5F, 3);
        var held = new SceneView(-30, 26, 14, -8, 1, 5.5F);
        var turn = new BlockPos(-8, 0, 0);
        var last = new BlockPos(-8, 0, 15);
        var ways = List.of(Vec3.atBottomCenterOf(PERCH), Vec3.atBottomCenterOf(turn), Vec3.atBottomCenterOf(last));

        var scene = Scene.builder(id("the_muster"));
        scene.floor(-12, -4, 12, 18, -1, FLOOR.defaultBlockState());
        perch(scene, PERCH, front);
        var lies = Vec3.atCenterOf(PERCH).add(0, 1.4, 0);

        scene.use("perch", 130, near, lies);
        scene.click(30, Vec3.atCenterOf(PERCH).add(-0.4, 0.6, -0.4));
        scene.label(44, scene.at(124), lies.add(0, 0.9, 0), Component.translatable("voidheart.scene.the_muster.asks", SQUAD));

        scene.step("cast", 220, near, lies);
        var pieces = new ArrayList<Change>();
        var bones = new ArrayList<Change>(List.of(new Change(before, before, MusterBalance.BONES * 2)));
        var leads = new ArrayList<Change>(List.of(new Change(before, before, MusterBalance.LEADS * 2)));
        int[] comes = new int[SQUAD];
        var falls = new Moment[SQUAD];
        for (int i = 0; i < SQUAD; i++)
        {
            comes[i] = 4 + i * 12;
            falls[i] = scene.at(comes[i]);
            int stands = comes[i] + 100;
            pieces.add(new Change(scene.at(stands), scene.at(stands + 8), i + 1));
            if (i < MusterBalance.BONES)
                bones.add(new Change(scene.at(stands), scene.at(stands + 1), MusterBalance.BONES * 2 - i - 1));
            else
                leads.add(new Change(scene.at(stands), scene.at(stands + 1), MusterBalance.LEADS * 2 - (i - MusterBalance.BONES) - 1));
        }

        scene.use("road", 150, road, Vec3.atCenterOf(turn));
        scene.place(24, turn, mark(0, false));
        scene.click(22, Vec3.atBottomCenterOf(turn));
        scene.link(34, scene.at(146), Vec3.atBottomCenterOf(PERCH).add(0, 0.1, 0), Vec3.atBottomCenterOf(turn).add(0, 0.1, 0), Scene.THEME, Flow.PULSE);
        scene.click(62, Vec3.atBottomCenterOf(last));
        scene.place(64, last, mark(0, false));
        scene.link(74, scene.at(146), Vec3.atBottomCenterOf(turn).add(0, 0.1, 0), Vec3.atBottomCenterOf(last).add(0, 0.1, 0), Scene.THEME, Flow.PULSE);

        scene.step("leaves", 230, road, lies);
        var departs = scene.at(6);
        var bars = List.of(new BlockPos(-9, 0, 6), new BlockPos(-8, 0, 6), new BlockPos(-7, 0, 6), new BlockPos(-9, 1, 6), new BlockPos(-8, 1, 6), new BlockPos(-7, 1, 6),
                new BlockPos(-10, 0, 6), new BlockPos(-6, 0, 6), new BlockPos(-8, 2, 6));
        int falling = 20;
        for (var bar : bars)
            scene.place(falling++, bar, Blocks.MOSSY_COBBLESTONE.defaultBlockState());

        scene.step("barred", 210, held, Vec3.atCenterOf(bars.get(4)));
        scene.label(8, scene.at(64), Vec3.atCenterOf(bars.get(4)).add(0, 2.4, 0), Component.translatable("voidheart.muster.wait.blocked"));
        int cleared = 52;
        for (var bar : bars.reversed())
            scene.clear(cleared++, bar);
        var resumes = scene.at(74);

        var march = new StagedMarch(PERCH, front, SQUAD, ways, HALTS, departs, resumes);
        scene.place(74 + march.reaches(ways.get(0).distanceTo(ways.get(2)), 0) - march.reaches(HALTS, 0), last, mark(0, true));
        for (int i = 0; i < SQUAD; i++)
        {
            var place = MusterRanks.at(PERCH, front, i);
            var start = new Vec3(11.5, 0, MusterRanks.side(i) * 3.4 + 0.5);
            var beside = new Vec3(5.6, 0, MusterRanks.side(i) * 3.4 + 0.5);
            var legs = new ArrayList<Leg>();
            int first = Mth.ceil(beside.distanceTo(start) * 6);
            legs.add(new Leg(falls[i], beside, first));
            legs.add(new Leg(new Moment(falls[i].step(), falls[i].offset() + first), place, 100 - first));
            legs.addAll(march.soldier(i));
            scene.soldier(falls[i], SOLDIER, arms(), start, legs, facing(march), List.of());
        }
        var skull = new Skull(before, Moment.NEVER, pieces, departs, List.of(new Beaming(new Moment(departs.step(), departs.offset() + Departure.MARCH + march.reaches(HALTS, 0)), resumes)),
                goes(march.perched(), march.head(), facing(march).add(0, 2, 0)), card());
        scene.conquest(skull);
        scene.conquest(new ConquestCue.Perch(before, Moment.NEVER, PERCH, front, bones, leads, skull));
        return scene.build();
    }

    /** So far off along the front that it turns everybody the same way. */
    private static Vec3 facing(StagedMarch march)
    {
        return Vec3.atBottomCenterOf(march.perch()).add(march.front().getUnitVec3().scale(4000));
    }
}
