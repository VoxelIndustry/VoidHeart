package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Beaming;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Feed;
import net.voxelindustry.voidheart.client.scene.Scene.Flow;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Role;
import net.voxelindustry.voidheart.client.scene.Scene.Stained;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryMouthBlock;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryPartBlock;
import net.voxelindustry.voidheart.common.energy.grid.PylonBundle;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.client.scene.EnergyScenes.FIERY;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.bundle;
import static net.voxelindustry.voidheart.client.scene.EnergyScenes.center;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/** The scenes of Astra Husbandry: a nursery raised and its seed kindled, then its star bred. Both stand on the layout the lance itself checks. */
final class StarScenes
{
    /** The mouth lies in the ground, whose top is at 0. */
    private static final BlockPos LANCE = new BlockPos(0, NurseryLayout.HEIGHT - 1, 0);
    private static final Vec3     GLASS = new Vec3(0.5, -0.1, 0.5);
    /** How far the ground reaches round the lance. */
    private static final int      LAND  = 7;

    // From over a corner, where the star shows between two ribs
    private static final SceneView WHOLE = new SceneView(45, 34, 13.5F, 0.5F, 1.6F, 0.5F);
    private static final SceneView MOUTH = new SceneView(45, 58, 8.5F, 0.5F, 0, 0.5F);

    private StarScenes()
    {
    }

    /** The ground round the rim, and the floor of the hole. */
    private static void ground(Scene.Builder scene)
    {
        int rim = NurseryLayout.REACH, hole = rim - 1;
        var stone = FLOOR.defaultBlockState();
        scene.floor(-LAND, -LAND, LAND, -rim - 1, -1, stone);
        scene.floor(-LAND, rim + 1, LAND, LAND, -1, stone);
        scene.floor(-LAND, -rim, -rim - 1, rim, -1, stone);
        scene.floor(rim + 1, -rim, LAND, rim, -1, stone);
        scene.floor(-hole, -hole, hole, hole, -2, stone);
    }

    /** What each of its blocks shows once the nursery stands. */
    private static BlockState formed(NurseryLayout.Placed placed)
    {
        var block = (NurseryPartBlock) NurseryContent.block(placed.part().kind());
        return block.defaultBlockState().setValue(block.spot(), placed.part().spot()).setValue(NurseryPartBlock.FACING, placed.side());
    }

    private static BlockState mouth(int spot, int glow)
    {
        return NurseryContent.NURSERY_MOUTH.defaultBlockState().setValue(NurseryMouthBlock.SPOT, spot).setValue(NurseryMouthBlock.GLOW, glow);
    }

