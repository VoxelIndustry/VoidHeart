package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the visitation tests share: a World Trawler raised over an armillary, its anchor charged and set in a bubble of the theme asked for, the player
 * standing by it, and a cleared stage off to the side where a visitation's head is shown with nothing in the way.
 */
final class TrawlVisitKit
{
    static final BlockPos CORE  = new BlockPos(0, FLAT_FEET, 0);
    static final BlockPos CROWN = TrawlerLayout.crownOver(CORE);
    static final String DUNGEONS = "voidheart:dungeons";

    private TrawlVisitKit()
    {
    }

    /**
     * Raises a trawler, takes its anchor charged into a depth 1 bubble of that theme and sets it at the bubble's site, the player standing by.
     *
     * @return the bubble, kept since the player's own place moves with the camera
     */
    static DungeonAddress setAnchorIn(ClientGameTestContext context, TestSingleplayerContext world, String theme)
    {
        var server = world.getServer();
        server.runOnServer(TrawlVisitKit::buildTrawler);
        waitFor(context, server, 200, "the trawler should form over its armillary", minecraft -> crown(minecraft).isFormed());
        server.runOnServer(minecraft ->
        {
            ((ArmillaryTile) minecraft.overworld().getBlockEntity(CORE)).setOwner(player(minecraft).getUUID());
            var made = crown(minecraft).newAnchor();
            made.set(TrawlerContent.ANCHOR_CHARGE, made.get(TrawlerContent.ANCHOR_CHARGE).charged(TrawlBalance.MAX_CONTRAVOID));
            crown(minecraft).setItem(TrawlerCrownTile.ANCHOR, made);
        });
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, crown(minecraft).removeItemNoUpdate(TrawlerCrownTile.ANCHOR)));
        server.runCommand("execute as @p at @p run voidheart trawler dive 1 " + theme);
        waitFor(context, server, 200, "the dive should take the player into the bubble", minecraft -> address(minecraft) != null);
        var bubble = server.computeOnServer(TrawlVisitKit::address);
        world.getConnection().waitForChunksRender();

        server.runCommand("execute as @p at @p run voidheart trawler set");
        waitFor(context, server, 20, "the command should set the anchor", minecraft -> anchor(minecraft, bubble) != null);
        standAtSite(context, server, bubble);
        return bubble;
    }

    private static void buildTrawler(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(CORE.below(3), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ARMILLARY_CORE.defaultBlockState());
        for (var part : ArmillaryLayout.base(CORE))
            level.setBlockAndUpdate(part.pos(), part.block().defaultBlockState());
        for (var part : TrawlerLayout.parts())
        {
            var block = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            level.setBlockAndUpdate(CROWN.offset(part.offset()), block.defaultBlockState());
        }
        level.setBlockAndUpdate(CROWN, TrawlerContent.TRAWLER_CROWN.defaultBlockState());
    }

    private static TrawlerCrownTile crown(MinecraftServer minecraft)
    {
        return (TrawlerCrownTile) minecraft.overworld().getBlockEntity(CROWN);
    }

    private static @Nullable DungeonAddress address(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().dimension() == VoidDungeons.WORLD_KEY ? DungeonAddress.at(player.getBlockX(), player.getBlockZ()) : null;
    }

    static BlockPos site(MinecraftServer minecraft, DungeonAddress bubble)
    {
        return TrawlAnchorItem.siteOf(VoidDungeons.level(minecraft), bubble);
    }

    static @Nullable TrawlAnchorEntity anchor(MinecraftServer minecraft, DungeonAddress bubble)
    {
        var anchors = VoidDungeons.level(minecraft).getEntitiesOfClass(TrawlAnchorEntity.class, new AABB(site(minecraft, bubble)).inflate(8));
        return anchors.isEmpty() ? null : anchors.getFirst();
    }

    /** Every mob about the site but the anchor. */
    static List<Mob> waveMobs(MinecraftServer minecraft, DungeonAddress bubble)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(site(minecraft, bubble)).inflate(96),
                mob -> !(mob instanceof TrawlAnchorEntity) && mob.isAlive());
    }

    /** Stands the player flying in the bubble's level, looking from there at that point. */
    static void aimIn(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(3);
    }

    /** The anchor only charges with a player near: one stands just off it, out of the way of what comes. */
    static void standAtSite(ClientGameTestContext context, TestServerContext server, DungeonAddress bubble)
    {
        var site = server.computeOnServer(minecraft -> site(minecraft, bubble));
        aimIn(context, server, site.getX() + 3.5, site.getY() + 3, site.getZ() + 3.5, site.getX() + 0.5, site.getY() + 1, site.getZ() + 0.5);
    }

    /** Skips the charge to just short of the visitation's wave, checking the waves before it pass. */
    static void skipToVisitation(ClientGameTestContext context, TestServerContext server, DungeonAddress bubble)
    {
        int wave = Visitation.wave(1);
        int percent = (Visitation.arrivesAt(wave) - 30) * 100 / TrawlBalance.setChargeTicks(1);
        server.runCommand("execute as @p at @p run voidheart trawler skip " + percent);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> anchor(minecraft, bubble).wavesSent()) == wave, "the waves before the visitation's should be passed");
    }

    /** A cleared floor off to the side of the anchor. */
    static BlockPos stage(MinecraftServer minecraft, DungeonAddress bubble)
    {
        return site(minecraft, bubble).offset(-16, 0, 0);
    }

    static void clearStage(MinecraftServer minecraft, DungeonAddress bubble, BlockState floor)
    {
        var level = VoidDungeons.level(minecraft);
        var stage = stage(minecraft, bubble);
        for (var pos : BlockPos.betweenClosed(stage.offset(-7, -1, -7), stage.offset(7, 8, 7)))
            level.setBlock(pos, pos.getY() < stage.getY() ? floor : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
    }

    /** Looks at a point over the stage's middle from a point round it. */
    static void aimAtStage(ClientGameTestContext context, TestServerContext server, DungeonAddress bubble, double dx, double dy, double dz, double lookY)
    {
        var stage = server.computeOnServer(minecraft -> stage(minecraft, bubble));
        aimIn(context, server, stage.getX() + 0.5 + dx, stage.getY() + dy, stage.getZ() + 0.5 + dz, stage.getX() + 0.5, stage.getY() + lookY, stage.getZ() + 0.5);
    }
}
