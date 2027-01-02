package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.TableStage;
import net.voxelindustry.voidheart.client.render.conquest.WarWords;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Cast;
import net.voxelindustry.voidheart.client.scene.ConquestCue.Globe;
import net.voxelindustry.voidheart.client.scene.ConquestCue.March;
import net.voxelindustry.voidheart.client.scene.Scene.Beaming;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Flow;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.Musters;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestFrameBlock;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;
import static net.voxelindustry.voidheart.client.scene.SoldierScenes.SOLDIER;

/** The scenes of conquest: the worlds over a table, a portal onto one, the war fought beyond it and what Firstlight does for it all. */
final class ConquestScenes
{
    private static final BlockPos TABLE = new BlockPos(-1, 0, -1);
    private static final int      SIDE  = 3;
    private static final Vec3     OVER  = new Vec3(0.5, 0.9, 0.5);
    /** Before any scene starts. */
    private static final Moment   LONG  = new Moment(0, -400);

    private static final WorldSpec GREEN  = WorldSpec.of(7, WorldSize.SMALL, Land.VERDANT, People.FEUDAL);
    private static final WorldSpec FROZEN = WorldSpec.of(21, WorldSize.MIDDLING, Land.FROZEN, People.FEUDAL);

    /** Its back to the north, four wide, which lets two through abreast. */
    private static final GateShape RING = new GateShape(new BlockPos(-2, 0, 0), 4, 5, Axis.X);
    private static final BlockPos  CORE = new BlockPos(-3, 2, 0);

    private ConquestScenes()
    {
    }

    private static BlockState tablePart(int x, int z)
    {
        return VoidHeartBlocks.OCULUS_TABLE.defaultBlockState().setValue(BlockStateProperties.WEST, x > 0).setValue(BlockStateProperties.EAST, x < SIDE - 1)
                .setValue(BlockStateProperties.NORTH, z > 0).setValue(BlockStateProperties.SOUTH, z < SIDE - 1);
    }

    private static void table(Scene.Builder scene, BlockPos corner)
    {
        for (int x = 0; x < SIDE; x++)
            for (int z = 0; z < SIDE; z++)
                scene.floor(corner.getX() + x, corner.getZ() + z, corner.getX() + x, corner.getZ() + z, 0, tablePart(x, z));
    }

    private static Change over(Scene.Builder scene, int from, int to, float level)
    {
        return new Change(scene.at(from), scene.at(to), level);
    }

    private static Vec3 center(BlockPos pos)
    {
        return Vec3.atCenterOf(pos);
    }

    private static Vec3 over(int place)
    {
        return TableStage.worldAt(TABLE, SIDE, place);
    }

    private static Vec3 over(Campaign campaign, int territory)
    {
        return TableStage.landAt(TABLE, SIDE, campaign.plan(), territory);
    }

    /** What a lens set in a table sees, calling another world near, sending one off and giving one to a portal. */
    static Scene adrift()
    {
        var near = new SceneView(30, 30, 4.6F, 0.5F, 1, 0.5F);
        var wide = new SceneView(24, 24, 9.5F, 2.2F, 1.8F, 2.2F);
        var ring = new GateShape(new BlockPos(3, 0, 4), 3, 4, Axis.X);
        var core = new BlockPos(4, 4, 4);

        var scene = Scene.builder(id("worlds_adrift"));
        scene.floor(-3, -3, 8, 6, -1, FLOOR.defaultBlockState());
        table(scene, TABLE);
        for (var pos : ring.ring())
            scene.floor(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), pos.getY(), pos.equals(core) ? GateContent.CORE.defaultBlockState() : frame(ring, pos, false));

        scene.use("lens", 90, near, OVER);
        scene.flight(8, 18, scene.at(40), new ItemStack(ConquestContent.DOMINION_LENS), OVER.add(0.9, 1.1, 1.3), OVER);
        scene.click(28, OVER);
        var set = scene.at(38);

        scene.step("adrift", 150, near, over(1));
        var looked = new Beaming(scene.at(50), scene.at(140));
        scene.label(56, scene.at(140), over(1).add(0, 0.55, 0), WarWords.name(FROZEN));

