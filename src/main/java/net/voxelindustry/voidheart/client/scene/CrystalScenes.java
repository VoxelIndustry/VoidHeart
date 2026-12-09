package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Flow;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Pour;
import net.voxelindustry.voidheart.client.scene.Scene.Role;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile.Source;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryBlock;
import net.voxelindustry.voidheart.common.energy.grid.PylonBundle;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.pearl.CoalescingPress;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import net.voxelindustry.voidheart.common.energy.pearl.PearlBalance;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.client.scene.EnergyScenes.AZURIUM;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.FIERY;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.GROUND;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.LEY;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.blocks;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.bundle;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.center;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.ground;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * How the advanced crystals are made: a Boundless Memoriam grown on thought, a Collapsing Rubrum Pearl grown on its chain, superfluid azurium poured
 * into a ripe one, and essence pressed by a ringed one into matter. Hours of growth are shown in seconds, and the numbers written over them are read from the game's own.
 */
final class CrystalScenes
{
    // Where a cradle's bed lies, for what sinks into it
    private static final float BED = 0.3F;

    private CrystalScenes()
    {
    }

    private static List<Change> rises(Moment from, Moment to, float level)
    {
        return List.of(new Change(from, to, level));
    }

    private static List<Change> at(Moment at, float level)
    {
        return List.of(new Change(at, at, level));
    }

    /** A pearl's choir works out its tremor from the lowest position among its pearls, as PearlChoir does. */
    private static BlockPos root(List<BlockPos> pearls)
    {
        return pearls.stream().min((first, second) -> Long.compare(first.asLong(), second.asLong())).orElseThrow();
    }

    /**
     * A cradle of memoriam beside the repository, drinking its owner's stored knowledge, the Boundless Memoriam it gives and the column it is pressed into.
     */
    static Scene boundless()
    {
        var repository = BlockPos.ZERO;
        // Kept within the repository's reach however small the server sets it
        int radius = Knowledge.columnRadius();
        var cradle = new BlockPos(Math.min(4, radius), 0, 1);
        // The one pressed stands clear on the north and east, the sides the views look at
        int west = -Math.min(3, radius);
        var column = new BlockPos(west + 1, 0, 1);
        var cluster = List.of(new BlockPos(west, 0, 0), new BlockPos(west, 0, 1), new BlockPos(west, 0, 2), column);
        var tablet = new Vec3(0.5, 1.06, 0.5);
        var bed = new Vec3(cradle.getX() + 0.5, cradle.getY() + BED, cradle.getZ() + 0.5);
        var over = above(cradle, 1.6F);

        var whole = new SceneView(20, 36, 13, 1, 0.5F, 1);
        var reach = new SceneView(20, 50, radius * 2.4F, 0.5F, 0, 0.5F);
        var close = new SceneView(30, 34, 7, cradle.getX() - 1, 0.6F, cradle.getZ());
        var press = new SceneView(30, 30, 6, column.getX() + 0.5F, 0.8F, column.getZ() + 0.5F);

        var scene = Scene.builder(id("boundless_memoriam"))
                .floor(-radius - 1, -radius - 1, radius + 1, radius + 1, -1, FLOOR.defaultBlockState());

        var full = VoidHeartBlocks.KNOWLEDGE_COLUMN.defaultBlockState().setValue(KnowledgeColumnBlock.NORTH_EAST, true)
                .setValue(KnowledgeColumnBlock.SOUTH_WEST, true).setValue(KnowledgeColumnBlock.SOUTH_EAST, true);

        scene.step("repository", 120, reach, center(repository));
        scene.place(6, repository, VoidHeartBlocks.KNOWLEDGE_REPOSITORY.defaultBlockState().setValue(KnowledgeRepositoryBlock.FACING, Direction.NORTH));
        for (int index = 0; index < cluster.size(); index++)
            scene.place(14 + index * 4, cluster.get(index), full);
        scene.outline(36, scene.next(), repository.offset(-radius, 0, -radius), repository.offset(radius, 0, radius), Scene.THEME);
        scene.measure(44, scene.next(), new Vec3(0.5, GROUND, 0.5), new Vec3(radius + 0.5, GROUND, 0.5), blocks(radius), Scene.THEME);

        int laid = 24;
        var seeded = new Moment(1, laid);
        scene.use("seed", 100, close, center(cradle));
        scene.place(6, cradle, CrystalContent.CRYSTAL_CRADLE.defaultBlockState());
        scene.link(4, Moment.NEVER, new Vec3(cradle.getX() + 0.5, GROUND, -radius), new Vec3(cradle.getX() + 0.5, GROUND, radius + 1), LEY, Flow.PULSE);
        scene.label(10, scene.next(), new Vec3(cradle.getX() + 0.5, 0.6, cradle.getZ() - 2.5), Component.translatable("voidheart.scene.ley_line"));
        scene.flight(8, 14, scene.at(laid), new ItemStack(VoidHeartItems.MEMORIAM_SHARD, CradleBalance.THOUGHT_WORTH), above(cradle, 2.6F), above(cradle, 0.6F));
        scene.click(18, above(cradle, 0.5F));

        int grows = 20;
        int grown = 150;
        var thinking = new Moment(2, grows);
        var harvested = new Moment(3, 24);
        scene.step("thought", 170, whole, bed.lerp(tablet, 0.5));
        scene.particles(grows, scene.at(grown), SceneFx.thought(tablet, bed));
        scene.label(grows + 10, scene.next(), over, Component.translatable("voidheart.scene.boundless_memoriam.drink", Math.round(CradleBalance.KNOWLEDGE_PER_WORTH)));
        scene.cradle(seeded, harvested, cradle, CrystalKind.MEMORIAM, at(seeded, CradleBalance.THOUGHT_WORTH),
                rises(thinking, scene.at(grown), CradleBalance.THOUGHT_WORTH), Source.THOUGHT, thinking, scene.at(grown));

        var memoriam = new ItemStack(BoundlessContent.BOUNDLESS_MEMORIAM);
        var hand = above(cradle, 2.2F);
        var pressed = new Moment(4, 30);
        scene.use("harvest", 90, close, center(cradle));
        scene.click(16, above(cradle, 0.5F));
        // Gone as the next step takes it on from the hand, so the two are never shown at once
        scene.flight(harvested.offset(), 16, scene.next(), memoriam, above(cradle, 0.6F), hand);
        scene.label(harvested.offset() + 16, scene.next(), hand.add(0, 0.6, 0), Component.translatable("voidheart.scene.boundless_memoriam.fold",
                CradleBalance.THOUGHT_WORTH));

        // The north-east column's north face
        var face = new Vec3(column.getX() + 0.75, 0.9, column.getZ());
        scene.use("column", 140, press, center(column));
        // From where the harvest left it, over to the column's face
        scene.flight(0, 24, pressed, memoriam, hand, face.add(0, 0.2, -0.5));
        scene.click(pressed.offset() - 6, face);
        scene.place(pressed.offset(), column, KnowledgeColumnBlock.withBoundless(full, 1, true));
        scene.highlight(pressed.offset(), scene.next(), column);

        return scene.build();
    }

