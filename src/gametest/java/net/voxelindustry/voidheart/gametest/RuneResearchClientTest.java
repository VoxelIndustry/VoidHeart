package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryFire;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.rune.BileLitany;
import net.voxelindustry.voidheart.common.content.rune.BossLitanies;
import net.voxelindustry.voidheart.common.content.rune.DragoonBeamLitany;
import net.voxelindustry.voidheart.common.content.rune.FuneraryFlameLitany;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Rune research in a real world: the ley script teaches its glyphs without writing them into what the player learned; carvings mean nothing before it, then
 * teach theirs once each, and a glyph wall cut outside a mausoleum teaches nothing; the boss litanies are in the Blessed Contraption's pool, and once their
 * research is done a staff graven with each casts it: the bile pools and wounds, the funerary flame burns green, the beam burns what it is held on. Each
 * research teaching a litany opens its page.
 */
public class RuneResearchClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos CARVING    = new BlockPos(3, Y, 0);
    private static final int      TOLD_TICKS = 30;
    private static final float    HUSK_HEALTH = 500;
    private static final BlockPos REPOSITORY = new BlockPos(-3, Y, 3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            clearArea(server, 0);
            context.waitTicks(5);

            readingTheWalls(context, server);
            bossLitanies(context, server);
            litanyPages(context, server);
        }
    }

    private static void readingTheWalls(ClientGameTestContext context, TestServerContext server)
    {
        place(server, VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.BROKEN, true));
        readCarving(context, server);
        var unread = context.computeOnClient(minecraft -> Component.translatable(MODID + ".rune.carving.unread").getString());
        expect(overlay(context).equals(unread), "Expected the carving to mean nothing before the ley script, said " + overlay(context));
        expect(server.computeOnServer(minecraft -> knowledge(minecraft).getGlyphs().isEmpty()), "Expected nothing learned before the ley script");

        server.runOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            data.grant(id("ley_glyphs"));
            var tree = Knowledge.tree(minecraft.registryAccess());
            expect(data.knowsGlyph(Glyph.FIERY, tree) && data.knowsGlyph(Glyph.CAST, tree), "Expected the ley script to teach Fiery and Cast");
            expect(!data.knowsGlyph(Glyph.CHAIN, tree), "Expected Chain left to greater glyphs");
            expect(data.getGlyphs().isEmpty(), "Expected research to teach without writing the glyphs into those learned, got " + data.getGlyphs());
        });

        readCarving(context, server);
        expect(server.computeOnServer(minecraft -> knowledge(minecraft).getGlyphs()).equals(EnumSet.of(Glyph.FALL, Glyph.APPROACH)),
                "Expected a broken monolith to teach Fall and Approach, got " + server.computeOnServer(minecraft -> knowledge(minecraft).getGlyphs()));
        expect(overlay(context).contains(context.computeOnClient(minecraft -> Component.translatable(MODID + ".glyph.fall").getString())),
                "Expected the reading named, said " + overlay(context));
        context.takeScreenshot("rune-research-read-monolith");

        // Read once: a second time teaches nothing and says nothing new
        server.runOnServer(minecraft -> player(minecraft).sendOverlayMessage(Component.literal("-")));
        readCarving(context, server);
        expect(overlay(context).equals("-"), "Expected a carving already read to stay silent, said " + overlay(context));

        place(server, VoidHeartBlocks.UNDERWAY_MOSAIC.defaultBlockState());
        readCarving(context, server);
        expect(server.computeOnServer(minecraft -> knowledge(minecraft).getGlyphs()).containsAll(EnumSet.of(Glyph.GAZE, Glyph.FOULED)),
                "Expected the temple mosaic to teach Gaze and Fouled");

        // Voidstone glyphs anyone can cut are no mausoleum wall
        place(server, VoidHeartBlocks.VOIDSTONE_GLYPHS.defaultBlockState());
        readCarving(context, server);
        expect(server.computeOnServer(minecraft -> !knowledge(minecraft).getGlyphs().contains(Glyph.KILL)), "Expected cut voidstone glyphs to teach nothing");
        place(server, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
    }

    private static void bossLitanies(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var pool = Blueprints.pool(Knowledge.tree(minecraft.registryAccess()));
            expect(pool.contains(BossLitanies.FUNERARY_FLAME) && pool.contains(BossLitanies.BILE) && pool.contains(BossLitanies.DRAGOON_BEAM),
                    "Expected the boss litanies in the Blessed Contraption's pool, got " + pool);
            var data = knowledge(minecraft);
            data.attune(4);
            data.grant(id("funerary_flame"));
            data.grant(id("bile"));
            data.grant(id("dragoon_beam"));
        });
        waitForClient(context, TOLD_TICKS, "Expected the client told it knows the boss litanies", minecraft -> Litanies.knows(minecraft.player, BossLitanies.BILE)
                && Litanies.knows(minecraft.player, BossLitanies.FUNERARY_FLAME) && Litanies.knows(minecraft.player, BossLitanies.DRAGOON_BEAM));

        spawnHusk(server);
        giveStaff(server, BileLitany.ARRANGEMENT, Glyph.SUFFERING);
        castAtHusk(context, server);
        waitFor(context, server, 10, "Expected Bile to pour a pool", minecraft -> !minecraft.overworld().getEntities(VoidHeartEntities.BILE_POOL, pool -> true).isEmpty());
        expect(charge(server) == RuneBalance.STAFF_CHARGE - BileLitany.COST, "Expected the litany's cost drawn, holds " + charge(server));
        waitFor(context, server, 40, "Expected the bile to wound the husk", minecraft -> husk(minecraft).getHealth() < HUSK_HEALTH);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() >= player(minecraft).getMaxHealth()), "Expected the caster spared by their bile");
        context.takeScreenshot("rune-research-bile");
        context.waitTicks(120);

        spawnHusk(server);
        giveStaff(server, FuneraryFlameLitany.ARRANGEMENT, Glyph.FIERY);
        castAtHusk(context, server);
        waitFor(context, server, 10, "Expected the funerary flame to burn the husk green", minecraft -> FuneraryFire.burnsGreen(husk(minecraft)));
        context.takeScreenshot("rune-research-funerary-flame");

        spawnHusk(server);
        giveStaff(server, DragoonBeamLitany.ARRANGEMENT, Glyph.FIERY);
        castAtHusk(context, server);
        waitFor(context, server, DragoonBeamLitany.CHARGE_TICKS + DragoonBeamLitany.HIT_INTERVAL * 2, "Expected the Dragoon's beam to burn the husk",
                minecraft -> husk(minecraft).getHealth() < HUSK_HEALTH);
        context.takeScreenshot("rune-research-dragoon-beam");
        context.waitTicks(DragoonBeamLitany.FIRE_TICKS);
    }

    /**
     * Each research teaching a litany offers its page: what a litany is, what this one does, a slate graved with it and the glyphs that must touch.
     */
    private static void litanyPages(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = player.level();
            level.setBlockAndUpdate(REPOSITORY, VoidHeartBlocks.KNOWLEDGE_REPOSITORY.defaultBlockState());
            if (level.getBlockEntity(REPOSITORY) instanceof KnowledgeRepositoryTile repository)
                repository.setOwner(player.getUUID());
            Knowledge.bind(minecraft, player.getUUID(), GlobalPos.of(level.dimension(), REPOSITORY));
            var data = Knowledge.of(minecraft, player.getUUID());
            data.grant(id("ley_glyphs"));
            data.grant(KleinStarLitany.ID);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(REPOSITORY), Direction.UP, REPOSITORY, false));
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(30);

        for (var litany : List.of(KleinStarLitany.ID, BossLitanies.BILE))
        {
            context.runOnClient(client -> ((ResearchScreen) client.gui.screen()).show(litany));
            context.waitTicks(10);
            clickScreen(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).unlockPosition(0)));
            if (!litany.equals(context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pageItem())))
                throw new AssertionError("The research teaching " + litany + " should open its litany's page");
            context.getInput().setCursorPos(2, 2);
            context.waitTicks(5);
            context.takeScreenshot("rune-research-litany-" + litany.getPath());
            clickScreen(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pageClosePosition()));
        }

        context.runOnClient(client -> client.player.closeContainer());
        context.waitFor(client -> client.gui.screen() == null);
    }

    private static void clickScreen(ClientGameTestContext context, int[] guiPosition)
    {
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(guiPosition[0] * scale, guiPosition[1] * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private static void place(TestServerContext server, net.minecraft.world.level.block.state.BlockState state)
    {
        server.runOnServer(minecraft -> minecraft.overworld().setBlock(CARVING, state, Block.UPDATE_ALL));
    }

    private static void readCarving(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 0.5, CARVING.getX(), Y + 0.5, CARVING.getZ() + 0.5);
        context.waitTicks(3);
        rightClick(context);
    }

    private static void spawnHusk(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> true).forEach(net.minecraft.world.entity.Entity::discard);
            var husk = spawn(minecraft, EntityTypes.HUSK, 0.5, Y, 12.5);
            husk.setNoAi(true);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HUSK_HEALTH);
            husk.setHealth(HUSK_HEALTH);
            husk.setPersistenceRequired();
            heal(minecraft);
        });
    }

    private static Husk husk(MinecraftServer minecraft)
    {
        return first(minecraft, EntityTypes.HUSK);
    }

    private static void giveStaff(TestServerContext server, Rune rune, Glyph element)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, rune);
            RuneHolders.setCharge(staff, element, RuneBalance.STAFF_CHARGE);
            var player = player(minecraft);
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
        });
    }

    private static void castAtHusk(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1, 12.5);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(4);
    }

    private static int charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }
}
