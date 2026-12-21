package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.mark.AvenueLampBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.LampPostBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.AvenueLight;
import net.voxelindustry.voidheart.common.world.shores.LampAvenue;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Lamplighter's marks for review: a lamp avenue, two facing rows of cold lamp-posts lining a flagstone walk up to a small roofed shrine, the pale urn
 * under its roof holding pilgrim cloth. Standing at a cold lamp a moment kindles it, and while it burns one of the muster's Taken ordered to its foot stops
 * at the edge of its light; once it gutters and goes out, the Taken walks in.
 */
public class ShoresAvenueClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS  = 1200;
    private static final int SETTLE_TICKS         = 20;
    /** How long a player stood at a cold lamp may take to kindle it, and how long the Taken is given to walk to its light. */
    private static final int KINDLE_TIMEOUT_TICKS = AvenueLight.KINDLE_TICKS * 2;
    private static final int WALK_TICKS           = 120;
    /** How far inside the light's edge the Taken may stand and still be kept out, and how near the post it walks once the lamp is out. */
    private static final double EDGE_SLACK        = 0.5;
    private static final double WALKED_IN         = 2.5;
    /** How far out along the walk's way, before its foot, the Taken starts. */
    private static final int    TAKEN_OFF         = 9;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                int dominion = plan.dominionOf(ShoresPilgrim.LAMPLIGHTER);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Lamplighter's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof LampAvenue, "Every mark of the Lamplighter's should be a lamp avenue, not " + each);
                // The longest avenue
                var avenue = (LampAvenue) marks.stream().max(Comparator.comparingInt(each -> ((LampAvenue) each).posts())).orElseThrow();
                int index = marks.indexOf(avenue);
                int feet = avenue.feet();
                var head = avenue.head();
                var across = head.getClockWise();
                var urn = new BlockPos(avenue.urn()[0], avenue.urn()[1], avenue.urn()[2]);
                int[] entry = avenue.entry();
                int walk = LampAvenue.SPACING * avenue.posts();
                // The lamp nearest the walk's foot, and the walk's flagstone beside its post where someone stands to kindle it
                int[] first = avenue.lamps().get(0);
                var lamp = new BlockPos(first[0], first[1], first[2]);
                int side = Integer.signum((first[0] - entry[0]) * across.getStepX() + (first[2] - entry[2]) * across.getStepZ());
                var kindleAt = new BlockPos(first[0] - side * across.getStepX(), feet + 1, first[2] - side * across.getStepZ());
                double midX = avenue.x() + 0.5, midZ = avenue.z() + 0.5;

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Laid: the walk, every post's plinth, shaft and cold lamp, the shrine's piers and roof, and the sealed urn under it
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (int along = 0; along < walk; along++)
                    {
                        for (int off = -LampAvenue.WALK_HALF; off <= LampAvenue.WALK_HALF; off++)
                        {
                            var stone = new BlockPos(entry[0] + along * head.getStepX() + off * across.getStepX(), feet,
                                    entry[2] + along * head.getStepZ() + off * across.getStepZ());
                            expect(level.getBlockState(stone).is(ShoresContent.PALE_FLAGSTONE), "The walk at " + stone + " should be flagstone, not "
                                                                                                 + level.getBlockState(stone));
                        }
                    }
                    expect(avenue.lamps().size() == avenue.posts() * 2, "Both rows should hold " + avenue.posts() + " lamps");
                    for (int[] each : avenue.lamps())
                    {
                        var at = new BlockPos(each[0], each[1], each[2]);
                        var plinth = level.getBlockState(at.below(3));
                        var shaft = level.getBlockState(at.below(2));
                        var capital = level.getBlockState(at.below());
                        var light = level.getBlockState(at);
                        expect(plinth.is(ShoresContent.PALE_ASHLAR), "A post's plinth should stand at " + at.below(3) + ", not " + plinth);
                        expect(shaft.is(ShoresContent.LAMP_POST) && !shaft.getValue(LampPostBlock.HEAD), "A post's shaft should stand at " + at.below(2) + ", not " + shaft);
                        expect(capital.is(ShoresContent.LAMP_POST) && capital.getValue(LampPostBlock.HEAD), "A post's head should stand at " + at.below() + ", not " + capital);
                        expect(light.is(ShoresContent.AVENUE_LAMP) && light.getValue(AvenueLampBlock.FLAME) == AvenueLight.OUT,
                                "A cold lamp should stand at " + at + ", not " + light);
                    }
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                    for (int[] cell : avenue.sheltered())
                    {
                        var roof = new BlockPos(cell[0], feet + LampAvenue.PIERS + 1, cell[1]);
                        expect(level.getBlockState(roof).is(ShoresContent.PALE_ASHLAR), "The shrine's roof should stand at " + roof + ", not " + level.getBlockState(roof));
                        if (cell[0] != urn.getX() || cell[1] != urn.getZ())
                            expect(!VoidShores.outdoors(level, cell[0] + 0.5, feet + 1, cell[1] + 0.5), "Under the shrine's roof at " + cell[0] + " " + cell[1]
                                                                                                         + " should be out of the open sky");
                    }
                    for (int sa : new int[] { -LampAvenue.SHRINE_HALF, LampAvenue.SHRINE_HALF })
                    {
                        for (int sc : new int[] { -LampAvenue.SHRINE_HALF, LampAvenue.SHRINE_HALF })
                        {
                            var pier = urn.offset(sa * head.getStepX() + sc * across.getStepX(), 0, sa * head.getStepZ() + sc * across.getStepZ());
                            for (int y = 0; y < LampAvenue.PIERS; y++)
                                expect(level.getBlockState(pier.above(y)).is(ShoresContent.PALE_ASHLAR), "A pier should rise at " + pier.above(y) + ", not "
                                                                                                         + level.getBlockState(pier.above(y)));
                        }
                    }
                });

                // The avenue from its foot, from above, a post close to, and the shrine with its urn
                context.takeScreenshot("shores-avenue-foot");
                double backX = midX - head.getStepX() * (walk / 2.0 + 6) + across.getStepX() * 7;
                double backZ = midZ - head.getStepZ() * (walk / 2.0 + 6) + across.getStepZ() * 7;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(backX, feet + 9, backZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-avenue-above");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(lamp.getX() + 0.5 - side * across.getStepX() * 2.5 - head.getStepX() * 1.5, feet + 2.6,
                        lamp.getZ() + 0.5 - side * across.getStepZ() * 2.5 - head.getStepZ() * 1.5, lamp.getX() + 0.5, feet + 3, lamp.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-avenue-post");
                var beforeShrine = urn.relative(head.getOpposite(), LampAvenue.SHRINE_HALF + 3);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(beforeShrine.getX() + 0.5 + across.getStepX() * 1.5, feet + 2.4,
                        beforeShrine.getZ() + 0.5 + across.getStepZ() * 1.5, urn.getX() + 0.5, urn.getY() + 0.4, urn.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-avenue-shrine");

                // Opened by hand, on pilgrim cloth
                server.runCommand("gamemode creative @a");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    useOn(player, urn);
                    expect(player.containerMenu instanceof HopperMenu, "Using an urn should open its five slots, not " + player.containerMenu);
                    var tile = (PaleUrnTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(urn));
                    boolean cloth = false;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                        cloth |= tile.getItem(slot).is(VoidHeartItems.PILGRIM_CLOTH);
                    expect(cloth, "The Lamplighter's urn should hold its pilgrim's cloth");
                    player.closeContainer();
                });

                // Standing at a cold lamp's post kindles it
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(kindleAt.getX() + 0.5, kindleAt.getY(), kindleAt.getZ() + 0.5,
                        lamp.getX() + 0.5, lamp.getY() + 0.5, lamp.getZ() + 0.5));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                });
                context.waitTicks(AvenueLight.KINDLE_TICKS / 2);
                expect(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getBlockState(lamp).getValue(AvenueLampBlock.FLAME)) == AvenueLight.OUT,
                        "A lamp should not kindle before someone has stood at it a moment");
                waitFor(context, server, KINDLE_TIMEOUT_TICKS, "A lamp stood at should kindle",
                        minecraft -> VoidShores.level(minecraft).getBlockState(lamp).getValue(AvenueLampBlock.FLAME) == AvenueLight.LIT);
                expect(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getBlockState(lamp).getLightEmission()) == AvenueLight.light(AvenueLight.LIT),
                        "A kindled lamp should light the land round it");
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(lamp.getX() + 0.5 - side * across.getStepX() * 4 - head.getStepX() * 2, feet + 3,
                        lamp.getZ() + 0.5 - side * across.getStepZ() * 4 - head.getStepZ() * 2, lamp.getX() + 0.5, lamp.getY() + 0.3, lamp.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-avenue-lit");

                // A Taken ordered to the lamp's foot stops at the edge of its light
                var postX = lamp.getX() + 0.5;
                var postZ = lamp.getZ() + 0.5;
                var foot = new Vec3(kindleAt.getX() + 0.5, kindleAt.getY(), kindleAt.getZ() + 0.5);
                var taken = new AtomicReference<UUID>();
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    int x = entry[0] - head.getStepX() * TAKEN_OFF, z = entry[2] - head.getStepZ() * TAKEN_OFF;
                    var mob = Objects.requireNonNull(VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND));
                    mob.snapTo(x + 0.5, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z + 0.5, head.toYRot(), 0);
                    level.addFreshEntity(mob);
                    mob.order(foot, 1.0);
                    taken.set(mob.getUUID());
                });
                // Watched from over the avenue's side by a creative player, since the army rests with nobody but spectators near
                server.runCommand("gamemode creative @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + across.getStepX() * 9 - head.getStepX() * (walk / 2.0 + 4), feet + 6,
                        midZ + across.getStepZ() * 9 - head.getStepZ() * (walk / 2.0 + 4), postX, feet + 1, postZ));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                double nearest = Double.MAX_VALUE;
                for (int tick = 0; tick < WALK_TICKS; tick += 5)
                {
                    context.waitTicks(5);
                    nearest = Math.min(nearest, server.computeOnServer(minecraft -> flat(takenOf(minecraft, taken.get()), postX, postZ)));
                }
                double kept = nearest;
                expect(kept >= AvenueLight.SHUN_LIT - EDGE_SLACK, "A Taken should keep out of a burning lamp's light, but came within " + kept + " of its post");
                double waiting = server.computeOnServer(minecraft -> flat(takenOf(minecraft, taken.get()), postX, postZ));
                expect(waiting <= AvenueLight.SHUN_LIT + 2, "The Taken should have come up to the light's edge, but stands " + waiting + " off");
                context.takeScreenshot("shores-avenue-held");

                // It gutters, its light drawing in, then goes out, and the Taken walks in
                waitFor(context, server, AvenueLight.BURN + SETTLE_TICKS, "A kindled lamp should gutter",
                        minecraft -> VoidShores.level(minecraft).getBlockState(lamp).getValue(AvenueLampBlock.FLAME) == AvenueLight.GUTTERING);
                context.takeScreenshot("shores-avenue-guttering");
                waitFor(context, server, AvenueLight.GUTTER + SETTLE_TICKS, "A guttering lamp should go out",
                        minecraft -> VoidShores.level(minecraft).getBlockState(lamp).getValue(AvenueLampBlock.FLAME) == AvenueLight.OUT);
                waitFor(context, server, WALK_TICKS, "Once the lamp is out the Taken should walk to its foot",
                        minecraft -> flat(takenOf(minecraft, taken.get()), postX, postZ) <= WALKED_IN);
                context.takeScreenshot("shores-avenue-out");

                // Kindled and snuffed again by review
                server.runCommand("execute as @a run voidheart shores mark kindle");
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> avenue.lamps().stream().allMatch(each -> VoidShores.level(minecraft)
                        .getBlockState(new BlockPos(each[0], each[1], each[2])).getValue(AvenueLampBlock.FLAME) == AvenueLight.LIT)), "Review should kindle every lamp");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(backX, feet + 9, backZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-avenue-all-lit");
                server.runCommand("execute as @a run voidheart shores mark snuff");
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> avenue.lamps().stream().allMatch(each -> VoidShores.level(minecraft)
                        .getBlockState(new BlockPos(each[0], each[1], each[2])).getValue(AvenueLampBlock.FLAME) == AvenueLight.OUT)), "Review should snuff every lamp");
                server.runOnServer(minecraft -> takenOf(minecraft, taken.get()).discard());
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static Taken takenOf(net.minecraft.server.MinecraftServer minecraft, UUID id)
    {
        return (Taken) Objects.requireNonNull(VoidShores.level(minecraft).getEntity(id), "The Taken should still stand on the avenue");
    }

    private static double flat(Taken taken, double x, double z)
    {
        return Math.hypot(taken.getX() - x, taken.getZ() - z);
    }
}