        scene.step("call", 150, near, OVER);
        var calls = EssenceRegistry.STILLNESS;
        scene.link(16, scene.at(100), OVER.add(0, 2, 0), OVER, calls.colour(), Flow.PULSE);
        var poured = List.of(over(scene, 16, 46, 0.5F), over(scene, 60, 100, 1), over(scene, 112, 132, 0));
        var called = scene.at(106);

        scene.use("off", 120, near, over(3));
        scene.sneakClick(36, over(3));
        var off = scene.at(40);

        scene.use("give", 170, wide, over(1));
        scene.click(34, over(1));
        scene.link(40, scene.at(90), over(1), center(core), Scene.THEME, Flow.PULSE);
        var given = scene.at(40);
        frames(scene, 76, ring, core, true);
        scene.conquest(new ConquestCue.Door(LONG, Moment.NEVER, ring, core, FROZEN, scene.at(76), List.of(), Moment.NEVER, List.of()));

        var drift = new Vec3(-1.4, 0.5, 0.5);
        scene.conquest(new ConquestCue.Table(set, Moment.NEVER, TABLE, SIDE, List.of(
                new Globe(0, WorldSpec.of(3, WorldSize.SMALL, Land.ARID, People.GIANTS), set, List.of(), Moment.NEVER, drift),
                new Globe(1, FROZEN, new Moment(set.step(), set.offset() + 14), List.of(looked), given, new Vec3(1.6, 0.4, -1.2)),
                new Globe(2, GREEN, new Moment(set.step(), set.offset() + 30), List.of(), Moment.NEVER, drift),
                new Globe(3, WorldSpec.of(40, WorldSize.SMALL, Land.VOLCANIC, People.WILDS), new Moment(set.step(), set.offset() + 22), List.of(), off, new Vec3(1.2, 0.6, 1)),
                new Globe(4, WorldSpec.of(58, WorldSize.SMALL, Land.FROZEN, People.HOLY), called, List.of(), Moment.NEVER, drift)),
                calls.colour(), poured, null));
        return scene.build();
    }

    /** A brick as a core set in its ring leaves it. */
    private static BlockState frame(GateShape ring, BlockPos pos, boolean lit)
    {
        return GateContent.FRAME.defaultBlockState().setValue(ConquestFrameBlock.INWARD, ring.inward(pos)).setValue(ConquestFrameBlock.LIT, lit);
    }

    private static void frames(Scene.Builder scene, int offset, GateShape ring, BlockPos core, boolean lit)
    {
        for (var pos : ring.ring())
            if (!pos.equals(core))
                scene.place(offset, pos, frame(ring, pos, lit));
    }

    private static void relay(Scene.Builder scene, int offset, BlockPos relay, EssenceType essence, Moment to)
    {
        scene.place(offset, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.link(offset + 8, to, center(relay).add(-2.4, 0.5, 0), center(relay), essence.colour(), Flow.PULSE);
        scene.link(offset + 14, to, center(relay), center(CORE), essence.colour(), Flow.PULSE);
    }

    /** What leads a squad through, gone as it is through itself. */
    private static void skull(Scene.Builder scene, int comes)
    {
        var goes = SoldierScenes.goes(new Vec3(9, 2.5, -3.2), List.of(new Leg(scene.at(comes), new Vec3(0, 2.5, -3.2), 76), new Leg(scene.at(comes + 76), new Vec3(0, 2.5, 0.5), 33)),
                new Vec3(0, 2.5, 40));
        scene.conquest(new ConquestCue.Skull(scene.at(comes), scene.at(comes + 108), List.of(new Change(LONG, LONG, MusterBalance.PIECES)), LONG, List.of(), goes, SoldierScenes.card()));
    }

    /** A portal from its ring to its fall, and a squad going through it. */
    static Scene portal()
    {
        var front = new SceneView(25, 20, 9.5F, 0, 2, 0.5F);
        var close = new SceneView(28, 18, 9, 1.6F, 1.8F, -0.6F);

        var scene = Scene.builder(id("conquest_core"));
        scene.floor(-6, -6, 9, 3, -1, FLOOR.defaultBlockState());

        scene.step("ring", 110, front, center(CORE));
        int laid = 4;
        for (var pos : RING.ring())
            if (!pos.equals(CORE))
                scene.place(laid++, pos, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
        scene.place(laid + 14, CORE, GateContent.CORE.defaultBlockState());
        frames(scene, laid + 24, RING, CORE, false);

        scene.step("opens", 120, front, RING.middle());
        var opens = scene.at(14);
        frames(scene, 14, RING, CORE, true);

        scene.step("feed", 150, front, center(CORE));
        relay(scene, 8, new BlockPos(-5, 0, -2), EssenceRegistry.VOID, Moment.NEVER);
        relay(scene, 18, new BlockPos(-5, 0, 1), GREEN.land().lacks(), Moment.NEVER);
        var steeped = List.of(over(scene, 40, 140, 0.9F), new Change(new Moment(3, 0), new Moment(3, 160), 1.15F));

        scene.step("squad", 210, close, RING.middle());
        var beyond = new ArrayList<Scene.Creature>();
        skull(scene, 4);
        for (int soldier = 0; soldier < 8; soldier++)
        {
            int comes = 14 + soldier / 2 * 24, turns = comes + 76, crossed = turns + 27;
            double x = soldier % 2 == 0 ? 0.9 : -0.9, lane = soldier % 2 == 0 ? -2.3 : -4.1;
            scene.soldier(scene.at(comes), SOLDIER, SoldierScenes.arms(), new Vec3(9, 0, lane),
                    List.of(new Leg(scene.at(comes), new Vec3(x, 0, lane), 76), new Leg(scene.at(turns), new Vec3(x, 0, 1.4), 36)), new Vec3(x, 0, 40),
                    List.of(new Scene.Bout(scene.at(crossed), Moment.NEVER, Scene.Look.UNSEEN)));
            double ends = -8 + soldier / 2 * 1.8;
            beyond.add(Scene.Builder.soldierOf(scene.at(crossed), SOLDIER, SoldierScenes.arms(), new Vec3(-x, 0, -0.1),
                    List.of(new Leg(scene.at(crossed), new Vec3(-x * 1.5, 0, ends), (int) Math.round(-ends * 9))), new Vec3(-x, 0, -20), List.of()));
        }

        scene.use("hold", 130, front, center(CORE));
        scene.click(20, center(CORE).add(0, 0, -0.5));
        int given = 26;
        for (var item : List.of(Items.RAW_IRON, Items.EMERALD, Items.OAK_LOG))
        {
            scene.flight(given, 22, scene.at(118), new ItemStack(item), center(CORE), center(CORE).add(-0.5 + (given - 26) * 0.045, -1.6, -2.4));
            given += 12;
        }

        scene.step("falls", 140, front, RING.middle());
        frames(scene, 36, RING, CORE, false);
        scene.conquest(new ConquestCue.Door(LONG, Moment.NEVER, RING, CORE, GREEN, opens, steeped, scene.at(36), beyond));
        return scene.build();
    }

    /** A whole war as the table tells it, from the first squad on the landing to the world hauled in. */
    static Scene war()
    {
        var whole = new SceneView(30, 36, 4.4F, 0.5F, 0.7F, 0.5F);
        var close = new SceneView(30, 42, 3.4F, 0.5F, 0.7F, 0.5F);
        var campaign = new Campaign(GREEN);
        int[] way = campaign.way();

        var scene = Scene.builder(id("conquest_core_war"));
        scene.floor(-3, -3, 3, 3, -1, FLOOR.defaultBlockState());
        table(scene, TABLE);

        scene.step("landing", 130, close, over(campaign, way[0]));
        var begins = new Moment(0, -30);
        campaign.march(new Moment(0, 10), way[0], 9, List.of());
        campaign.steep(way[0], scene.at(20), scene.at(120));

        scene.step("chain", 150, close, over(campaign, way[1]));
        campaign.march(new Moment(0, 90), way[0], 9, List.of(new March(scene.at(10), scene.at(60), way[1])));
        campaign.steep(way[1], scene.at(64), scene.at(145));

        scene.step("onward", 190, whole, over(campaign, campaign.plan().capital()));
        campaign.takeTheRest(scene, 0, 170);

        scene.step("haul", 130, whole, OVER);
        var pulled = new ArrayList<Change>();
        pulled.add(over(scene, 30, 31, 1));
        pulled.add(over(scene, 31, 121, HaulBalance.SECONDS * 0.35F));

        scene.step("gives", 170, whole, OVER);
        pulled.add(over(scene, 0, 100, HaulBalance.SECONDS));
        pulled.add(over(scene, 100, 160, HaulBalance.SECONDS + 3));
        scene.flight(112, 26, Moment.NEVER, new ItemStack(HaulContent.FIRSTLIGHT, HaulBalance.gives(GREEN.size())), OVER.add(0, 0.3, 0), OVER.add(0, 0.9, 0));

        scene.conquest(new ConquestCue.Table(LONG, Moment.NEVER, TABLE, SIDE, List.of(), 0, List.of(), campaign.war(begins, List.of(), pulled)));
        return scene.build();
    }

    private static void sets(Scene.Builder scene, int offset, Vec3 at, int pieces)
    {
        scene.flight(offset, 18, scene.at(offset + 24), new ItemStack(HaulContent.FIRSTLIGHT, pieces), at.add(0.6, 1.4, -2), at);
        scene.click(offset + 18, at);
    }

    /** What is held of Firstlight from so long after it is set. */
    private static Change held(Scene.Builder scene, int offset, int pieces)
    {
        return new Change(scene.at(offset + 18), scene.at(offset + 42), pieces);
    }

    /** What Firstlight does for the four things it is set in. */
    static Scene daylight()
    {
        var line = new StagedLine(new BlockPos(13, 0, 0), Direction.NORTH, List.of(Station.PRESS, Station.VAT), SOLDIER, List.of(), 60);
        var perch = new BlockPos(0, 0, 0);
        var ring = new GateShape(new BlockPos(-23, 0, 1), 4, 5, Axis.X);
        var core = new BlockPos(-24, 2, 1);
        var table = new BlockPos(-34, 0, -1);
        var campaign = new Campaign(GREEN);

        var scene = Scene.builder(id("borrowed_daylight"));
        scene.floor(-37, -4, 15, 3, -1, FLOOR.defaultBlockState());
        SoldierScenes.line(scene, line);
        SoldierScenes.perch(scene, perch, Direction.WEST);
        for (var pos : ring.ring())
            scene.floor(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), pos.getY(), pos.equals(core) ? GateContent.CORE.defaultBlockState() : frame(ring, pos, true));
        table(scene, table);

        scene.use("drum", 200, new SceneView(-25, 20, 9.5F, 9.5F, 2, 0.5F), center(line.drum()).add(0, 1, 0));
        sets(scene, 50, center(line.drum()).add(0, 0.6, -1.4), Betterment.DRUM.whole());
        scene.conquest(new ConquestCue.Line(LONG, Moment.NEVER, line, List.of(new Change(LONG, LONG, 24), over(scene, 0, 60, 27), over(scene, 60, 200, 37.5F)), List.of(), Moment.NEVER, Moment.NEVER));
        scene.conquest(new ConquestCue.Daylight(LONG, Moment.NEVER, Betterment.DRUM, line.drum(), line.front(), 1, List.of(held(scene, 50, Betterment.DRUM.whole()))));

        scene.use("perch", 200, new SceneView(-30, 22, 12, -5, 1, 0.5F), center(perch).add(0, 1, 0));
        sets(scene, 24, center(perch).add(0, 0.2, -0.4), Betterment.PERCH.whole());
        for (int place = 0; place < MusterBalance.GREATER; place++)
        {
            var stands = MusterRanks.at(perch, Direction.WEST, place);
            boolean more = place >= MusterBalance.MOST;
            var start = more ? stands.add(-4, 0, 0) : stands;
            int comes = 66 + (place - MusterBalance.MOST) * 8;
            scene.soldier(more ? scene.at(comes) : LONG, SOLDIER, SoldierScenes.arms(), start, more ? List.of(new Leg(scene.at(comes), stands, 36)) : List.of(), new Vec3(-4000, 0, 0.5), List.of());
        }
        var skull = new ConquestCue.Skull(LONG, Moment.NEVER, List.of(new Change(LONG, LONG, MusterBalance.PIECES)), Moment.NEVER, List.of(),
                SoldierScenes.goes(new Vec3(0.5, Musters.PERCHED, 0.5), List.of(), new Vec3(-4000, 2, 0.5)), SoldierScenes.card());
        scene.conquest(skull);
        scene.conquest(new ConquestCue.Perch(LONG, Moment.NEVER, perch, Direction.WEST, List.of(), List.of(), skull));
        scene.conquest(new ConquestCue.Daylight(LONG, Moment.NEVER, Betterment.PERCH, perch, Direction.WEST, 1, List.of(held(scene, 24, Betterment.PERCH.whole()))));

        scene.use("core", 200, new SceneView(25, 18, 9, -21, 2, 1), center(core));
        sets(scene, 40, center(core).add(0, 0, -0.6), Betterment.CORE.whole());
        scene.conquest(new ConquestCue.Door(LONG, Moment.NEVER, ring, core, GREEN, LONG, List.of(over(scene, 0, 66, 0.2F), over(scene, 66, 190, 0.95F)), Moment.NEVER, List.of()));
        scene.conquest(new ConquestCue.Daylight(LONG, Moment.NEVER, Betterment.CORE, core, ring.inward(core), 1, List.of(held(scene, 40, Betterment.CORE.whole()))));

        var over = new Vec3(table.getX() + 1.5, 0.9, table.getZ() + 1.5);
        scene.use("table", 210, new SceneView(30, 34, 5, (float) over.x, 0.8F, (float) over.z), over);
        int second = Betterment.LENS.upTo(1), third = Betterment.LENS.upTo(2);
        sets(scene, 20, over.add(0, 0, -1), second);
        scene.label(50, scene.at(104), over.add(0, 1.1, 0), Component.translatable("voidheart.scene.borrowed_daylight.two"));
        sets(scene, 110, over.add(0, 0, -1), third - second);
        scene.label(140, Moment.NEVER, over.add(0, 1.1, 0), Component.translatable("voidheart.scene.borrowed_daylight.three"));
        campaign.holds(LONG, 3);
        scene.conquest(new ConquestCue.Table(LONG, Moment.NEVER, table, SIDE, List.of(), 0, List.of(), campaign.war(LONG, List.of(), List.of())));
        scene.conquest(new ConquestCue.Daylight(LONG, Moment.NEVER, Betterment.LENS, table, Direction.NORTH, SIDE, List.of(held(scene, 20, second), held(scene, 110, third))));
        return scene.build();
    }

    /** What may be poured out over a war, rite by rite. */
    static Scene rites()
    {
        var close = new SceneView(30, 42, 3.4F, 0.5F, 0.7F, 0.5F);
        var campaign = new Campaign(GREEN);
        int[] way = campaign.way();

        var scene = Scene.builder(id("poured_rites"));
        scene.floor(-3, -3, 3, 3, -1, FLOOR.defaultBlockState());
        table(scene, TABLE);

        campaign.holds(LONG, 3);
        campaign.stand(LONG, way[2], 9);
        campaign.defend(way[3], "levy", 8);
        var beside = campaign.beside(way[2], way[3]);
        campaign.defend(beside, "bowman", 6);

        scene.use("lean", 110, new SceneView(30, 36, 4.6F, 0.5F, 0.6F, 0.5F), OVER);
        scene.click(30, OVER);

        var rites = new ArrayList<Cast>();
        int[] on = { way[3], beside, campaign.beside(beside, way[3]), way[2], way[1], way[4 % way.length] };
        int step = 0;
        for (var aid : List.of(Aid.FIERY, Aid.STILLNESS, Aid.SUFFERING, Aid.OFFERING, Aid.VOID, Aid.CONTRAVOID))
        {
            int territory = on[step++];
            scene.step(aid.name().toLowerCase(Locale.ROOT), 120, close, over(campaign, territory));
            scene.link(4, scene.at(22), over(campaign, territory).add(0, 1.6, 0), over(campaign, territory), aid.essence().colour(), Flow.PULSE);
            rites.add(new Cast(scene.at(16), territory, aid, Moment.NEVER));
        }
        scene.step("rests", 110, close, over(campaign, way[3]));
        scene.label(10, Moment.NEVER, over(campaign, way[3]).add(0, 0.5, 0), Component.translatable("voidheart.scene.poured_rites.minutes", Aid.REST / 60));
        scene.conquest(new ConquestCue.Table(LONG, Moment.NEVER, TABLE, SIDE, List.of(), 0, List.of(), campaign.war(LONG, rites, List.of())));
        return scene.build();
    }
}