    private static BlockPos sluice(int corner)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var offset = NurseryLayout.part(NurseryLayout.Kind.SLUICE, 1).offset(side);
            if (NurseryLayout.corner(offset.getX(), offset.getZ()) == corner)
                return LANCE.offset(offset);
        }
        throw new IllegalArgumentException("No corner " + corner);
    }

    /** Raises a nursery, hangs a seed in it and kindles it, its beam faltering once on the way. */
    static Scene kindling()
    {
        // Either side of it as it is seen, where its ribs hide neither
        var pylon = new BlockPos(-5, 0, -5);
        var relay = new BlockPos(4, 0, 4);
        var collector = new BlockPos(4, 0, 7);
        var tended = new SceneView(45, 36, 15, 0, 1.4F, 1.5F);

        var scene = Scene.builder(id("ad_astra"));
        ground(scene);

        scene.step("rim", 100, WHOLE, new Vec3(0.5, 0, 0.5));
        placeEach(scene, NurseryLayout.Kind.SLUICE, 8, 4);
        placeEach(scene, NurseryLayout.Kind.KERB, 26, 2);

        scene.step("ribs", 100, WHOLE, new Vec3(0.5, 3, 0.5));
        placeEach(scene, NurseryLayout.Kind.RIB, 8, 2);

        int hung = 26, stands = 38;
        scene.use("lance", 110, WHOLE, center(LANCE));
        scene.flight(6, 16, scene.at(hung), new ItemStack(NurseryContent.KINDLING_LANCE), above(LANCE, 2.4F), above(LANCE, 0.5F));
        scene.click(20, above(LANCE, 0.5F));
        scene.place(hung, LANCE, NurseryContent.KINDLING_LANCE.defaultBlockState());
        for (var placed : NurseryLayout.parts())
            scene.place(stands, LANCE.offset(placed.offset()), formed(placed));
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            scene.place(stands, LANCE.offset(NurseryLayout.mouth(spot)), mouth(spot, 0));
        var opens = scene.at(stands);

        int falls = 34;
        scene.use("seed", 100, MOUTH, GLASS);
        scene.flight(8, falls - 8, scene.at(falls), new ItemStack(NurseryContent.STAR_SEED), new Vec3(0.5, 2.6, 0.5), new Vec3(0.5, -0.2, 0.5));
        var seeded = scene.at(falls);

        int fires = 76;
        var falters = new Moment(5, 20);
        scene.step("kindle", 190, tended, new Vec3(0.5, 2.5, 0.5));
        scene.place(8, pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        scene.place(14, pylon.above(), bundle(PylonBundle.LARGE));
        scene.actor(22, Moment.NEVER, collector, Role.COLLECTOR);
        scene.place(22, collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        scene.flight(28, 12, scene.at(50), new ItemStack(Items.LAVA_BUCKET), above(collector, 2.6F), above(collector, 1.4F));
        scene.click(40, above(collector, 1));
        scene.place(50, relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        scene.link(58, falters, center(collector), center(relay), FIERY, Flow.PULSE);
        scene.link(64, falters, center(relay), center(LANCE), FIERY, Flow.PULSE);
        var first = scene.at(fires);
        scene.label(fires + 20, scene.next(), new Vec3(0.5, 5.4, 0.5), Component.translatable("voidheart.scene.ad_astra.minutes", StarBalance.KINDLING_TICKS / 1200));

        int again = 104;
        scene.step("falter", 150, tended, new Vec3(0.5, 2.5, 0.5));
        scene.link(again - 14, Moment.NEVER, center(collector), center(relay), FIERY, Flow.PULSE);
        scene.link(again - 8, new Moment(6, 60), center(relay), center(LANCE), FIERY, Flow.PULSE);
        var second = scene.at(again);

        scene.step("light", 190, MOUTH, GLASS);
        var lights = scene.at(60);
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            scene.place(60, LANCE.offset(NurseryLayout.mouth(spot)), mouth(spot, 2));

        var kindled = List.of(new Change(first, new Moment(falters.step(), falters.offset()), 0.62F),
                new Change(falters, new Moment(falters.step(), again), 0.3F), new Change(second, lights, 1));
        scene.nursery(new Scene.Nursery(opens, Moment.NEVER, LANCE, seeded, lights, kindled, List.of(), List.of(), List.of(), List.of(),
                List.of(new Beaming(first, falters), new Beaming(second, lights)), List.of(), List.of(), List.of()));
        return scene.build();
    }

    private static void placeEach(Scene.Builder scene, NurseryLayout.Kind kind, int from, int every)
    {
        var parts = NurseryLayout.parts().stream().filter(placed -> placed.part().kind() == kind)
                .sorted(Comparator.comparingInt(placed -> placed.offset().getY())).toList();
        for (int index = 0; index < parts.size(); index++)
            scene.place(from + index * every, LANCE.offset(parts.get(index).offset()), NurseryContent.block(kind).defaultBlockState());
    }

    /** What is poured into the star, and the relay over its sluice with it. */
    private static final class Pouring
    {
        private final Scene.Builder scene;
        private final List<Feed>    feeds = new ArrayList<>();

        private Pouring(Scene.Builder scene)
        {
            this.scene = scene;
        }

        void pour(int offset, Moment to, int corner, EssenceType essence, int width)
        {
            var relay = sluice(corner).above();
            var off = new Vec3(Integer.signum(relay.getX()) * 3, 1.2, Integer.signum(relay.getZ()) * 3);
            scene.link(offset, to, center(relay).add(off), center(relay), essence.colour(), Flow.PULSE);
            feeds.add(new Feed(scene.at(offset + 14), to, corner, essence, width));
        }

        void relay(int offset, int corner)
        {
            scene.place(offset, sluice(corner).above(), VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        }
    }

    /** Breeds a lit star: on essence one trait at a time, then together, past what it can swallow, and last on a sin and salt. */
    static Scene breeding()
    {
        var near = new SceneView(45, 56, 10.5F, 0.5F, 0, 0.5F);

        var scene = Scene.builder(id("per_aspera"));
        ground(scene);
        for (var placed : NurseryLayout.parts())
            floor(scene, placed.offset(), formed(placed));
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            floor(scene, NurseryLayout.mouth(spot), mouth(spot, 2));
        floor(scene, BlockPos.ZERO, NurseryContent.KINDLING_LANCE.defaultBlockState());

        var pouring = new Pouring(scene);
        var heat = new ArrayList<Change>();
        var weight = new ArrayList<Change>();
        var voice = new ArrayList<Change>();

        // The nearest corner last, so that most of it is shown with no relay before it
        int hot = 1, dense = 2, raging = 0, last = 3;
        scene.step("draw", 150, near, GLASS);
        pouring.relay(8, hot);
        pouring.pour(18, scene.at(136), hot, EssenceRegistry.FIERY, 2);
        heat.add(new Change(scene.at(40), scene.at(130), 0.95F));

        scene.step("slacken", 150, near, GLASS);
        pouring.relay(8, dense);
        pouring.pour(18, scene.at(136), dense, EssenceRegistry.CONTRAVOID, 2);
        weight.add(new Change(scene.at(40), scene.at(130), 0.9F));
        heat.add(new Change(scene.at(40), scene.at(130), 0.45F));

        scene.step("together", 170, near, GLASS);
        var chokes = new Moment(3, 104);
        pouring.relay(8, raging);
        pouring.pour(18, chokes, hot, EssenceRegistry.FIERY, 2);
        pouring.pour(24, chokes, dense, EssenceRegistry.CONTRAVOID, 2);
        pouring.pour(30, chokes, raging, EssenceRegistry.SUFFERING, 2);
        heat.add(new Change(scene.at(40), scene.at(150), 0.9F));
        voice.add(new Change(scene.at(50), scene.at(150), 0.95F));

        scene.step("choke", 180, near, GLASS);
        pouring.relay(8, last);
        pouring.pour(18, chokes, last, EssenceRegistry.SUFFERING, 3);
        var trembles = List.of(new Change(scene.at(36), scene.at(96), 1), new Change(chokes, scene.at(chokes.offset() + 10), 0));
        voice.add(new Change(chokes, scene.at(chokes.offset() + 20), 0.65F));

        var stains = new ArrayList<Stained>();
        scene.use("sin", 140, near, GLASS);
        for (int step = 1; step <= StarBalance.SIN_STEPS.length; step++)
        {
            int falls = 4 + step * 26;
            throwIn(scene, falls, new ItemStack(NurseryContent.metal(Sin.WRATH)));
            stains.add(new Stained(scene.at(falls), List.of(new StarLook.Stain(Sin.WRATH, step))));
        }

        scene.use("salt", 120, near, GLASS);
        for (int step = 1; step <= 2; step++)
        {
            int falls = 4 + step * 26;
            throwIn(scene, falls, new ItemStack(VoidHeartItems.SALT));
            stains.add(new Stained(scene.at(falls), List.of(new StarLook.Stain(Sin.WRATH, StarBalance.SIN_STEPS.length - step))));
        }

        var start = new Moment(0, 0);
        scene.nursery(new Scene.Nursery(start, Moment.NEVER, LANCE, start, start, List.of(), heat, weight, voice, trembles, List.of(), pouring.feeds, stains, List.of(chokes)));
        return scene.build();
    }

    /** Something dropping into the mouth, gone in it at a moment of the step. */
    private static void throwIn(Scene.Builder scene, int falls, ItemStack stack)
    {
        scene.flight(falls - 20, 18, scene.at(falls), stack, new Vec3(0.5, 2.4, 0.5), new Vec3(0.5, -0.2, 0.5));
    }

    private static void floor(Scene.Builder scene, BlockPos offset, BlockState state)
    {
        var pos = LANCE.offset(offset);
        scene.floor(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), pos.getY(), state);
    }
}
