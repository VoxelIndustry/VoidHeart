package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.heart.VoidHeartTile;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormer;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.PocketBlueprint;
import net.voxelindustry.voidheart.common.world.pocket.PocketBuilder;
import net.voxelindustry.voidheart.common.world.pocket.PocketGrid;
import net.voxelindustry.voidheart.common.world.pocket.PocketPlan;
import net.voxelindustry.voidheart.common.world.pocket.PocketVariant;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;

import java.util.UUID;

/**
 * Every pocket variant, in the original pocket size, seen from inside.
 */
public class VoidPocketClientTest implements FabricClientGameTest
{
    private static final int PREVIEW_Z = 2048;
    private static final int SPACING = 256;
    private static final long SEED = 987654321L;
    private static final int WIDE_FOV = 110;
    private static final int DEFAULT_FOV = 70;

    private static ServerLevel voidWorld(MinecraftServer server)
    {
        return server.getLevel(VoidHeart.VOID_WORLD_KEY);
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            context.waitTicks(10);
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.options.fov().set(WIDE_FOV);
            });
            context.getInput().pressKey(InputConstants.KEY_F1);

            checkRealPocket(server);
            checkPocketCommand(context, server);
            checkAdminCommands(context, server);

            for (var variant : PocketVariant.values())
            {
                var heart = new BlockPos(SPACING * (variant.ordinal() + 1), 64, PREVIEW_Z);
                var blueprint = new PocketBlueprint(variant, SEED + variant.ordinal() * 7919L);
                server.runOnServer(minecraft -> checkBuilt(minecraft, heart, blueprint));
                visit(context, server, world.getConnection()::waitForChunksRender, variant, heart, blueprint);
            }

            checkPreviewCommand(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
            context.runOnClient(minecraft -> minecraft.options.fov().set(DEFAULT_FOV));
        }
    }

    /**
     * Looking up a player without a pocket used to reserve one with nothing built, after which the altar refused to create theirs.
     */
    private static void checkPocketCommand(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart pocket @a");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            if (VoidPocketState.getVoidPocketState(voidWorld(minecraft)).hasPocket(player.getUUID()))
                throw new AssertionError("Looking up a missing pocket should not reserve one");
            if (player.level() == voidWorld(minecraft))
                throw new AssertionError("Looking up a missing pocket should not send anyone to the void");

            VoidPocketState.getVoidPocketState(voidWorld(minecraft)).createPocket(voidWorld(minecraft), player.getUUID());
        });

        server.runCommand("execute as @a run voidheart pocket @a");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var heart = VoidPocketState.getVoidPocketState(voidWorld(minecraft)).getHeartData(player.getUUID()).pocketPos();
            if (player.level() != voidWorld(minecraft) || player.blockPosition().distManhattan(heart) > 2)
                throw new AssertionError("The command should send its caller to an existing pocket, got " + player.position() + " for a heart at " + heart);
        });
    }

    private static VoidHeartData heartData(MinecraftServer minecraft)
    {
        var player = minecraft.getPlayerList().getPlayers().getFirst();
        return VoidPocketState.getVoidPocketState(voidWorld(minecraft)).getHeartData(player.getUUID());
    }

    private static void assertHeart(MinecraftServer minecraft, String when)
    {
        var player = minecraft.getPlayerList().getPlayers().getFirst();
        var heart = heartData(minecraft).pocketPos();
        if (!(voidWorld(minecraft).getBlockEntity(heart) instanceof VoidHeartTile tile) || !player.getUUID().equals(tile.getPlayerID()))
            throw new AssertionError(when + ", the heart should stand owned by its player, got " + voidWorld(minecraft).getBlockState(heart));
    }

    /**
     * The caller already has a pocket from {@link #checkPocketCommand} and stands in it.
     */
    private static void checkAdminCommands(ClientGameTestContext context, TestServerContext server)
    {
        // Something left in the arrival space and a mob roaming the pocket, which a rebuild should both clear
        server.runOnServer(minecraft ->
        {
            var heart = heartData(minecraft).pocketPos();
            voidWorld(minecraft).setBlockAndUpdate(heart.above(2), Blocks.GOLD_BLOCK.defaultBlockState());
            var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(voidWorld(minecraft), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            stand.snapTo(heart.getX() + 3.5, heart.getY() + 2, heart.getZ() + 3.5, 0, 0);
            voidWorld(minecraft).addFreshEntity(stand);
        });
        // High in the jungle pocket the caller is inside it, but outside the frozen lake's bounds, which sit lower
        var oldHeart = server.computeOnServer(minecraft -> heartData(minecraft).pocketPos());
        server.runCommand("execute in voidheart:void run tp @a " + (oldHeart.getX() + 0.5) + " " + (oldHeart.getY() + 12) + " " + (oldHeart.getZ() + 0.5));
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            if (!heartData(minecraft).contains(player.blockPosition()) || PocketVariant.FROZEN_LAKE.profile().heartRise() <= heartData(minecraft).heartRise())
                throw new AssertionError("The scene should start with the caller high in a pocket whose heart rises less than a frozen lake's, got " + player.position() + " and rise " + heartData(minecraft).heartRise());
        });
        server.runCommand("execute as @a run voidheart pocket rebuild @a " + PocketVariant.FROZEN_LAKE.getSerializedName());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var heartData = heartData(minecraft);
            var heart = heartData.pocketPos();
            var level = voidWorld(minecraft);
            if (heartData.variant().orElse(null) != PocketVariant.FROZEN_LAKE)
                throw new AssertionError("A rebuild should save its variant, got " + heartData.variant());
            if (heartData.heartRise() != PocketVariant.FROZEN_LAKE.profile().heartRise())
                throw new AssertionError("A rebuild should take its variant's heart rise, got " + heartData.heartRise());
            assertHeart(minecraft, "After a rebuild");
            if (!level.getBlockState(heart.above(2)).isAir())
                throw new AssertionError("A rebuild should wipe what stood in the pocket, got " + level.getBlockState(heart.above(2)));
            if (level.getBlockState(heart.below()).isAir())
                throw new AssertionError("A rebuild should give the heart ground");
            var box = new net.minecraft.world.phys.AABB(heart).inflate(PocketGrid.WALL_REACH);
            if (!level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, box).isEmpty())
                throw new AssertionError("A rebuild should remove what roamed the pocket");
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            if (!heartData.contains(player.blockPosition()))
                throw new AssertionError("A rebuild should keep its caller inside, got " + player.position());
        });

        var rebuiltHeart = server.computeOnServer(minecraft -> heartData(minecraft).pocketPos());
        look(server, rebuiltHeart, 0.5, 1.2, 0.5, 8.5, 0.5, 6.5);
        context.waitTicks(10);
        context.takeScreenshot("pocket-command-rebuilt-frozen-lake");

        // Their reports go to the server log, as execute keeps the server as the output
        server.runCommand("execute as @a run voidheart pocket info");
        server.runCommand("voidheart pocket list");

        server.runCommand("voidheart pocket flexion @a 5");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            int attunement = VoidGrafts.attunementOf(minecraft, minecraft.getPlayerList().getPlayers().getFirst().getUUID());
            if (heartData(minecraft).maxFlexion(attunement) != 5)
                throw new AssertionError("Flexion should be set to 5, got " + heartData(minecraft).maxFlexion(attunement));
            heartData(minecraft).addPortal(minecraft.overworld(), new BlockPos(0, -60, 0));
        });
        server.runCommand("voidheart pocket portals @a prune");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            if (heartData(minecraft).portalsCount() != 0)
                throw new AssertionError("Pruning should forget a portal with no core, got " + heartData(minecraft).portalKeySet());
            voidWorld(minecraft).setBlockAndUpdate(heartData(minecraft).pocketPos(), Blocks.AIR.defaultBlockState());
        });
        server.runCommand("voidheart pocket heart @a");
        context.waitTicks(2);
        server.runOnServer(minecraft -> assertHeart(minecraft, "After the heart command"));

        server.runCommand("voidheart pocket delete @a");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            if (heartData(minecraft) == null)
                throw new AssertionError("Delete without confirm should keep the pocket");
        });
        var deletedHeart = new BlockPos[] { server.computeOnServer(minecraft -> heartData(minecraft).pocketPos()) };
        server.runCommand("voidheart pocket delete @a confirm");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            if (heartData(minecraft) != null)
                throw new AssertionError("Delete with confirm should forget the pocket");
            if (!voidWorld(minecraft).getBlockState(deletedHeart[0]).isAir() || !voidWorld(minecraft).getBlockState(deletedHeart[0].below()).isAir())
                throw new AssertionError("Delete should wipe the pocket's blocks");
            if (player.level() == voidWorld(minecraft))
                throw new AssertionError("Delete should send those inside away");
        });

        server.runCommand("voidheart pocket create @a " + PocketVariant.LAGOON.getSerializedName());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var heartData = heartData(minecraft);
            if (heartData == null || heartData.variant().orElse(null) != PocketVariant.LAGOON)
                throw new AssertionError("Create should make a pocket of the given variant, got " + (heartData == null ? null : heartData.variant()));
            if (!heartData.pocketPos().equals(deletedHeart[0]))
                throw new AssertionError("A deleted pocket's place should be free again, got " + heartData.pocketPos() + " instead of " + deletedHeart[0]);
            assertHeart(minecraft, "After create");
        });
    }

    private static void checkPreviewCommand(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart pocket_preview " + PocketVariant.JUNGLE.getSerializedName() + " 3");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            if (player.level() != voidWorld(minecraft) || player.getX() < 1_000_000)
                throw new AssertionError("The preview should send its caller to a far away pocket, got " + player.position());
        });
    }

    private static void checkRealPocket(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = voidWorld(minecraft);
            var state = VoidPocketState.getVoidPocketState(level);
            var player = UUID.randomUUID();
            state.createPocket(level, player);

            var heart = state.getHeartData(player).pocketPos();
            if (!level.getBlockState(heart).is(VoidHeartBlocks.VOID_HEART))
                throw new AssertionError("A created pocket should hold its heart, got " + level.getBlockState(heart));

            for (var inside : new BlockPos[] { heart.above(), heart.offset(7, 2, 7), heart.offset(-7, 2, -7) })
            {
                if (!PortalFormer.isInPocket(level, inside, player))
                    throw new AssertionError("Portals at " + inside + " should count as inside the pocket");
            }
            if (PortalFormer.isInPocket(level, heart.offset(9, 0, 0), player) || PortalFormer.isInPocket(level, heart.offset(0, 30, 0), player))
                throw new AssertionError("Places beyond the pocket wall should not count as inside it");
        });
    }

    private static void checkBuilt(MinecraftServer minecraft, BlockPos heart, PocketBlueprint blueprint)
    {
        var level = voidWorld(minecraft);
        var plan = PocketBuilder.build(level, heart, blueprint);
        var grid = plan.grid();

        int azurium = 0, rubrum = 0, cinnabar = 0, sulfur = 0, wallHoles = 0;
        for (int y = grid.bottom(); y <= grid.top(); y++)
        {
            for (int z = -PocketGrid.WALL_REACH; z <= PocketGrid.WALL_REACH; z++)
            {
                for (int x = -PocketGrid.WALL_REACH; x <= PocketGrid.WALL_REACH; x++)
                {
                    var state = level.getBlockState(heart.offset(x, y, z));
                    if (grid.isBoundary(x, y, z) && !state.is(VoidHeartBlocks.POCKET_WALL))
                        wallHoles++;
                    if (state.is(VoidHeartBlocks.SMALL_AZURIUM_BUNDLE) || state.is(VoidHeartBlocks.MEDIUM_AZURIUM_BUNDLE) || state.is(VoidHeartBlocks.LARGE_AZURIUM_BUNDLE))
                        azurium++;
                    if (state.is(VoidHeartBlocks.SMALL_RUBRUM_BUNDLE) || state.is(VoidHeartBlocks.MEDIUM_RUBRUM_BUNDLE) || state.is(VoidHeartBlocks.LARGE_RUBRUM_BUNDLE))
                        rubrum++;
                    if (state.is(Blocks.CINNABAR))
                        cinnabar++;
                    if (state.is(Blocks.SULFUR))
                        sulfur++;
                }
            }
        }

        var name = blueprint.variant().getSerializedName();
        VoidHeart.LOGGER.info("Pocket test: " + name + " holds " + azurium + " azurium and " + rubrum + " rubrum bundles, of " + plan.crystals().size() + " planned, "
                + cinnabar + " cinnabar and " + sulfur + " sulfur of " + plan.deposits().size() + " planned, with " + plan.decor().size() + " decorations");
        if (wallHoles > 0)
            throw new AssertionError(name + " has " + wallHoles + " holes in its pocket wall");
        if (azurium < PocketPlan.MINIMUM_CRYSTALS_PER_TYPE || rubrum < PocketPlan.MINIMUM_CRYSTALS_PER_TYPE)
            throw new AssertionError(name + " placed " + azurium + " azurium and " + rubrum + " rubrum bundles");
        if (cinnabar + sulfur != plan.deposits().size() || cinnabar == 0 || sulfur == 0)
            throw new AssertionError(name + " placed " + cinnabar + " cinnabar and " + sulfur + " sulfur of " + plan.deposits().size() + " planned");
        if (!level.getBlockState(heart.above()).isAir() || !level.getBlockState(heart.above(2)).isAir())
            throw new AssertionError(name + " does not leave room to arrive above the heart");
        if (level.getBlockState(heart.below()).is(Blocks.AIR))
            throw new AssertionError(name + " leaves the heart without ground");
    }

    private static void visit(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, PocketVariant variant, BlockPos heart, PocketBlueprint blueprint)
    {
        var name = variant.getSerializedName();

        look(server, heart, 0.5, 1.2, 0.5, 8.5, 0.5, 6.5);
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(15);
        context.takeScreenshot("pocket-" + name + "-high");

        look(server, heart, 0.5, 1.2, 0.5, -7.5, 0.5, -6.5);
        context.waitTicks(10);
        context.takeScreenshot("pocket-" + name + "-high-opposite");

        look(server, heart, 0.5, 8 - variant.profile().heartRise(), 0.5, 5.5, -1.5, 3.5);
        context.waitTicks(10);
        context.takeScreenshot("pocket-" + name + "-arrival");
    }

    private static void look(TestServerContext server, BlockPos heart, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in voidheart:void run tp @a " + (heart.getX() + x) + " " + (heart.getY() + y) + " " + (heart.getZ() + z)
                + " facing " + (heart.getX() + targetX) + " " + (heart.getY() + targetY) + " " + (heart.getZ() + targetZ));
    }
}
