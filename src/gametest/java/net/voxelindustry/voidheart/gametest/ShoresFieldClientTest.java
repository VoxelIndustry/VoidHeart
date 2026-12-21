package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.HopperMenu;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.mark.LedgerStoneBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyStelaBlock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.FieldCount;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.TallyField;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Tallyman's marks for review: a stelae field, its notched stelae in broken ranks over trodden ash before a ledger stone carved with an open book, the
 * pale urn at its foot. A survival player lingering among the stelae is counted, the hall's count over their head; stepping off the field lets it fade, and
 * left to run out, the dominion's horn sounds and its muster is told where they stood, as if the throne had seen them.
 */
public class ShoresFieldClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How long past its due a count may take to come, fade or run out, and the wave to set out. */
    private static final int SLACK_TICKS         = 40;
    private static final int WAVE_TIMEOUT_TICKS  = 100;
    /** How far past the field's foot a player stands to be off it. */
    private static final int OFF_FIELD           = 8;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                int dominion = plan.dominionOf(ShoresPilgrim.TALLYMAN);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Tallyman's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof TallyField, "Every mark of the Tallyman's should be a stelae field, not " + each);
                // The fullest field whose muster answers a sighting there, so its wave can be seen setting out
                var muster = plan.muster(dominion);
                var answered = marks.stream().filter(each -> muster != null && ShoresMarch.answers(muster, each.x() + 0.5, -each.z() - 0.5)).toList();
                var field = (TallyField) (answered.isEmpty() ? marks : answered).stream()
                        .max(Comparator.comparingInt(each -> ((TallyField) each).stelae().size())).orElseThrow();
                boolean waveComes = !answered.isEmpty();
                System.out.println("[ShoresField] field " + marks.indexOf(field) + " of dominion " + dominion + ", wave " + (waveComes ? "expected" : "not answered there"));
                int index = marks.indexOf(field);
                int feet = field.feet();
                var head = field.head();
                var faces = field.faces();
                var right = head.getClockWise();
                var urn = new BlockPos(field.urn()[0], field.urn()[1], field.urn()[2]);
                int[] ledger = field.ledger();
                int[] entry = field.entry();
                double midX = field.x() + 0.5, midZ = field.z() + 0.5;

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Laid: every stela's courses, notched, rounded at the head, the ledger's book and head, the trodden ash and the sealed urn
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (var stela : field.stelae())
                    {
                        int notches = 0;
                        for (int side = 0; side < 2; side++)
                        {
                            int x = stela.leftX() + side * right.getStepX(), z = stela.leftZ() + side * right.getStepZ();
                            var foot = level.getBlockState(new BlockPos(x, feet, z));
                            expect(foot.is(ShoresContent.TRODDEN_ASH), "A stela should stand on trodden ash at " + x + " " + feet + " " + z + ", not " + foot);
                            for (int course = 1; course <= stela.height(); course++)
                            {
                                var pos = new BlockPos(x, feet + course, z);
                                var state = level.getBlockState(pos);
                                expect(state.is(ShoresContent.TALLY_STELA) && state.getValue(TallyStelaBlock.FACING) == faces,
                                        "A stela's course facing " + faces + " should stand at " + pos + ", not " + state);
                                var shoulder = state.getValue(TallyStelaBlock.SHOULDER);
                                if (course == stela.height())
                                    expect(shoulder == (side == 0 ? TallyStelaBlock.Shoulder.LEFT : TallyStelaBlock.Shoulder.RIGHT),
                                            "A stela's head should be rounded on its outer shoulder at " + pos + ", not " + state);
                                else
                                    notches += state.getValue(TallyStelaBlock.NOTCHES);
                            }
                        }
                        expect(notches == stela.notches(), "The stela at " + stela.leftX() + " " + stela.leftZ() + " should carry " + stela.notches()
                                                           + " notches, not " + notches);
                    }
                    int books = 0;
                    for (int course = 1; course <= TallyField.LEDGER_TALL; course++)
                    {
                        for (int side = -1; side <= 1; side++)
                        {
                            var pos = new BlockPos(ledger[0] + side * right.getStepX(), feet + course, ledger[1] + side * right.getStepZ());
                            var state = level.getBlockState(pos);
                            expect(state.is(ShoresContent.LEDGER_STONE) && state.getValue(LedgerStoneBlock.FACING) == faces,
                                    "The ledger stone facing " + faces + " should stand at " + pos + ", not " + state);
                            if (state.getValue(LedgerStoneBlock.PART).book())
                                books++;
                        }
                    }
                    expect(books == TallyField.BOOK_TILES, "The ledger's book should take " + TallyField.BOOK_TILES + " blocks, not " + books);
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                });

                // The field from before its foot, from above, a stela's face close to, and the ledger over the urn
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(entry[0] + 0.5 - head.getStepX() * 6 + right.getStepX() * 2, feet + 3.2,
                        entry[2] + 0.5 - head.getStepZ() * 6 + right.getStepZ() * 2, midX, feet + 2, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-field-foot");
                double backX = midX - head.getStepX() * 16 + right.getStepX() * 9;
                double backZ = midZ - head.getStepZ() * 16 + right.getStepZ() * 9;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(backX, feet + 11, backZ, midX, feet + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-field-above");
                var tallest = field.stelae().stream().max(Comparator.comparingInt(TallyField.Stela::notches)).orElseThrow();
                double faceX = tallest.leftX() + 0.5 + right.getStepX() * 0.5, faceZ = tallest.leftZ() + 0.5 + right.getStepZ() * 0.5;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(faceX + faces.getStepX() * 3.2, feet + 2.2, faceZ + faces.getStepZ() * 3.2,
                        faceX, feet + 1 + tallest.height() / 2.0, faceZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-field-stela");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(urn.getX() + 0.5 + faces.getStepX() * 2.6 + right.getStepX() * 0.8, feet + 2.6,
                        urn.getZ() + 0.5 + faces.getStepZ() * 2.6 + right.getStepZ() * 0.8, ledger[0] + 0.5, feet + 2.8, ledger[1] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-field-ledger");

                // Opened by hand, on something of the coast's
                server.runCommand("gamemode creative @a");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    useOn(player, urn);
                    expect(player.containerMenu instanceof HopperMenu, "Using an urn should open its five slots, not " + player.containerMenu);
                    var tile = (PaleUrnTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(urn));
                    boolean material = false;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                    {
                        var stack = tile.getItem(slot);
                        material |= stack.is(VoidHeartItems.BLACK_BLOOD) || stack.is(VoidHeartItems.PILGRIM_CLOTH) || stack.is(ShoresContent.TIDE_GLASS.asItem());
                    }
                    expect(material, "The Tallyman's urn should hold a little of the coast's materials");
                    player.closeContainer();
                });

                // Lingering among the stelae in survival, with the throne's light just gone past, is counted after a while
                String onField = IN_SHORES + "tp @a " + aimedPose(entry[0] + 0.5, entry[1], entry[2] + 0.5, ledger[0] + 0.5, feet + 2, ledger[1] + 0.5);
                server.runCommand(onField);
                server.runCommand("gamemode survival @a");
                server.runCommand("execute as @a run voidheart shores sight 100");
                long startedAt = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
                context.waitTicks(FieldCount.LINGER_TICKS / 2);
                expect(server.computeOnServer(minecraft -> count(minecraft) == null), "Nobody should be counted before lingering a while");
                waitFor(context, server, FieldCount.LINGER_TICKS / 2 + SLACK_TICKS, "Lingering among the stelae should be counted",
                        minecraft -> count(minecraft) != null);
                waitForClient(context, SLACK_TICKS, "The player should see their count in first person", minecraft -> minecraft.level.getEntitiesOfClass(TallyMark.class,
                        minecraft.player.getBoundingBox().inflate(4), mark -> mark.marks(minecraft.player)).size() == 1);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(entry[0] + 0.5, entry[1], entry[2] + 0.5, entry[0] + 0.5 + right.getStepX() * 6 + head.getStepX() * 3,
                        feet + 1.5, entry[2] + 0.5 + right.getStepZ() * 6 + head.getStepZ() * 3));
                hideGui(context, false);
                context.waitTicks(2);
                context.takeScreenshot("shores-field-counted-hud");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(FieldCount.STROKE_TICKS + 5);
                context.takeScreenshot("shores-field-counted");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Stepping off the field lets it fade, and nobody is told of them
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(entry[0] + 0.5 - head.getStepX() * OFF_FIELD, entry[1], entry[2] + 0.5 - head.getStepZ() * OFF_FIELD,
                        midX, feet + 2, midZ));
                waitFor(context, server, FieldCount.FADE_TICKS + SLACK_TICKS, "A count should fade once its player steps off the field",
                        minecraft -> count(minecraft) == null);
                expect(server.computeOnServer(minecraft -> sightingSince(dominion, startedAt) == null), "A faded count should tell nobody");

                // Left to run out among the stelae, it tells the muster where they stood, and a wave sets out
                server.runCommand(onField);
                server.runCommand("execute as @a run voidheart shores sight 100");
                long againAt = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
                waitFor(context, server, FieldCount.LINGER_TICKS + SLACK_TICKS, "Lingering again should be counted again", minecraft -> count(minecraft) != null);
                long countedAt = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
                expect(server.computeOnServer(minecraft -> sightingSince(dominion, againAt) == null), "Nobody should be told of them while their count runs");
                waitFor(context, server, FieldCount.runsOut() + SLACK_TICKS, "A count left to run out should end", minecraft -> count(minecraft) == null);
                server.runOnServer(minecraft ->
                {
                    var sighting = sightingSince(dominion, countedAt);
                    var player = player(minecraft);
                    expect(sighting != null, "A count run out should tell the muster of its player");
                    expect(sighting.at().distManhattan(player.blockPosition()) <= 2, "The muster should be told where they stood, " + player.blockPosition()
                                                                                       + ", not " + sighting.at());
                });
                if (waveComes)
                    waitFor(context, server, WAVE_TIMEOUT_TICKS, "The muster should send its wave to where they stood", minecraft -> MusterWaves.wave(dominion) != null);

                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart shores mark urn reset");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The field's count over the test's player, or null. */
    private static @Nullable TallyMark count(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return VoidShores.level(minecraft).getEntitiesOfClass(TallyMark.class, player.getBoundingBox().inflate(4), mark -> mark.isField() && mark.target() == player)
                .stream().findFirst().orElse(null);
    }

    /** A dominion's newest sighting, if it came at or after a tick. */
    private static ThroneWatch.@Nullable Sighting sightingSince(int dominion, long tick)
    {
        var sighting = ThroneWatch.lastSighting(dominion);
        return sighting != null && sighting.time() >= tick ? sighting : null;
    }
}
