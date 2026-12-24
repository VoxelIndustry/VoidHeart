package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Kernacian Mess can't be built round: it cuts its way out of a cage, leaps out of one nothing breaks, fells a pillar its target stands on, shoots
 * through a wall and burns through one, and is never smothered.
 */
public class WalledMessClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int FLOOR = UnderwayLevels.MIN_Y + FOUNDRY_FLOOR;
    private static final int CAGE = 2, CAGE_HEIGHT = 7;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft -> Ateliers.at(VoidDaedalus.level(minecraft).getSeed(),
                    DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ())));
            expect(site != null, "Not in an atelier");
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(CENTRE_X, CENTRE_Z + 26) + 0.5, UnderwayLevels.MIN_Y + GALLERY_FLOOR + 1,
                    site.worldZ(CENTRE_X, CENTRE_Z + 26) + 0.5, site.worldX(CENTRE_X, CENTRE_Z) + 0.5, FLOOR + 2, site.worldZ(CENTRE_X, CENTRE_Z) + 0.5));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("execute as @a run voidheart atelier lights on");
            server.runCommand("execute as @a run voidheart atelier mess spawn");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            server.runCommand("execute as @a run voidheart atelier mess wake");
            waitFor(context, server, WAKE_TICKS + 40, "The Mess never woke", minecraft -> mess(minecraft, site).action() == Action.STALKING);

            cutsOutOfACage(context, server, site);
            leapsOutOfWhatNothingBreaks(context, server, site);
            fellsAPillar(context, server, site);
            shootsThroughAWall(context, server, site);
            burnsThroughAWall(context, server, site);
            server.runCommand("effect clear @a");
        }
    }

    private static void cutsOutOfACage(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        lay(server, site, 0, Blocks.OBSIDIAN);
        int built = server.computeOnServer(minecraft -> standing(minecraft, site, Blocks.OBSIDIAN));
        // Off the chart, where it could only have shot at them from its cage
        fight(context, server, site, 25);
        context.takeScreenshot("walled-mess-caged");
        waitFor(context, server, 200, "The caged Mess never broke out", minecraft -> standing(minecraft, site, Blocks.OBSIDIAN) < built);
        waitFor(context, server, 400, () -> "The caged Mess stayed in its cage at " + server.computeOnServer(minecraft -> mess(minecraft, site).position() + " " + mess(minecraft, site).action()),
                minecraft -> fromCentre(minecraft, site) > CAGE + 2);
        context.takeScreenshot("walled-mess-out");
        rest(context, server, site);
    }

    private static void leapsOutOfWhatNothingBreaks(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        lay(server, site, 0, Blocks.BEDROCK);
        fight(context, server, site, 25);
        waitFor(context, server, SHUT_IN_TICKS + 400, "The Mess never leapt out of bedrock", minecraft -> fromCentre(minecraft, site) > CAGE + 2);
        server.runOnServer(minecraft -> expect(standing(minecraft, site, Blocks.BEDROCK) > 0, "The Mess broke bedrock"));
        rest(context, server, site);
    }

    private static void fellsAPillar(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        int tall = 8;
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (int up = 1; up <= tall; up++)
                level.setBlockAndUpdate(at(site, 9).atY(FLOOR + up), Blocks.STONE.defaultBlockState());
        });
        fight(context, server, site, 9, tall);
        waitFor(context, server, 600, () -> "The Mess never felled the pillar: " + server.computeOnServer(minecraft -> mess(minecraft, site).position() + " " + mess(minecraft, site).action()),
                minecraft -> player(minecraft).getY() < FLOOR + 3);
        rest(context, server, site);
    }

    private static void shootsThroughAWall(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        wallBefore(server, site, 1);
        fight(context, server, site, 18);
        server.runCommand("effect clear @a minecraft:resistance");
        float before = server.computeOnServer(minecraft ->
        {
            expect(mess(minecraft, site).perform(Action.ARBALEST), "The Mess would not shoot");
            return player(minecraft).getHealth();
        });
        waitFor(context, server, ARBALEST_AIM + 5, "The bolt stopped at a wall a block thick", minecraft -> player(minecraft).getHealth() < before);
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        rest(context, server, site);
    }

    private static void burnsThroughAWall(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("execute as @a run voidheart atelier mess half");
        fight(context, server, site, 18);
        waitFor(context, server, 200, "The Mess never opened its chest", minecraft -> mess(minecraft, site).coreOpen() && mess(minecraft, site).action() != Action.OPENING);
        // Laid only now, so nothing it did while its chest opened has touched the wall
        wallBefore(server, site, 3);
        int before = server.computeOnServer(minecraft ->
        {
            // Out from under its gantry, whose frame stops a beam
            mess(minecraft, site).snapTo(Vec3.atBottomCenterOf(at(site, 5)));
            expect(mess(minecraft, site).perform(Action.BEAM), "The Mess would not beam");
            return standing(minecraft, site, Blocks.STONE);
        });
        waitFor(context, server, 80, () -> "The beam burnt " + (before - server.computeOnServer(minecraft -> standing(minecraft, site, Blocks.STONE))) + " of " + before + " blocks away, the Mess "
                + server.computeOnServer(minecraft -> mess(minecraft, site).action() + " at " + mess(minecraft, site).position() + " aiming at " + mess(minecraft, site).spot()), minecraft -> standing(minecraft, site, Blocks.STONE) <= before - 3);
        context.takeScreenshot("walled-mess-beam");
        rest(context, server, site);
    }

    /** Puts a cage round the middle of the chart, roofed and close round where the Mess stands. */
    private static void lay(TestServerContext server, AtelierSite site, int out, Block of)
    {
        server.runOnServer(minecraft ->
        {
            centre(minecraft, site);
            var middle = at(site, 0);
            for (var pos : BlockPos.betweenClosed(middle.offset(-CAGE, 0, -CAGE), middle.offset(CAGE, CAGE_HEIGHT, CAGE)))
            {
                boolean shell = Math.max(Math.abs(pos.getX() - middle.getX()), Math.abs(pos.getZ() - middle.getZ())) == CAGE || pos.getY() == middle.getY() + CAGE_HEIGHT;
                if (shell && VoidDaedalus.level(minecraft).getBlockState(pos).isAir())
                    VoidDaedalus.level(minecraft).setBlockAndUpdate(pos, of.defaultBlockState());
            }
        });
    }

    /** A wall across the way from the middle to the south, seven blocks before the player's place. */
    private static void wallBefore(TestServerContext server, AtelierSite site, int thick)
    {
        server.runOnServer(minecraft ->
        {
            centre(minecraft, site);
            for (int deep = 0; deep < thick; deep++)
                for (int across = -3; across <= 3; across++)
                    for (int up = 1; up <= 5; up++)
                        VoidDaedalus.level(minecraft).setBlockAndUpdate(at(site, 14 + deep).offset(across, 0, 0).atY(FLOOR + up), Blocks.STONE.defaultBlockState());
        });
    }

    /** A place so far south of the chart's middle, on its floor. */
    private static BlockPos at(AtelierSite site, int south)
    {
        return new BlockPos(site.worldX(CENTRE_X, CENTRE_Z), FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z) + south);
    }

    private static void fight(ClientGameTestContext context, TestServerContext server, AtelierSite site, int south)
    {
        fight(context, server, site, south, 0);
    }

    /** Puts the player so far south of the middle in survival, over the floor by so much, or on the balcony past the chart. */
    private static void fight(ClientGameTestContext context, TestServerContext server, AtelierSite site, int south, int up)
    {
        var to = Vec3.atBottomCenterOf(at(site, south)).add(0, south > ARENA_RADIUS ? GALLERY_FLOOR - FOUNDRY_FLOOR : up, 0);
        var mess = server.computeOnServer(minecraft -> mess(minecraft, site).position());
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(to.x, to.y, to.z, mess.x, mess.y + 3, mess.z));
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).setGameMode(GameType.SURVIVAL);
        });
    }

    /** Ends a bout: the player out of it, the Mess idle in the middle and the chart cleared of what was built. */
    private static void rest(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("gamemode creative @a");
        waitFor(context, server, LEAP_CROUCH + LEAP_FLIGHT + WEDGED_TICKS + 100, "The Mess never settled", minecraft -> mess(minecraft, site).action() == Action.STALKING);
        server.runOnServer(minecraft ->
        {
            for (var pos : hall(site))
                if (built(minecraft, pos, Blocks.OBSIDIAN) || built(minecraft, pos, Blocks.BEDROCK) || built(minecraft, pos, Blocks.STONE))
                    VoidDaedalus.level(minecraft).setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var mess = mess(minecraft, site);
            expect(mess.getHealth() == mess.getMaxHealth() || mess.coreOpen(), "What was built round it harmed the Mess: " + mess.getHealth());
            centre(minecraft, site);
        });
    }

    private static Iterable<BlockPos> hall(AtelierSite site)
    {
        int reach = (int) ARENA_RADIUS;
        return BlockPos.betweenClosed(at(site, 0).offset(-reach, 0, -reach), at(site, 0).offset(reach, 9, reach));
    }

    private static boolean built(MinecraftServer minecraft, BlockPos pos, Block of)
    {
        return VoidDaedalus.level(minecraft).getBlockState(pos).is(of);
    }

    private static int standing(MinecraftServer minecraft, AtelierSite site, Block of)
    {
        int standing = 0;
        for (var pos : hall(site))
            if (built(minecraft, pos, of))
                standing++;
        return standing;
    }

    private static void centre(MinecraftServer minecraft, AtelierSite site)
    {
        mess(minecraft, site).snapTo(Vec3.atBottomCenterOf(at(site, 0)));
    }

    private static double fromCentre(MinecraftServer minecraft, AtelierSite site)
    {
        var mess = mess(minecraft, site).position();
        var centre = Vec3.atBottomCenterOf(at(site, 0));
        return Math.hypot(mess.x - centre.x, mess.z - centre.z);
    }

    private static KernacianMess mess(MinecraftServer minecraft, AtelierSite site)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(KernacianMess.class, new AABB(at(site, 0)).inflate(ARENA_RADIUS + 2, 30, ARENA_RADIUS + 2));
        expect(!found.isEmpty(), "No Kernacian Mess on the star chart");
        return found.getFirst();
    }
}
