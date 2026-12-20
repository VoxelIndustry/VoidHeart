package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueHolds;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueOarBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.world.shores.BarqueTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.StoneBarque;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Ferryman's marks for review: a stone barque half sunk in the ash, its prow and stern posts curling in over its hold, stone oars run out on the ash
 * beside it, a stair down through the gap in its side and a pale urn under its stern holding tide glass. At high tide its hold fills from below with a
 * shallow sheet of the tide of nothing that draws whoever stands in it, and loose things and creatures, toward the stern, and at low tide it ebbs.
 */
public class ShoresBarqueClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int TIDE_TIMEOUT_TICKS  = 200;
    /** How long something is left in the flooded hold to be drawn, and how far toward the stern it must have gone by then. */
    private static final int DRAW_TICKS          = 40;
    private static final double DRAWN_LEAST      = 0.5;
    /** How far something left in the ebbed hold may drift and still be called still. */
    private static final double STILL_MOST       = 0.1;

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
                int dominion = plan.dominionOf(ShoresPilgrim.FERRYMAN);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Ferryman's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof StoneBarque, "Every mark of the Ferryman's should be a barque, not " + each);
                // The longest barque, for the fullest hold
                var barque = (StoneBarque) marks.stream().max(Comparator.comparingInt(each -> ((StoneBarque) each).length())).orElseThrow();
                int index = marks.indexOf(barque);
                int feet = barque.feet();
                var bow = barque.bow();
                var stern = barque.stern();
                var beam = bow.getClockWise();
                int half = barque.length() / 2;
                var urn = new BlockPos(barque.urn()[0], barque.urn()[1], barque.urn()[2]);
                double midX = barque.x() + 0.5;
                double midZ = barque.z() + 0.5;
                // The hold's column nearest the bow on its keel line, where whatever is drawn has furthest to go
                int[] bowmost = barque.holdCells().stream().filter(cell -> across(barque, cell) == 0)
                        .max(Comparator.comparingInt(cell -> along(barque, cell))).orElseThrow();
                var bowCell = new BlockPos(bowmost[0], feet, bowmost[1]);

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Laid: the hull and its posts, the hold's floor, the stair, the oars and the sealed urn under the stern
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (var cell : barque.holdCells())
                    {
                        var floor = level.getBlockState(new BlockPos(cell[0], feet - 1, cell[1]));
                        expect(floor.is(ShoresContent.PALE_FLAGSTONE), "The hold's floor at " + cell[0] + " " + cell[1] + " should be flagstone, not " + floor);
                        for (var side : Direction.Plane.HORIZONTAL)
                        {
                            int x = cell[0] + side.getStepX(), z = cell[1] + side.getStepZ();
                            boolean inHold = barque.holdCells().stream().anyMatch(other -> other[0] == x && other[1] == z);
                            var wall = level.getBlockState(new BlockPos(x, feet, z));
                            expect(inHold || wall.is(ShoresContent.PALE_ASHLAR) || x == barque.entry()[0] && z == barque.entry()[2],
                                    "The hold should be walled round but for its gap, yet " + wall + " stands at " + x + " " + feet + " " + z);
                        }
                    }
                    for (var post : new Direction[] { bow, stern })
                    {
                        var foot = new BlockPos(barque.x() + post.getStepX() * half, feet + StoneBarque.POST_LEAST - 1, barque.z() + post.getStepZ() * half);
                        expect(level.getBlockState(foot).is(ShoresContent.PALE_ASHLAR), "The " + (post == bow ? "prow" : "stern") + " post should rise at "
                                                                                       + foot + ", not " + level.getBlockState(foot));
                    }
                    int stairs = 0, sheer = 0, hooks = 0, looms = 0, blades = 0;
                    var cursor = new BlockPos.MutableBlockPos();
                    for (int x = barque.x() - barque.reach(); x <= barque.x() + barque.reach(); x++)
                    {
                        for (int z = barque.z() - barque.reach(); z <= barque.z() + barque.reach(); z++)
                        {
                            for (int y = feet; y <= feet + StoneBarque.POST_MOST + 1; y++)
                            {
                                int code = barque.piece(x, y, z);
                                if (code < 0)
                                    continue;
                                var state = level.getBlockState(cursor.set(x, y, z));
                                var facing = Direction.from2DDataValue(code & 3);
                                int kind = code >> 2;
                                if (kind == StoneBarque.STAIR || kind == StoneBarque.HOOK)
                                {
                                    var stairHalf = kind == StoneBarque.HOOK ? Half.TOP : Half.BOTTOM;
                                    expect(state.is(ShoresContent.PALE_ASHLAR_STAIRS) && state.getValue(StairBlock.FACING) == facing
                                           && state.getValue(StairBlock.HALF) == stairHalf, "A " + stairHalf + " stair turned " + facing + " should stand at " + cursor
                                                                                       + ", not " + state);
                                    if (kind == StoneBarque.HOOK)
                                        hooks++;
                                    else if (y == feet)
                                        stairs++;
                                    else
                                        sheer++;
                                }
                                else
                                {
                                    var part = kind == StoneBarque.BLADE ? BarqueOarBlock.Part.BLADE : BarqueOarBlock.Part.LOOM;
                                    expect(state.is(ShoresContent.BARQUE_OAR) && state.getValue(BarqueOarBlock.PART) == part
                                           && state.getValue(BarqueOarBlock.FACING) == facing, "An oar's " + part + " pointing " + facing + " should lie at "
                                                                                               + cursor + ", not " + state);
                                    if (part == BarqueOarBlock.Part.BLADE)
                                        blades++;
                                    else
                                        looms++;
                                }
                            }
                        }
                    }
                    expect(stairs == 1, "One stair should lead down into the hold, not " + stairs);
                    expect(hooks == 2, "Both posts should hook in over the hold, not " + hooks);
                    expect(sheer >= 8, "The sheer should climb to both posts in steps, not " + sheer + " of them");
                    expect(blades >= 2 && looms >= blades, "Oars should lie run out on both sides, not " + blades + " blades on " + looms + " looms");
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                    var tile = (PaleUrnTile) Objects.requireNonNull(level.getBlockEntity(urn), "The urn should hold its contents");
                    var hold = Objects.requireNonNull(tile.hold(), "The barque's urn should know its hold");
                    expect(hold.cells().size() == barque.holdCells().size() && hold.stern() == stern && hold.floor() == feet,
                            "The urn should keep the hold's " + barque.holdCells().size() + " columns at " + feet + " running " + stern + ", not " + hold);
                });

                // The client was told of the hold by its urn
                expectClient(context, "The client should know of the barque's hold from its urn", minecraft -> BarqueHolds.seen(minecraft.level).stream()
                        .anyMatch(hold -> hold.urn().equals(urn) && hold.cells().size() == barque.holdCells().size()));

                // The barque from the gap in its side, from over its quarter, its prow post close to, its oars along the ash and the urn under its stern
                context.takeScreenshot("shores-barque-gap");
                double quarterX = midX + beam.getStepX() * 9 + stern.getStepX() * 5;
                double quarterZ = midZ + beam.getStepZ() * 9 + stern.getStepZ() * 5;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(quarterX, feet + 8, quarterZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-barque-quarter");
                double prowX = midX + bow.getStepX() * half, prowZ = midZ + bow.getStepZ() * half;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(prowX + beam.getStepX() * 5 + bow.getStepX() * 2, feet + 2.5,
                        prowZ + beam.getStepZ() * 5 + bow.getStepZ() * 2, prowX, feet + 4, prowZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-prow");
                double oarsX = midX - beam.getStepX() * (StoneBarque.BEAM + StoneBarque.OAR_LENGTH + 2) + bow.getStepX() * (half + 2);
                double oarsZ = midZ - beam.getStepZ() * (StoneBarque.BEAM + StoneBarque.OAR_LENGTH + 2) + bow.getStepZ() * (half + 2);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(oarsX, feet + 2, oarsZ, midX - beam.getStepX() * (StoneBarque.BEAM + 2), feet,
                        midZ - beam.getStepZ() * (StoneBarque.BEAM + 2)));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-oars");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + bow.getStepX() * 1.5, feet + 2.2, midZ + bow.getStepZ() * 1.5,
                        urn.getX() + 0.5, urn.getY() + 0.5, urn.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-urn");

                // Opened by hand, on tide glass
                server.runCommand("gamemode creative @a");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    useOn(player, urn);
                    expect(player.containerMenu instanceof HopperMenu, "Using an urn should open its five slots, not " + player.containerMenu);
                    var tile = (PaleUrnTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(urn));
                    boolean glass = false;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                        glass |= tile.getItem(slot).is(ShoresContent.TIDE_GLASS.asItem());
                    expect(glass, "The Ferryman's urn should hold its pilgrim's tide glass");
                    player.closeContainer();
                });

                // High tide: the hold fills
                server.runCommand("voidheart shores tide high");
                waitForClient(context, TIDE_TIMEOUT_TICKS, "The hold's tide should come in on the client with the coast's",
                        minecraft -> ShoresClient.synced() && BarqueTide.depth(ShoresClient.times().tide(minecraft.level.getGameTime())) > BarqueTide.DEPTH * 0.95);
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(quarterX, feet + 8, quarterZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-flooded");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(bowCell.getX() + 0.5, feet + 1.4, bowCell.getZ() + 0.5,
                        urn.getX() + 0.5, feet + 0.3, urn.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-flooded-near");
                // Held still while the camera sweeps, so frames differ only by where it looks from
                server.runCommand("tick freeze");
                for (int step = 0; step < 4; step++)
                {
                    double sweepX = midX + beam.getStepX() * (1.2 + step * 0.15) + bow.getStepX() * (2 - step * 0.3);
                    double sweepZ = midZ + beam.getStepZ() * (1.2 + step * 0.15) + bow.getStepZ() * (2 - step * 0.3);
                    server.runCommand(IN_SHORES + "tp @a " + aimedPose(sweepX, feet + 2.4, sweepZ, midX - beam.getStepX(), feet, midZ - beam.getStepZ()));
                    context.waitTicks(3);
                    context.takeScreenshot("shores-barque-flooded-sweep-" + step);
                }
                server.runCommand("tick unfreeze");

                // It draws a loose stack, a beast and a player standing in it toward the stern
                server.runCommand("gamemode creative @a");
                // Standing on the pad, off the barque, near enough for the hold to draw
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(2);
                var drop = new AtomicReference<UUID>();
                var beast = new AtomicReference<UUID>();
                var from = server.computeOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                    var item = new ItemEntity(level, bowCell.getX() + 0.5, feet + 0.1, bowCell.getZ() + 0.5, new ItemStack(Items.COBBLESTONE));
                    item.setDeltaMovement(Vec3.ZERO);
                    item.setNeverPickUp();
                    level.addFreshEntity(item);
                    drop.set(item.getUUID());
                    var pig = Objects.requireNonNull(EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND));
                    var beside = bowCell.relative(stern);
                    pig.snapTo(beside.getX() + 0.5, feet, beside.getZ() + 0.5, 0, 0);
                    Objects.requireNonNull(pig.getAttribute(Attributes.MOVEMENT_SPEED)).setBaseValue(0);
                    level.addFreshEntity(pig);
                    beast.set(pig.getUUID());
                    return new Vec3[] { item.position(), pig.position() };
                });
                context.waitTicks(DRAW_TICKS);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var item = Objects.requireNonNull(level.getEntity(drop.get()), "The stack should still lie in the hold");
                    var pig = Objects.requireNonNull(level.getEntity(beast.get()), "The beast should still stand in the hold");
                    double itemDrawn = toward(stern, from[0], item.position());
                    double pigDrawn = toward(stern, from[1], pig.position());
                    expect(itemDrawn > DRAWN_LEAST, "A stack in the flooded hold should be drawn toward the stern, but went " + itemDrawn);
                    expect(pigDrawn > DRAWN_LEAST, "A beast in the flooded hold should be drawn toward the stern, but went " + pigDrawn);
                    item.discard();
                    pig.discard();
                });
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(bowCell.getX() + 0.5, feet, bowCell.getZ() + 0.5, urn.getX() + 0.5, feet + 1, urn.getZ() + 0.5));
                context.waitTicks(4);
                var playerFrom = context.computeOnClient(minecraft -> minecraft.player.position());
                context.waitTicks(DRAW_TICKS);
                double playerDrawn = context.computeOnClient(minecraft -> toward(stern, playerFrom, minecraft.player.position()));
                expect(playerDrawn > DRAWN_LEAST, "A player in the flooded hold should be drawn toward the stern, but went " + playerDrawn);
                expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() >= player(minecraft).getMaxHealth()),
                        "The hold's tide should never hurt");

                // Low tide: it ebbs, and leaves whoever stands in the hold be
                server.runCommand("voidheart shores tide low");
                waitForClient(context, TIDE_TIMEOUT_TICKS, "The hold's tide should go out on the client with the coast's",
                        minecraft -> BarqueTide.depth(ShoresClient.times().tide(minecraft.level.getGameTime())) < BarqueTide.LEAST);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(bowCell.getX() + 0.5, feet, bowCell.getZ() + 0.5, urn.getX() + 0.5, feet + 1, urn.getZ() + 0.5));
                context.waitTicks(4);
                var stillFrom = context.computeOnClient(minecraft -> minecraft.player.position());
                context.waitTicks(DRAW_TICKS);
                double drift = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(stillFrom));
                expect(drift < STILL_MOST, "A player in the ebbed hold should stand still, but drifted " + drift);
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(quarterX, feet + 8, quarterZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-barque-ebbed");

                // Sealed again by review
                server.runCommand("execute as @a run voidheart shores mark urn reset");
                context.waitTicks(2);
                server.runOnServer(minecraft -> expect(!VoidShores.level(minecraft).getBlockState(urn).getValue(PaleUrnBlock.OPEN), "A reset urn should stand sealed"));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** How far a column lies toward the barque's bow from its middle. */
    private static int along(StoneBarque barque, int[] cell)
    {
        return (cell[0] - barque.x()) * barque.bow().getStepX() + (cell[1] - barque.z()) * barque.bow().getStepZ();
    }

    /** How far a column lies off the barque's keel line. */
    private static int across(StoneBarque barque, int[] cell)
    {
        var beam = barque.bow().getClockWise();
        return (cell[0] - barque.x()) * beam.getStepX() + (cell[1] - barque.z()) * beam.getStepZ();
    }

    /** How far something went toward a way between two places. */
    private static double toward(Direction way, Vec3 from, Vec3 to)
    {
        return (to.x - from.x) * way.getStepX() + (to.z - from.z) * way.getStepZ();
    }
}
