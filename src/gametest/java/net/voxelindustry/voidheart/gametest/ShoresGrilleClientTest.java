package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorGate;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The grille across the Precentor's gatehouse in the Shores: down for a player who has seen none of the six pilgrims fall, so they walk into it and stop;
 * lifting course by course from the bottom once they have seen the six, so they walk through; staying up while they stand at it and coming down from the
 * top once they leave, stopping over a cow standing under it until the cow is gone, and over a wedged stone while crushing a cobweb; and lifting for a player who has seen none of the six themselves once
 * a covenant mate has, coming down again when they leave that covenant. Takes pictures of it shut, lifting, up and coming down.
 */
public class ShoresGrilleClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** Long enough for the whole grille to lift or come down. */
    private static final int MOVE_TICKS          = 200;
    /** How far from the grille the player stands before it, and how far off they go to leave it. */
    private static final double BEFORE = 3.5;
    /** How far back from the grille its pictures are taken. */
    private static final double SEEN_FROM = 9.5;
    private static final double AWAY   = PrecentorGate.NEAR + 12;
    private static final UUID   MATE   = UUID.fromString("b2b2b2b2-0000-4000-8000-0000000000b2");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var citadel = plan.citadel(ShoresPlan.PRECENTOR_DOMINION);
                expect(plan.pilgrim(ShoresPlan.PRECENTOR_DOMINION) == ShoresPilgrim.PRECENTOR, "The middle dominion should be the Precentor's");
                var grille = citadel.grille();
                int floor = grille.getFirst()[1];
                int top = grille.getLast()[1];
                int gz = grille.getFirst()[2];
                double middleX = citadel.axis() + 0.5;
                double lookY = floor + (top - floor) / 2.0;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // Before it, having seen none of the six fall, it stays down
                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores pilgrim unseen");
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("gamemode survival @a");
                context.waitTicks(SETTLE_TICKS * 2);
                // Told so, seen from further back with the message showing
                server.runCommand(in + aimedPose(middleX, floor, gz + SEEN_FROM, middleX, lookY, gz + 0.5));
                hideGui(context, false);
                context.waitTicks(5);
                context.takeScreenshot("shores-grille-shut");
                hideGui(context, true);
                server.runOnServer(minecraft ->
                {
                    expect(down(minecraft, grille) == grille.size(), "The grille should stay down for one who has seen none of the six fall");
                    expect(walkInto(minecraft, middleX, floor, gz) > gz + 1, "The grille should stop the player walking into it");
                });

                // Having seen the six, it lifts from the bottom and they walk through
                server.runCommand("execute as @a run voidheart shores pilgrim seen");
                server.runCommand(in + aimedPose(middleX, floor, gz + PrecentorGate.NEAR - 0.5, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should start lifting", minecraft -> lowestDown(minecraft, grille) > floor + 3);
                context.takeScreenshot("shores-grille-lifting");
                waitFor(context, server, MOVE_TICKS, "The grille should lift for one who has seen the six fall", minecraft -> down(minecraft, grille) == 0);
                context.waitTicks(5);
                context.takeScreenshot("shores-grille-up");
                server.runOnServer(minecraft -> expect(walkInto(minecraft, middleX, floor, gz) < gz, "The player should walk under the lifted grille"));
                context.waitTicks(SETTLE_TICKS * 2);
                server.runOnServer(minecraft -> expect(down(minecraft, grille) == 0, "The grille should stay up while the player stands at it"));

                // Once they leave it, it comes down from the top
                server.runCommand(in + aimedPose(middleX, floor, gz + AWAY, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should start coming down", minecraft -> down(minecraft, grille) > grille.size() / 3);
                server.runOnServer(minecraft -> expect(level(minecraft).getBlockState(cell(grille.getLast())).is(ShoresContent.PRECENTOR_GRILLE),
                        "The grille should come down from the top"));
                context.takeScreenshot("shores-grille-lowering");
                waitFor(context, server, MOVE_TICKS, "The grille should come down once the player leaves", minecraft -> down(minecraft, grille) == grille.size());

                // A cow standing under it stops it over the cow until the cow is gone
                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should lift again", minecraft -> down(minecraft, grille) == 0);
                int cow = server.computeOnServer(minecraft ->
                {
                    var beast = EntityTypes.COW.create(level(minecraft), EntitySpawnReason.COMMAND);
                    beast.setNoAi(true);
                    beast.snapTo(middleX, floor, gz + 0.5, 0, 0);
                    level(minecraft).addFreshEntity(beast);
                    return beast.getId();
                });
                server.runCommand(in + aimedPose(middleX, floor, gz + AWAY, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should come down onto the cow", minecraft -> courseDown(minecraft, grille, floor + 2));
                context.waitTicks(SETTLE_TICKS * 2);
                server.runOnServer(minecraft -> expect(!courseDown(minecraft, grille, floor + 1) && !courseDown(minecraft, grille, floor),
                        "The grille should stop over the cow"));
                context.takeScreenshot("shores-grille-held");
                server.runOnServer(minecraft -> level(minecraft).getEntity(cow).discard());
                waitFor(context, server, MOVE_TICKS, "The grille should shut once the cow is gone", minecraft -> down(minecraft, grille) == grille.size());

                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should lift for the wedge", minecraft -> down(minecraft, grille) == 0);
                var stone = new BlockPos(grille.getFirst()[0], floor + 1, gz);
                var web = stone.above(2);
                server.runOnServer(minecraft ->
                {
                    level(minecraft).setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
                    level(minecraft).setBlockAndUpdate(web, Blocks.COBWEB.defaultBlockState());
                });
                server.runCommand(in + aimedPose(middleX, floor, gz + AWAY, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should come down onto the stone", minecraft -> courseDown(minecraft, grille, floor + 2));
                context.waitTicks(SETTLE_TICKS * 2);
                server.runOnServer(minecraft ->
                {
                    expect(level(minecraft).getBlockState(web).is(ShoresContent.PRECENTOR_GRILLE), "The grille should crush a cobweb in its way");
                    expect(level(minecraft).getBlockState(stone).is(Blocks.STONE), "The grille should leave a wedged stone whole");
                    expect(!courseDown(minecraft, grille, floor + 1) && !courseDown(minecraft, grille, floor), "The grille should stop over the stone");
                });
                server.runOnServer(minecraft -> level(minecraft).removeBlock(stone, false));
                waitFor(context, server, MOVE_TICKS, "The grille should shut once the stone is out", minecraft -> down(minecraft, grille) == grille.size());

                // A covenant mate's sightings lift it too, and leaving the covenant lets it down again
                server.runCommand("execute as @a run voidheart shores pilgrim unseen");
                server.runOnServer(minecraft ->
                {
                    ShoresPilgrim.SIX.forEach(kind -> PilgrimState.get(minecraft).see(MATE, kind));
                    var self = player(minecraft).getUUID();
                    var covenants = Covenants.get(minecraft);
                    expect(covenants.change(book -> book.invite(MATE, self)).done() && covenants.change(book -> book.accept(self, MATE)).done(),
                            "The player should join the mate's covenant");
                });
                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                waitFor(context, server, MOVE_TICKS, "The grille should lift for one whose covenant has seen the six fall", minecraft -> down(minecraft, grille) == 0);
                server.runOnServer(minecraft -> Covenants.get(minecraft).change(book -> book.leave(player(minecraft).getUUID())));
                waitFor(context, server, MOVE_TICKS, "The grille should come down once the player leaves the covenant",
                        minecraft -> down(minecraft, grille) == grille.size());
                server.runOnServer(minecraft -> PilgrimState.get(minecraft).forget(MATE));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static net.minecraft.server.level.ServerLevel level(MinecraftServer minecraft)
    {
        return VoidShores.level(minecraft);
    }

    private static BlockPos cell(int[] cell)
    {
        return new BlockPos(cell[0], cell[1], cell[2]);
    }

    /** How many of the grille's blocks are down. */
    private static int down(MinecraftServer minecraft, List<int[]> grille)
    {
        return (int) grille.stream().filter(cell -> level(minecraft).getBlockState(cell(cell)).is(ShoresContent.PRECENTOR_GRILLE)).count();
    }

    /** The height of the grille's lowest course still down, or past its top if none is. */
    private static int lowestDown(MinecraftServer minecraft, List<int[]> grille)
    {
        return grille.stream().filter(cell -> level(minecraft).getBlockState(cell(cell)).is(ShoresContent.PRECENTOR_GRILLE)).mapToInt(cell -> cell[1]).min()
                .orElse(Integer.MAX_VALUE);
    }

    private static boolean courseDown(MinecraftServer minecraft, List<int[]> grille, int y)
    {
        return grille.stream().filter(cell -> cell[1] == y).allMatch(cell -> level(minecraft).getBlockState(cell(cell)).is(ShoresContent.PRECENTOR_GRILLE));
    }

    /** Stands the player just before the grille and has them walk three blocks on inland, returning where they end up. */
    private static double walkInto(MinecraftServer minecraft, double x, int floor, int gz)
    {
        var player = player(minecraft);
        player.teleportTo(level(minecraft), x, floor, gz + 1.5, Set.of(), 180, 0, true);
        player.move(MoverType.SELF, new Vec3(0, 0, -3));
        double z = player.getZ();
        player.teleportTo(level(minecraft), x, floor, gz + BEFORE, Set.of(), 180, 0, true);
        return z;
    }
}
