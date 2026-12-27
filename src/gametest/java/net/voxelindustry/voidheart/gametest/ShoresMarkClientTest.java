package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.HopperMenu;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.content.shores.mark.WeepingMenhirBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.shores.WeepingStones;

import java.util.Arrays;
import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Weeper's marks for review: a ring of leaning menhirs round a dry crusted hollow, its eyes and runnels cut on the faces looking in, and a pale urn
 * at the tallest stone's foot, sealed until opened, then holding its pilgrim's roll and never broken. Under the dominion's Weeping its eyes shed tears
 * and its tarn fills with black blood ring by ring from the middle out; the Weeping over, the pools dry, and the urn is sealed again by review.
 */
public class ShoresMarkClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int POLL_TICKS          = 20;
    /** Long enough for the Weeping to ease in and every ring to fill, with room to spare. */
    private static final int FILL_TIMEOUT_TICKS  = 3000;
    private static final int DRY_TIMEOUT_TICKS   = 3000;
    /** How far seaward the player hovers while the tarn fills, past the reach of the rain's own pools round them. */
    private static final int WATCH_OFF           = 30;
    private static final int WATCH_UP            = 14;
    private static final int TEAR_WAIT_TICKS     = 40;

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
                int dominion = plan.dominionOf(ShoresPilgrim.WEEPER);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Weeper's dominion " + dominion + " should have marks");
                // The mark of the most stones, for the fullest ring
                var mark = (WeepingStones) marks.stream().max((a, b) -> Integer.compare(((WeepingStones) a).stones().size(), ((WeepingStones) b).stones().size()))
                        .orElseThrow();
                int index = marks.indexOf(mark);
                var tallest = mark.tallest();
                int[] eye = tallest.eye();
                var face = tallest.face();
                var urn = new BlockPos(mark.urn()[0], mark.urn()[1], mark.urn()[2]);
                double midX = mark.x() + 0.5;
                double midZ = mark.z() + 0.5;
                int feet = mark.feet();

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Laid: the stones with their eyes looking in, the dry hollow and the sealed urn
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (var stone : mark.stones())
                    {
                        var at = new BlockPos(stone.eye()[0], stone.eye()[1], stone.eye()[2]);
                        var state = level.getBlockState(at);
                        expect(state.is(ShoresContent.WEEPING_MENHIR) && state.getValue(WeepingMenhirBlock.MARK) == WeepingMenhirBlock.Mark.EYE,
                                "A stone's eyes should be cut at " + at + ", not " + state);
                        expect(state.getValue(WeepingMenhirBlock.FACING) == stone.face(), "A stone's eyes should look " + stone.face() + ", not "
                                                                                             + state.getValue(WeepingMenhirBlock.FACING));
                        // Nothing stands before its eyes down to the ground, for its tears to fall through
                        for (int y = at.getY(); y > feet; y--)
                        {
                            var before = new BlockPos(at.getX() + stone.face().getStepX(), y, at.getZ() + stone.face().getStepZ());
                            expect(level.getBlockState(before).isAir(), "Nothing should stand before a stone's eyes, but " + level.getBlockState(before)
                                                                        + " does at " + before);
                        }
                    }
                    for (var cell : mark.tarnCells())
                    {
                        var floor = level.getBlockState(new BlockPos(cell[0], feet - 1, cell[1]));
                        expect(floor.is(ShoresContent.TARN_CRUST), "The hollow's floor at " + cell[0] + " " + cell[1] + " should be crust, not " + floor);
                        expect(level.getBlockState(new BlockPos(cell[0], feet, cell[1])).isAir(), "The hollow should lie dry and open between Weepings");
                    }
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                    expect(urnState.getDestroySpeed(level, urn) < 0, "An urn should never be broken");
                    expect(level.getBlockEntity(urn) instanceof PaleUrnTile, "The urn should hold its contents");
                });

                // The ring from the pad, from over it, an eye close to and the urn at its stone's foot
                context.takeScreenshot("shores-mark-pad");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + 6, feet + 7, midZ + mark.reach() + 2, midX, feet + 1.5, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-mark-ring");
                double eyeX = eye[0] + 0.5 + face.getStepX() * 3;
                double eyeZ = eye[2] + 0.5 + face.getStepZ() * 3;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(eyeX, eye[1] - 1, eyeZ, eye[0] + 0.5, eye[1] - 0.2, eye[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-mark-eye");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(urn.getX() + 0.5 + (midX - urn.getX() - 0.5) * 0.6, urn.getY() + 1.2,
                        urn.getZ() + 0.5 + (midZ - urn.getZ() - 0.5) * 0.6, urn.getX() + 0.5, urn.getY() + 0.5, urn.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-mark-urn");

                // Opened by hand, its lid set aside on its pilgrim's roll
                server.runCommand("gamemode creative @a");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    useOn(player, urn);
                    expect(player.containerMenu instanceof HopperMenu, "Using an urn should open its five slots, not " + player.containerMenu);
                    var level = VoidShores.level(minecraft);
                    expect(level.getBlockState(urn).getValue(PaleUrnBlock.OPEN), "An urn opened should stand with its lid off");
                    var tile = (PaleUrnTile) Objects.requireNonNull(level.getBlockEntity(urn));
                    int stacks = 0;
                    boolean blood = false, crystal = false;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                    {
                        var stack = tile.getItem(slot);
                        if (stack.isEmpty())
                            continue;
                        stacks++;
                        blood |= stack.is(VoidHeartItems.BLACK_BLOOD);
                        crystal |= stack.is(VoidHeartItems.AZURIUM_SHARD) || stack.is(VoidHeartItems.RUBRUM_SHARD) || stack.is(VoidHeartItems.MEMORIAM_SHARD)
                                || stack.is(VoidHeartItems.VOID_PEARL);
                    }
                    expect(stacks >= 2, "The Weeper's urn should hold crystal and black blood, not " + stacks + " stacks");
                    expect(blood, "The Weeper's urn should hold its pilgrim's black blood");
                    expect(crystal, "The Weeper's urn should hold azurium, rubrum or memoriam shards, or void pearls");
                    player.closeContainer();
                });
                server.runCommand("gamemode spectator @a");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-mark-urn-open");

                // The Weeping: the tarn fills ring by ring from the middle out, watched from past the rain's own pools round the player
                double watchZ = midZ + WATCH_OFF;
                server.runCommand("gamemode creative @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX, feet + WATCH_UP, watchZ, midX, feet, midZ));
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                server.runCommand("voidheart shores weep " + dominion);
                int rings = mark.rings();
                int[] firstSeen = new int[rings];
                Arrays.fill(firstSeen, -1);
                int cells = mark.tarnCells().size();
                boolean filling = false;
                for (int waited = 0; ; waited += POLL_TICKS)
                {
                    expect(waited < FILL_TIMEOUT_TICKS, "The tarn should fill within " + FILL_TIMEOUT_TICKS + " ticks of the Weeping, rings first seen "
                                                        + Arrays.toString(firstSeen));
                    context.waitTicks(POLL_TICKS);
                    int[] filled = server.computeOnServer(minecraft -> filledByRing(minecraft, mark));
                    int total = 0;
                    for (int ring = 0; ring < rings; ring++)
                    {
                        total += filled[ring];
                        if (filled[ring] > 0 && firstSeen[ring] < 0)
                            firstSeen[ring] = waited;
                    }
                    if (!filling && rings > 1 && firstSeen[1] >= 0)
                    {
                        filling = true;
                        context.takeScreenshot("shores-mark-tarn-filling");
                    }
                    if (total == cells)
                        break;
                }
                for (int ring = 1; ring < rings; ring++)
                    expect(firstSeen[ring] > firstSeen[ring - 1], "Ring " + ring + " should only begin after ring " + (ring - 1) + ", first seen "
                                                                  + Arrays.toString(firstSeen));
                context.takeScreenshot("shores-mark-tarn-full");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + 6, feet + 7, midZ + mark.reach() + 2, midX, feet + 1.5, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-mark-tarn-full-near");

                // Its eyes weep while the rain falls
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(eyeX, eye[1] - 1, eyeZ, eye[0] + 0.5, eye[1] - 0.6, eye[2] + 0.5));
                context.waitTicks(TEAR_WAIT_TICKS);
                for (int shot = 0; shot < 3; shot++)
                {
                    context.takeScreenshot("shores-mark-tears-" + shot);
                    context.waitTicks(TEAR_WAIT_TICKS / 4);
                }

                // The Weeping over, its pools dry
                server.runCommand("voidheart shores weep stop " + dominion);
                waitFor(context, server, DRY_TIMEOUT_TICKS, "Most of the tarn's pools should dry once the Weeping stops",
                        minecraft -> Arrays.stream(filledByRing(minecraft, mark)).sum() * 3 < cells);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + 6, feet + 7, midZ + mark.reach() + 2, midX, feet + 1.5, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-mark-tarn-drying");

                // Sealed again by review
                server.runCommand("execute as @a run voidheart shores mark urn reset");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(!level.getBlockState(urn).getValue(PaleUrnBlock.OPEN), "A reset urn should stand sealed");
                });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** How many of a tarn's columns hold a pool, ring by ring. */
    private static int[] filledByRing(MinecraftServer minecraft, WeepingStones mark)
    {
        var level = VoidShores.level(minecraft);
        int[] filled = new int[mark.rings()];
        for (var cell : mark.tarnCells())
        {
            if (level.getBlockState(new BlockPos(cell[0], mark.feet(), cell[1])).is(ShoresContent.BLACK_BLOOD_POOL))
                filled[cell[2]]++;
        }
        return filled;
    }
}