    /**
     * A seed shed by a burning reactor, kindled, hung under a chain and fed until it ripens, quicker among others of its kind.
     */
    static Scene pearls()
    {
        var core = new BlockPos(-5, 1, 1);
        var top = new Vec3(core.getX() + 0.5, core.getY() + 2.15, core.getZ() + 0.5);
        var reactorPylon = new BlockPos(-8, 0, 4);
        var first = new BlockPos(4, 2, 0);
        var spots = List.of(first, new BlockPos(4, 2, 1), new BlockPos(4, 2, 2), new BlockPos(2, 2, 0), new BlockPos(2, 2, 1), new BlockPos(2, 2, 2));
        var choir = root(spots);
        var pylon = new BlockPos(7, 0, 4);
        var relay = new BlockPos(4, 0, -3);
        var collector = new BlockPos(4, 0, -6);

        var furnace = new SceneView(30, 30, 8, core.getX() + 0.5F, 1.8F, core.getZ() + 0.5F);
        var kindle = new SceneView(30, 26, 5, -1, 1.6F, 0.5F);
        var hang = new SceneView(30, 22, 6, first.getX() + 0.5F, 2.5F, first.getZ() + 0.5F);
        var feed = new SceneView(35, 34, 15, 3.5F, 1, -0.5F);
        var gallows = new SceneView(30, 26, 9, 3.5F, 2.2F, 1F);

        var scene = Scene.builder(id("collapsing_rubrum_pearl"))
                .floor(-10, -8, 9, 7, -1, FLOOR.defaultBlockState());
        gallows(scene, 4, 0, 3, 2, 4);

        scene.step("reactor", 110, furnace, top);
        EnergyScenes.reactorShell(scene, 0, core);
        scene.place(0, reactorPylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        scene.place(0, reactorPylon.above(), bundle(PylonBundle.LARGE));
        // Lit from before the scene starts, so it is already burning hard
        scene.actor(0, Moment.NEVER, core, Role.REACTOR, new Moment(0, -200), center(reactorPylon.above()), FIERY, 1);
        int shed = 50;
        var seed = new ItemStack(PearlContent.FRACTAL_RUBRUM_SEED);
        var kindled = new ItemStack(PearlContent.KINDLED_FRACTAL_SEED);
        scene.flight(shed, 12, new Moment(1, 0), seed, center(core).add(0, 0.6, 0), top);
        scene.puff(shed + 12, SceneFx.sparks(top));

        var forge = new Vec3(-1, 1.6, 0.5);
        scene.step("kindle", 110, kindle, forge);
        scene.flight(0, 20, scene.at(56), seed, top, forge);
        scene.particles(30, scene.at(56), SceneFx.flame(forge.add(0, -0.3, 0), 0.15));
        scene.flight(56, 0, new Moment(2, 0), kindled, forge, forge);
        scene.label(60, scene.next(), forge.add(0, 0.7, 0), Component.translatable("voidheart.scene.collapsing_rubrum_pearl.forge"));

        var hung = new Moment(2, 30);
        var fed = new Moment(3, 40);
        var ripe = new Moment(5, 30);
        scene.use("hang", 90, hang, above(first, 1));
        scene.flight(0, 22, hung, kindled, forge, above(first, 0.5F));
        scene.click(24, above(first, 0.6F));
        scene.place(hung.offset(), first, PearlContent.HANGING_RUBRUM_PEARL.defaultBlockState());

        var choirFrom = new Moment(4, 0);
        scene.step("feed", 160, feed, above(first, 0.5F));
        scene.place(8, collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        scene.actor(8, Moment.NEVER, collector, Role.COLLECTOR);
        scene.place(14, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.flight(14, 12, scene.at(34), new ItemStack(Items.LAVA_BUCKET), above(collector, 2.6F), above(collector, 1.4F));
        scene.click(26, above(collector, 1));
        scene.link(34, Moment.NEVER, center(collector), center(relay), FIERY, Flow.PULSE);
        scene.link(fed.offset(), Moment.NEVER, center(relay), center(first), FIERY, Flow.PULSE);
        scene.place(20, pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        scene.place(26, pylon.above(), bundle(PylonBundle.MEDIUM));
        scene.reach(30, scene.next(), ground(pylon), PylonBundle.MEDIUM.radius(), AZURIUM);
        scene.label(70, scene.next(), above(first, 1.3F), Component.translatable("voidheart.scene.hours", PearlBalance.ALONE_HOURS));

        // Pearls ripening in each other's company: twice as fast once the choir is full
        float alone = 0.4F;
        scene.step("choir", 200, gallows, above(first, 0.8F));
        var growths = new ArrayList<List<Change>>();
        growths.add(List.of(new Change(fed, choirFrom, alone), new Change(choirFrom, ripe, 1)));
        for (int index = 1; index < spots.size(); index++)
        {
            int at = 10 + index * 14;
            var pos = spots.get(index);
            scene.flight(at - 12, 10, scene.at(at), kindled, above(pos, 1.6F), above(pos, 0.5F));
            scene.place(at, pos, PearlContent.HANGING_RUBRUM_PEARL.defaultBlockState());
            scene.link(at + 4, Moment.NEVER, center(relay), center(pos), FIERY, Flow.PULSE);
            growths.add(List.of(new Change(scene.at(at + 6), ripe, 1 - alone * 0.5F)));
        }
        scene.label(100, scene.next(), above(spots.get(4), 1.4F), Component.translatable("voidheart.scene.collapsing_rubrum_pearl.choir_label", PearlBalance.MAX_CHOIR,
                (int) PearlBalance.REACH, Math.round(PearlBalance.ALONE_HOURS / PearlBalance.FULL_BOOST)));

        var picked = new Moment(5, 40);
        scene.use("pick", 100, gallows, above(first, 0.5F));
        scene.click(36, above(first, 0.5F));
        scene.clear(picked.offset(), first);
        scene.flight(picked.offset(), 16, Moment.NEVER, new ItemStack(PearlContent.COLLAPSING_RUBRUM_PEARL), above(first, 0.5F),
                new Vec3(first.getX() + 0.5, 1.2, first.getZ() - 1.5));

        for (int index = 0; index < spots.size(); index++)
        {
            var pos = spots.get(index);
            var from = index == 0 ? hung : new Moment(4, 10 + index * 14);
            var to = index == 0 ? picked : Moment.NEVER;
            var joins = index == 0 ? new Moment(4, 24) : new Moment(4, 10 + index * 14 + 6);
            scene.pearl(from, to, pos, growths.get(index), index == 0 ? fed : joins, Moment.NEVER, choir, joins, List.of(), List.of(), Moment.NEVER, null);
        }
        return scene.build();
    }

    /**
     * A ripe pearl answered by a cradle of azurium beside it, wound with a ring, and the ring drawn off into a tesseract.
     */
    static Scene superfluid()
    {
        var pearl = new BlockPos(2, 2, 0);
        var cradle = new BlockPos(5, 0, -2);
        var hand = new Vec3(3.2, 1.8, -1.2);

        var hung = new SceneView(30, 22, 6, pearl.getX() + 0.5F, 2.2F, pearl.getZ() + 0.5F);
        var near = new SceneView(30, 28, 7, 3.5F, 1.4F, -0.8F);
        var draw = new SceneView(30, 22, 6, 3, 2, -0.5F);

        var scene = Scene.builder(id("superfluid_azurium"))
                .floor(-2, -5, 8, 3, -1, FLOOR.defaultBlockState());
        gallows(scene, 4, 0, 1, 2);

        scene.step("pearl", 70, hung, above(pearl, 0.6F));
        scene.place(0, pearl, PearlContent.HANGING_RUBRUM_PEARL.defaultBlockState());

        int laid = 30;
        var seeded = new Moment(1, laid);
        scene.use("cradle", 110, near, center(cradle));
        scene.place(8, cradle, CrystalContent.CRYSTAL_CRADLE.defaultBlockState());
        scene.measure(12, scene.next(), center(pearl), center(cradle), Component.translatable("voidheart.scene.within", (int) SuperfluidBalance.REACH),
                AZURIUM);
        scene.flight(10, 14, scene.at(laid), new ItemStack(VoidHeartBlocks.LARGE_AZURIUM_BUNDLE), above(cradle, 2.4F), above(cradle, 0.6F));
        scene.click(24, above(cradle, 0.5F));

        int pours = 20;
        int poured = 200;
        var pouring = new Moment(2, pours);
        var stops = new Moment(2, poured);
        int worth = BundleSize.LARGE.worth();
        // What the bundle pours, against all the pearl holds, as the game counts it
        float ring = worth * (float) SuperfluidBalance.SHARD_UNITS / SuperfluidBalance.PEARL_CAPACITY;
        scene.step("pour", 230, near, center(pearl).lerp(center(cradle), 0.5));
        scene.label(pours + 20, scene.next(), above(cradle, 1.6F), Component.translatable("voidheart.scene.superfluid_azurium.rate",
                SuperfluidBalance.SHARD_UNITS / SuperfluidBalance.POUR_PER_TICK / 1200));
        scene.cradle(seeded, stops, cradle, CrystalKind.AZURIUM, List.of(new Change(seeded, seeded, worth), new Change(pouring, stops, 0)),
                List.of(new Change(seeded, seeded, worth), new Change(pouring, stops, 0)), Source.POURING, pouring, stops);

        var draws = new Moment(3, 36);
        scene.use("draw", 110, draw, above(pearl, 0.5F));
        scene.flight(0, 16, Moment.NEVER, new ItemStack(SuperfluidContent.TESSERACT), hand.add(0, 1.2, 0), hand);
        scene.click(30, above(pearl, 0.5F));

        var rings = List.of(new Change(pouring, stops, ring), new Change(draws, new Moment(draws.step(), draws.offset() + HangingPearlTile.DRAW_TICKS), 0));
        scene.pearl(new Moment(0, 0), Moment.NEVER, pearl, at(new Moment(0, 0), 1), Moment.NEVER, Moment.NEVER,
                null, Moment.NEVER, rings, List.of(new Pour(cradle, pouring, stops)), draws, hand);
        return scene.build();
    }

    /**
     * A ripe, ringed pearl over a Boundless Vessel, pressing the Fiery a relay brings it through its lens until a ring unwinds to bind it onto the vessel.
     */
    static Scene coalescence()
    {
        var pearl = new BlockPos(2, 3, 0);
        var vessel = new BlockPos(2, 0, 0);
        int below = pearl.getY() - vessel.getY();
        var relay = new BlockPos(2, 0, -3);
        var collector = new BlockPos(2, 0, -6);
        var empty = CoalescenceContent.BOUNDLESS_VESSEL.defaultBlockState();
        var fill = VesselFill.FIERY;
        float ring = (float) SuperfluidBalance.RING_UNITS / SuperfluidBalance.PEARL_CAPACITY;

        var hung = new SceneView(30, 22, 7, 2.5F, 2.4F, 0.5F);
        var under = new SceneView(30, 24, 7, 2.5F, 1.6F, 0.5F);
        var feed = new SceneView(30, 30, 9, 2.5F, 1.4F, -2F);

        var scene = Scene.builder(id("coalescence"))
                .floor(-2, -8, 6, 3, -1, FLOOR.defaultBlockState());
        gallows(scene, 5, 0, 1, 2);

        scene.step("pearl", 80, hung, above(pearl, 0.6F));
        scene.place(0, pearl, PearlContent.HANGING_RUBRUM_PEARL.defaultBlockState());

        int stood = 26;
        scene.use("vessel", 110, under, center(vessel));
        scene.flight(6, 16, scene.at(stood), new ItemStack(CoalescenceContent.BOUNDLESS_VESSEL), above(vessel, 2), above(vessel, 0.4F));
        scene.click(20, above(vessel, 0));
        scene.place(stood, vessel, empty);
        scene.outline(stood + 8, scene.next(), vessel.above(), pearl.below(), Scene.THEME);
        scene.label(stood + 14, scene.next(), new Vec3(vessel.getX() - 0.6, 1.5, vessel.getZ() + 0.5),
                Component.translatable("voidheart.scene.coalescence.air", 1, PearlBalance.VESSEL_REACH - 1));

        int presses = 70;
        var binds = new Moment(3, 24);
        scene.step("press", 190, feed, center(pearl).lerp(center(vessel), 0.5));
        scene.place(8, collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        scene.actor(8, Moment.NEVER, collector, Role.COLLECTOR);
        scene.place(14, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.flight(14, 12, scene.at(34), new ItemStack(Items.LAVA_BUCKET), above(collector, 2.6F), above(collector, 1.4F));
        scene.click(26, above(collector, 1));
        scene.link(34, Moment.NEVER, center(collector), center(relay), FIERY, Flow.PULSE);
        scene.link(42, binds, center(relay), center(pearl), FIERY, Flow.PULSE);
        scene.lens(presses - 14, binds, pearl, below, fill.color(), empty);
        scene.label(presses, scene.next(), new Vec3(pearl.getX() - 0.6, pearl.getY() + 1.4, pearl.getZ() + 0.5), Component.translatable("voidheart.scene.coalescence.amount", CoalescingPress.AMOUNT));

        scene.step("bind", 130, under, center(vessel));
        scene.place(binds.offset(), vessel, empty.setValue(BoundlessVesselBlock.FILL, fill));
        scene.highlight(binds.offset(), scene.next(), vessel);
        scene.puff(binds.offset(), SceneFx.sparks(above(vessel, 0.5F)));
        scene.label(binds.offset() + 10, scene.next(), above(vessel, 1.3F), new ItemStack(CoalescenceContent.coalesced(fill)).getHoverName());

        var rings = List.of(new Change(new Moment(0, 0), new Moment(0, 0), ring * 2),
                new Change(binds, new Moment(binds.step(), binds.offset() + HangingPearlTile.DRAW_TICKS), ring));
        scene.pearl(new Moment(0, 0), Moment.NEVER, pearl, at(new Moment(0, 0), 1), Moment.NEVER, Moment.NEVER, null, Moment.NEVER, rings, List.of(),
                Moment.NEVER, null);
        return scene.build();
    }

    /**
     * A beam of voidstone at height beam reaching north from a post at postZ, along each of the rows given, with a chain hanging a block from it over
     * every spot from fromZ to just short of the post. Pearls hang under the chains, two blocks under the beam. The post stands south, behind them from
     * where the views look.
     */
    private static void gallows(Scene.Builder scene, int beam, int fromZ, int postZ, int... rows)
    {
        var post = VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState();
        BlockState chain = Blocks.IRON_CHAIN.defaultBlockState();
        for (int x : rows)
        {
            for (int y = 0; y < beam; y++)
                scene.floor(x, postZ, x, postZ, y, post);
            scene.floor(x, fromZ, x, postZ, beam, post);
            for (int z = fromZ; z < postZ; z++)
                scene.floor(x, z, x, z, beam - 1, chain);
        }
    }
}
