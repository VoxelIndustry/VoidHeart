package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.VoidHarvest;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Void and Offering on real blocks: voidstone, a bottle o' enchanting and an Experience Skull attune collectors through the real interaction, a fissure
 * trickles Void into the collector beside it and none into one out of reach, and an Offering collector drinks orbs whole and draws on a skull near it.
 * The armillary's Void is checked in ArmillaryClientTest, once a way stands open.
 */
public class VoidOfferingEssenceClientTest implements FabricClientGameTest
{
    private static final int FEET = -60;

    private static final BlockPos FISSURE        = new BlockPos(30, FEET, 0);
    private static final BlockPos VOID_COLLECTOR = FISSURE.offset(3, 0, 0);
    private static final BlockPos FAR_COLLECTOR  = FISSURE.offset(-12, 0, 0);

    private static final BlockPos ORB_COLLECTOR   = new BlockPos(30, FEET, 30);
    private static final BlockPos SKULL_COLLECTOR = new BlockPos(30, FEET, 50);
    private static final BlockPos SKULL           = SKULL_COLLECTOR.offset(3, 0, 0);

    private static final int ORB_POINTS   = 7;
    private static final int SKULL_POINTS = 100;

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
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            checkAttunement(server);
            checkVoidFromFissure(context, server);
            checkOfferingFromOrbs(context, server);
            checkOfferingFromSkull(context, server);
        }
    }

    private static void checkAttunement(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = level(minecraft);
            attune(minecraft, VOID_COLLECTOR, VoidHeartBlocks.VOIDSTONE, EssenceRegistry.VOID);
            attune(minecraft, FAR_COLLECTOR, VoidHeartBlocks.VOIDSTONE, EssenceRegistry.VOID);
            expect(level.getBlockState(VOID_COLLECTOR.above()).isAir(), "attuning with voidstone also placed the voidstone");

            attune(minecraft, ORB_COLLECTOR, Items.EXPERIENCE_BOTTLE, EssenceRegistry.OFFERING);
            expect(level.getEntitiesOfClass(net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle.class,
                    new AABB(ORB_COLLECTOR).inflate(8)).isEmpty(), "attuning with a bottle o' enchanting also threw it");

            attune(minecraft, SKULL_COLLECTOR, VoidHeartBlocks.EXPERIENCE_SKULL, EssenceRegistry.OFFERING);
            expect(level.getBlockState(SKULL_COLLECTOR.above()).isAir(), "attuning with an Experience Skull also placed the skull");
        });
    }

    private static void attune(MinecraftServer minecraft, BlockPos pos, ItemLike catalyst, EssenceType expected)
    {
        var level = level(minecraft);
        level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(catalyst));
        useOn(player, pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var type = collector(minecraft, pos).storage().type();
        expect(type == expected, catalyst.asItem() + " attuned the collector to " + type.identifier() + ", expected " + expected.identifier());
    }

    private static void checkVoidFromFissure(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> level(minecraft).setBlockAndUpdate(FISSURE, VoidFissureContent.VOID_FISSURE.defaultBlockState()));
        waitFor(context, server, VoidHarvest.EMIT_TICKS * 3, "a fissure gave no Void to the collector beside it",
                minecraft -> collector(minecraft, VOID_COLLECTOR).storage().amount() > 0);
        server.runOnServer(minecraft ->
        {
            int held = collector(minecraft, VOID_COLLECTOR).storage().amount();
            int perPour = VoidHarvest.fromFissure(1);
            expect(held % perPour == 0, "a width 1 fissure gave " + held + " Void, not a multiple of its pour of " + perPour);
            expect(collector(minecraft, FAR_COLLECTOR).storage().amount() == 0, "a fissure gave Void to a collector out of reach");
        });

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, FISSURE.getX() + 1.5, FEET, FISSURE.getZ() - 4, FISSURE.getX() + 2, FEET + 0.3, FISSURE.getZ() + 0.5, 5);
        waitForPour(context, server, VOID_COLLECTOR);
        context.takeScreenshot("void-fissure-strands");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    private static void checkOfferingFromOrbs(ClientGameTestContext context, TestServerContext server)
    {
        // Far from the orbs, which would otherwise fly to the player
        server.runCommand("tp @a 0 " + FEET + " -40");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
                level(minecraft).addFreshEntity(new ExperienceOrb(level(minecraft), ORB_COLLECTOR.getX() + 2.5, FEET, ORB_COLLECTOR.getZ() + 0.5, ORB_POINTS)));
        waitFor(context, server, OfferingHarvest.DRAW_TICKS * 3, "an Offering collector did not drink the orb beside it",
                minecraft -> collector(minecraft, ORB_COLLECTOR).storage().amount() > 0);
        server.runOnServer(minecraft ->
        {
            int held = collector(minecraft, ORB_COLLECTOR).storage().amount();
            expect(held == OfferingHarvest.essenceOf(ORB_POINTS), "an orb of " + ORB_POINTS + " points gave " + held + " Offering");
            expect(level(minecraft).getEntitiesOfClass(ExperienceOrb.class, new AABB(ORB_COLLECTOR).inflate(8)).isEmpty(), "the drunk orb is still there");
        });
    }

    private static void checkOfferingFromSkull(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = level(minecraft);
            level.setBlockAndUpdate(SKULL, VoidHeartBlocks.EXPERIENCE_SKULL.defaultBlockState());
            skull(minecraft).setExperience(SKULL_POINTS);
        });
        waitFor(context, server, OfferingHarvest.DRAW_TICKS * 3, "an Offering collector drew nothing from the skull beside it",
                minecraft -> collector(minecraft, SKULL_COLLECTOR).storage().amount() > 0);
        server.runOnServer(minecraft ->
        {
            int held = collector(minecraft, SKULL_COLLECTOR).storage().amount();
            int taken = SKULL_POINTS - skull(minecraft).getExperience();
            expect(taken > 0 && taken <= OfferingHarvest.SKULL_POINTS_PER_DRAW * 2, "a draw took " + taken + " points from the skull");
            expect(held == OfferingHarvest.essenceOf(taken), "the skull gave up " + taken + " points but the collector holds " + held + " Offering");
        });

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, SKULL_COLLECTOR.getX() + 1.5, FEET, SKULL_COLLECTOR.getZ() - 4, SKULL_COLLECTOR.getX() + 2, FEET + 0.3, SKULL_COLLECTOR.getZ() + 0.5,
                5);
        waitForPour(context, server, SKULL_COLLECTOR);
        context.takeScreenshot("offering-skull-strands");
        context.getInput().pressKey(InputConstants.KEY_F1);

        waitFor(context, server, OfferingHarvest.DRAW_TICKS * (SKULL_POINTS / OfferingHarvest.SKULL_POINTS_PER_DRAW + 3), "the collector did not empty the skull",
                minecraft -> skull(minecraft).getExperience() == 0);
        server.runOnServer(minecraft -> expect(collector(minecraft, SKULL_COLLECTOR).storage().amount() == OfferingHarvest.essenceOf(SKULL_POINTS),
                "an emptied skull of " + SKULL_POINTS + " points gave " + collector(minecraft, SKULL_COLLECTOR).storage().amount() + " Offering"));
    }

    /**
     * Waits for the next pour, then until the strands have grown most of the way: they take 20 ticks to reach the collector and start retracting after 30.
     */
    private static void waitForPour(ClientGameTestContext context, TestServerContext server, BlockPos pos)
    {
        int before = server.computeOnServer(minecraft -> collector(minecraft, pos).storage().amount());
        waitFor(context, server, 60, "no pour came to the collector at " + pos, minecraft -> collector(minecraft, pos).storage().amount() != before);
        context.waitTicks(18);
    }

    private static RavenousCollectorTile collector(MinecraftServer minecraft, BlockPos pos)
    {
        if (level(minecraft).getBlockEntity(pos) instanceof RavenousCollectorTile collector)
            return collector;
        throw new AssertionError("No collector at " + pos);
    }

    private static ExperienceSkullTile skull(MinecraftServer minecraft)
    {
        if (level(minecraft).getBlockEntity(SKULL) instanceof ExperienceSkullTile skull)
            return skull;
        throw new AssertionError("No skull at " + SKULL);
    }

    private static ServerLevel level(MinecraftServer minecraft)
    {
        return minecraft.overworld();
    }
}
