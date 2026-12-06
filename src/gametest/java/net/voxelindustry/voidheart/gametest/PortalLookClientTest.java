package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaces;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinker;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.machine.MachineEnergyBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Captures a player's portal through the moments its effect brief names: the rim tracing round from the core, the void spreading, the far side showing,
 * open from the front, aslant, behind and close up on the frame's veins, a sweep for flicker, going dark and lighting again, and torn apart.
 * Asserts only that the client sees the pair open and closed; the look is for review.
 */
public class PortalLookClientTest implements FabricClientGameTest
{
    private static final int F = FLAT_FEET;

    /** The near portal, facing the camera to the north: five wide and six tall, three by four inside. */
    private static final BlockPos NEAR = new BlockPos(0, F, 20);
    private static final BlockPos NEAR_CORE = NEAR.offset(2, 0, 0);
    private static final BlockPos NEAR_SIDE = NEAR.offset(0, 3, 0);
    private static final BlockPos WELL = NEAR_CORE.atY(FLAT_GROUND - 2);
    /** The far portal, facing east onto a few landmarks. */
    private static final BlockPos FAR = new BlockPos(40, F, 20);
    private static final BlockPos FAR_CORE = FAR.offset(0, 0, 2);

    private static final double MID_X = NEAR.getX() + 2.5, MID_Y = F + 3, MID_Z = NEAR.getZ() + 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);
            var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
            boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            try
            {
                scenes(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
                hideGui(context, hudHidden);
            }
        }
    }

    private static void scenes(ClientGameTestContext context, TestServerContext server)
    {
        {

            build(server);
            aimFrom(context, server, MID_X, F, MID_Z - 6, MID_X, MID_Y, MID_Z, 10);
            context.takeScreenshot("portal-look-frames");

            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
                expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(NEAR_CORE), level, NEAR_CORE, Direction.NORTH, player(minecraft), eye),
                        "The near portal should form");
                expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(FAR_CORE), level, FAR_CORE, Direction.EAST, player(minecraft), eye),
                        "The far portal should link");
            });
            waitForClientOpen(context, true);
            for (int at : new int[] { 4, 12, 22, 34, 50 })
            {
                context.waitTicks(at - (at == 4 ? 0 : previous(at)));
                context.takeScreenshot("portal-look-opening-" + at);
            }
            context.waitTicks((int) PortalSurfaceTimeline.length(PortalSurfaceTimeline.Phase.OPENING) + 20);
            context.takeScreenshot("portal-look-open");
            expectClient(context, "The near portal should have been sent its far side", minecraft -> PortalSurfaces.seesThrough(NEAR_CORE));

            aimFrom(context, server, MID_X - 3, F + 1, MID_Z - 3.5, MID_X, MID_Y, MID_Z, 5);
            context.takeScreenshot("portal-look-aslant");
            aimFrom(context, server, MID_X, F, MID_Z - 2.2, MID_X, MID_Y - 0.5, MID_Z, 5);
            context.takeScreenshot("portal-look-close");
            aimFrom(context, server, MID_X, F, MID_Z + 5, MID_X, MID_Y, MID_Z, 5);
            context.takeScreenshot("portal-look-behind");
            aimFrom(context, server, NEAR_SIDE.getX() + 0.5, F + 2, NEAR_SIDE.getZ() - 2, NEAR_SIDE.getX() + 0.5, NEAR_SIDE.getY() + 0.5, NEAR_SIDE.getZ(), 3);
            for (int frame = 0; frame < 8; frame++)
            {
                context.takeScreenshot("portal-look-veins-" + frame);
                context.waitTicks(3);
            }

            server.runCommand("tick freeze");
            for (int step = 0; step < 8; step++)
            {
                aimFrom(context, server, MID_X - 1.5 + step * 0.4, F + 0.2 * step, MID_Z - 4.5 + step * 0.1, MID_X, MID_Y, MID_Z, 2);
                context.takeScreenshot("portal-look-sweep-" + step);
            }
            server.runCommand("tick unfreeze");

            // Out of power: dark, then lit again
            aimFrom(context, server, MID_X, F, MID_Z - 6, MID_X, MID_Y, MID_Z, 3);
            server.runCommand("setblock " + WELL.getX() + " " + WELL.getY() + " " + WELL.getZ() + " dirt");
            waitFor(context, server, MachineEnergyBalance.PORTAL_STARVED_TICKS + 60, "The pair should go dark without power", minecraft -> core(minecraft, NEAR_CORE).isDark());
            for (int at : new int[] { 3, 12, 26 })
            {
                context.waitTicks(at == 3 ? 3 : at - previousDark(at));
                context.takeScreenshot("portal-look-draining-" + at);
            }
            context.waitTicks(20);
            context.takeScreenshot("portal-look-dark");
            server.runCommand("setblock " + WELL.getX() + " " + WELL.getY() + " " + WELL.getZ() + " voidheart:creative_void_well");
            waitFor(context, server, 100, "The pair should light again with power", minecraft -> !core(minecraft, NEAR_CORE).isDark());
            context.waitTicks((int) PortalSurfaceTimeline.length(PortalSurfaceTimeline.Phase.OPENING) + 10);
            context.takeScreenshot("portal-look-relit");

            // Torn: a side broken
            server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(NEAR_SIDE, false));
            waitForClientOpen(context, false);
            for (int at : new int[] { 2, 6, 10 })
            {
                context.waitTicks(at == 2 ? 2 : 4);
                context.takeScreenshot("portal-look-tearing-" + at);
            }
            context.waitTicks(20);
            context.takeScreenshot("portal-look-torn");

            floorAndCeiling(context, server);
        }
    }

    private static final BlockPos FLOOR   = new BlockPos(0, F, 50);
    private static final BlockPos CEILING = new BlockPos(20, F + 6, 50);

    /**
     * A floor linked to a ceiling: looking down through the floor shows the ground under the ceiling, the landmarks on it the same way round.
     */
    private static void floorAndCeiling(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var bricks = VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState();
            for (int z = 0; z < 5; z++)
                for (int x = 0; x < 5; x++)
                    if (x == 0 || x == 4 || z == 0 || z == 4)
                    {
                        level.setBlockAndUpdate(FLOOR.offset(x, 0, z), bricks);
                        level.setBlockAndUpdate(CEILING.offset(x, 0, z), bricks);
                    }
            level.setBlockAndUpdate(FLOOR.offset(1, -3, 0), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            // Under the ceiling: red to the west and north, blue to the east and south
            level.setBlockAndUpdate(CEILING.offset(1, -6, 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(CEILING.offset(1, -5, 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(CEILING.offset(3, -6, 3), Blocks.LAPIS_BLOCK.defaultBlockState());
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
            expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(FLOOR.offset(1, 0, 0)), level, FLOOR.offset(1, 0, 0), Direction.UP,
                    player(minecraft), eye), "The floor should form");
            expect(PortalLinker.voidIronEyeInteract((PortalFrameTile) level.getBlockEntity(CEILING.offset(1, 0, 0)), level, CEILING.offset(1, 0, 0), Direction.DOWN,
                    player(minecraft), eye), "The ceiling should link");
        });
        context.waitTicks((int) PortalSurfaceTimeline.length(PortalSurfaceTimeline.Phase.OPENING) + 30);
        expectClient(context, "The floor should have been sent what lies under the ceiling", minecraft -> PortalSurfaces.seesThrough(FLOOR.offset(1, 0, 0)));
        aimFrom(context, server, FLOOR.getX() + 2.5, F + 4, FLOOR.getZ() - 2, FLOOR.getX() + 2.5, F, FLOOR.getZ() + 2.5, 5);
        context.takeScreenshot("portal-look-floor");
        aimFrom(context, server, CEILING.getX() + 2.5, F, CEILING.getZ() - 3, CEILING.getX() + 2.5, F + 6, CEILING.getZ() + 2.5, 5);
        context.takeScreenshot("portal-look-ceiling");
    }

    private static int previous(int at)
    {
        return switch (at)
        {
            case 12 -> 4;
            case 22 -> 12;
            case 34 -> 22;
            default -> 34;
        };
    }

    private static int previousDark(int at)
    {
        return at == 12 ? 3 : 12;
    }

    private static void build(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            VoidPocketState.getVoidPocketState(level).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID());
            var bricks = VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState();
            for (int y = 0; y < 6; y++)
                for (int x = 0; x < 5; x++)
                    if (x == 0 || x == 4 || y == 0 || y == 5)
                    {
                        level.setBlockAndUpdate(NEAR.offset(x, y, 0), bricks);
                        level.setBlockAndUpdate(FAR.offset(0, y, x), bricks);
                    }
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());

            // What lies in front of the far portal: a gold floor, a red pillar, a lamp and a small tree
            for (int x = 1; x <= 6; x++)
                for (int z = 0; z <= 4; z++)
                    level.setBlockAndUpdate(FAR.offset(x, -1, z), Blocks.GOLD_BLOCK.defaultBlockState());
            for (int y = 0; y < 4; y++)
                level.setBlockAndUpdate(FAR.offset(4, y, 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(FAR.offset(6, 1, 3), Blocks.GLOWSTONE.defaultBlockState());
            for (int y = 0; y < 3; y++)
                level.setBlockAndUpdate(FAR.offset(7, y, 4), Blocks.OAK_LOG.defaultBlockState());
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    level.setBlockAndUpdate(FAR.offset(7 + dx, 3, 4 + dz), Blocks.OAK_LEAVES.defaultBlockState());
            level.setBlockAndUpdate(FAR.offset(9, 0, 2), Blocks.LAPIS_BLOCK.defaultBlockState());
        });
    }

    private static void waitForClientOpen(ClientGameTestContext context, boolean open)
    {
        waitForClient(context, 60, "The client should see the near portal " + (open ? "open" : "closed"), minecraft ->
                minecraft.level != null && minecraft.level.getBlockEntity(NEAR_CORE) instanceof PortalFrameCoreTile core ? core.isLinked() == open : !open);
    }

    private static PortalFrameCoreTile core(MinecraftServer minecraft, BlockPos pos)
    {
        return (PortalFrameCoreTile) minecraft.overworld().getBlockEntity(pos);
    }
}
