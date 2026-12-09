package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.minecraft.sounds.SoundEvent;

import java.util.List;
import java.util.UUID;

/**
 * A glass bottle set in the athanor brews into searing oil once an alembic tops it: the crucibles' sulfur and quicksilver go in, and the intake draws
 * the fiery essence it needs from a storage its relay reaches. Each moment of the brew is heard, and a brew whose base is swapped fails aloud.
 */
public class AthanorClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;
    private static final BlockPos INTAKE = new BlockPos(0, GROUND_Y, 0);
    private static final BlockPos CORE = INTAKE.above();
    private static final BlockPos ALEMBIC = CORE.above();
    private static final BlockPos SULFUR_CRUCIBLE = CORE.east();
    private static final BlockPos QUICKSILVER_CRUCIBLE = CORE.west();
    // On the diagonal, so the stone under the crucibles stays out of the relay's sight of the intake
    private static final BlockPos RELAY = new BlockPos(-3, GROUND_Y, -3);
    private static final BlockPos STORAGE = new BlockPos(-5, GROUND_Y, -3);

    private static final int STORED = 2000;
    private static final int FIERY_NEEDED = 500;

    private static final double MOUTH_Y = CORE.getY() + 7 / 16D;
    // The bubbling comes by chance, so it is only checked to resolve
    private static final List<SoundEvent> BREW_SOUNDS = List.of(VoidHeartSounds.ATHANOR_GATHER, VoidHeartSounds.ATHANOR_IGNITE,
            VoidHeartSounds.ATHANOR_SIMMER, VoidHeartSounds.ATHANOR_FINISH, VoidHeartSounds.ATHANOR_FINISH_HISS);
    private static final List<SoundEvent> ALL_SOUNDS = List.of(VoidHeartSounds.ATHANOR_GATHER, VoidHeartSounds.ATHANOR_IGNITE,
            VoidHeartSounds.ATHANOR_SIMMER, VoidHeartSounds.ATHANOR_BUBBLE, VoidHeartSounds.ATHANOR_FINISH, VoidHeartSounds.ATHANOR_FINISH_HISS,
            VoidHeartSounds.ATHANOR_FAIL);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamemode creative @a");
            server.runOnServer(AthanorClientTest::buildWithoutAlembic);
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            aimFrom(context, server, 0.5, GROUND_Y, -2.5, 0.5, MOUTH_Y, 0.5, 10);
            context.takeScreenshot("athanor-parts-idle");

            // The bottle goes in by a real click on the core's mouth
            server.runCommand("item replace entity @a weapon.mainhand with glass_bottle");
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            if (!server.computeOnServer(minecraft -> athanor(minecraft).getStack().is(Items.GLASS_BOTTLE)))
                throw new AssertionError("Expected the clicked glass bottle in the athanor");

            // One reagent clicked in, the other set
            aimFrom(context, server, 3.5, GROUND_Y, 0.5, SULFUR_CRUCIBLE.getX() + 0.5, CORE.getY() + 0.5, 0.5, 5);
            server.runCommand("item replace entity @a weapon.mainhand with sulfur");
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                if (!crucible(minecraft, SULFUR_CRUCIBLE).getStack().is(Items.SULFUR))
                    throw new AssertionError("Expected the clicked sulfur in its crucible");
                crucible(minecraft, QUICKSILVER_CRUCIBLE).setStack(new ItemStack(VoidHeartItems.QUICKSILVER));
            });

            context.waitTicks(3 * AthanorTile.CHECK_INTERVAL);
            if (server.computeOnServer(minecraft -> athanor(minecraft).isBrewing()))
                throw new AssertionError("Expected no brew without an alembic");

            // The alembic is placed by a real click on top of the core, which keeps its bottle
            aimFrom(context, server, 0.5, GROUND_Y + 1.5, -1.5, 0.5, CORE.getY() + 1, 0.5, 5);
            server.runCommand("item replace entity @a weapon.mainhand with voidheart:alembic");
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                if (!minecraft.overworld().getBlockState(ALEMBIC).is(VoidHeartBlocks.ALEMBIC))
                    throw new AssertionError("Expected the clicked alembic placed on the core, found " + minecraft.overworld().getBlockState(ALEMBIC));
                if (!athanor(minecraft).getStack().is(Items.GLASS_BOTTLE))
                    throw new AssertionError("Expected the core to keep its bottle, got " + athanor(minecraft).getStack());
            });
            // Searing oil is locked until whoever set the base has its research
            context.waitTicks(3 * AthanorTile.CHECK_INTERVAL);
            if (server.computeOnServer(minecraft -> athanor(minecraft).isBrewing()))
                throw new AssertionError("Expected no brew before its research");
            // Whoever set the base is told once what the brew waits for, not again at every check
            if (!GameTestKit.overlay(context).contains("Needs research"))
                throw new AssertionError("Expected the owner told the brew needs research, the action bar shows: " + GameTestKit.overlay(context));
            context.runOnClient(minecraft -> minecraft.gui.hud.setOverlayMessage(Component.empty(), false));
            context.waitTicks(3 * AthanorTile.CHECK_INTERVAL);
            if (GameTestKit.overlay(context).contains("Needs research"))
                throw new AssertionError("Expected the owner told only once that the brew needs research, it came back");
            try (var sounds = HeardSounds.listen(context, ALL_SOUNDS))
            {
                // Handed to someone who knows it and isn't online, it brews all the same
                server.runOnServer(minecraft ->
                {
                    var away = UUID.randomUUID();
                    Knowledge.of(minecraft, away).grant(Identifier.fromNamespaceAndPath("voidheart", "sulfur_rite"));
                    try
                    {
                        var owner = AthanorTile.class.getDeclaredField("owner");
                        owner.setAccessible(true);
                        owner.set(athanor(minecraft), away);
                    }
                    catch (ReflectiveOperationException e)
                    {
                        throw new AssertionError(e);
                    }
                });
                // The relay links what it sees on its next scan, then the intake draws on the next check
                try
                {
                    context.waitFor(minecraft -> athanor(minecraft).isBrewing(), 200);
                }
                catch (AssertionError timedOut)
                {
                    var state = server.computeOnServer(minecraft ->
                    {
                        var athanor = athanor(minecraft);
                        return "layout " + athanor.getLayout() + ", recipe " + athanor.getCurrentRecipe() + ", gathered " + athanor.getGathered()
                                + ", recipes known " + VoidHeartRecipes.ATHANOR_CATEGORY.getVanillaRecipes().size()
                                + ", storage fiery " + storage(minecraft).amountOf(EssenceRegistry.FIERY)
                                + (minecraft.overworld().getBlockEntity(RELAY) instanceof RavenousRelayTile relay ? ", relay receivers " + relay.linkedReceivers() : ", no relay");
                    });
                    throw new AssertionError("Expected the athanor to start brewing: " + state, timedOut);
                }
                server.runOnServer(minecraft ->
                {
                    int left = storage(minecraft).amountOf(EssenceRegistry.FIERY);
                    if (left != STORED - FIERY_NEEDED)
                        throw new AssertionError("Expected the intake to draw " + FIERY_NEEDED + " fiery, the storage holds " + left);
                });

                aimFrom(context, server, 0.5, GROUND_Y, -2.5, 0.5, MOUTH_Y, 0.5, 10);
                context.takeScreenshot("athanor-brewing-front");
                aimFrom(context, server, 0.5, GROUND_Y + 0.6, -1.4, 0.5, MOUTH_Y, 0.5, 4);
                context.takeScreenshot(TestScreenshotOptions.of("athanor-brewing-mouth-close").withSize(1280, 720));
                aimFrom(context, server, -2.8, GROUND_Y + 2, -2.8, 0.5, CORE.getY() + 0.8, 0.5, 4);
                context.takeScreenshot("athanor-brewing-corner");
                aimFrom(context, server, 2.5, GROUND_Y + 3, 3.5, 0.5, CORE.getY() + 0.8, 0.5, 4);
                context.takeScreenshot("athanor-brewing-back");
                aimFrom(context, server, 0.5, GROUND_Y + 2.2, -0.9, 0.5, ALEMBIC.getY() + 0.9, 0.5, 4);
                context.takeScreenshot(TestScreenshotOptions.of("athanor-alembic-top").withSize(1280, 720));

                // Jade over the core while it brews
                context.getInput().pressKey(InputConstants.KEY_F1);
                aimFrom(context, server, 0.5, GROUND_Y, -2.5, 0.5, MOUTH_Y, 0.5, 20);
                context.takeScreenshot("athanor-brewing-jade");
                context.getInput().pressKey(InputConstants.KEY_F1);

                context.waitFor(minecraft -> !athanor(minecraft).isBrewing(), 400);
                server.runOnServer(minecraft ->
                {
                    if (!athanor(minecraft).getStack().is(VoidHeartItems.SEARING_OIL))
                        throw new AssertionError("Expected searing oil in the athanor, got " + athanor(minecraft).getStack());
                    if (!crucible(minecraft, SULFUR_CRUCIBLE).getStack().isEmpty() || !crucible(minecraft, QUICKSILVER_CRUCIBLE).getStack().isEmpty())
                        throw new AssertionError("Expected the brew to use both reagents");
                    if (!athanor(minecraft).getGathered().isEmpty())
                        throw new AssertionError("Expected the brew to use the gathered essence, left " + athanor(minecraft).getGathered());
                    if (storage(minecraft).amountOf(EssenceRegistry.FIERY) != STORED - FIERY_NEEDED)
                        throw new AssertionError("Expected no essence drawn beyond the brew's");
                    // A Core is a Dragoon's worth, so it brews several flasks
                    var kernacian = VoidHeartRecipes.ATHANOR_CATEGORY.getVanillaRecipes().stream()
                            .filter(recipe -> recipe.getOutput().is(VoidHeartItems.KERNACIAN_OIL)).findFirst().orElseThrow();
                    if (kernacian.getOutput().getCount() != 4)
                        throw new AssertionError("Expected four flasks of Kernacian Oil per Core, got " + kernacian.getOutput());
                });
                // The brew is heard: kindled, simmering, essence dripping in, done with a hiss; a base swapped mid-brew kills its fire. The swap
                // leaves the searing oil in the core, as the captures and the drops below expect
                server.runOnServer(minecraft ->
                {
                    crucible(minecraft, SULFUR_CRUCIBLE).setStack(new ItemStack(Items.SULFUR));
                    crucible(minecraft, QUICKSILVER_CRUCIBLE).setStack(new ItemStack(VoidHeartItems.QUICKSILVER));
                    athanor(minecraft).setStack(null, new ItemStack(Items.GLASS_BOTTLE));
                });
                context.waitFor(minecraft -> athanor(minecraft).isBrewing(), 200);
                sounds.expect(BREW_SOUNDS, "an athanor brew");
                server.runOnServer(minecraft -> athanor(minecraft).setStack(null, new ItemStack(VoidHeartItems.SEARING_OIL)));
                sounds.waitFor(VoidHeartSounds.ATHANOR_FAIL, 40, "a brew whose base was swapped was never heard failing");
                server.runOnServer(minecraft ->
                {
                    if (athanor(minecraft).isBrewing())
                        throw new AssertionError("Expected swapping the base to stop the brew");
                });
            }

            aimFrom(context, server, 0.5, GROUND_Y, -2.5, 0.5, MOUTH_Y, 0.5, 10);
            context.takeScreenshot("athanor-done-front");

            // Jade over the core, then the items in hand
            context.getInput().pressKey(InputConstants.KEY_F1);
            server.runCommand("item replace entity @a weapon.mainhand with voidheart:athanor");
            context.waitTicks(20);
            context.takeScreenshot("athanor-jade-and-hand");
            for (var item : new String[]{"alembic", "crucible", "aspect_intake", "salt", "quicksilver", "searing_oil"})
            {
                server.runCommand("item replace entity @a weapon.mainhand with voidheart:" + item);
                // Long enough for the hand to finish raising the new item
                context.waitTicks(15);
                context.takeScreenshot("athanor-hand-" + item);
            }

            server.runCommand("clear @a");
            server.runCommand("give @a voidheart:athanor");
            server.runCommand("give @a voidheart:alembic");
            server.runCommand("give @a voidheart:crucible");
            server.runCommand("give @a voidheart:aspect_intake");
            server.runCommand("give @a voidheart:salt");
            server.runCommand("give @a voidheart:quicksilver");
            server.runCommand("give @a voidheart:searing_oil");
            for (var brew : new String[]{"concussive_oil", "arcane_oil", "kernacian_oil", "ember_draught", "stillwater", "bulwark_elixir", "insight_elixir",
                    "clarity_draught", "seething_steel_flask"})
                server.runCommand("give @a voidheart:" + brew);
            // The survival inventory shows every slot, the creative one only the hotbar
            server.runCommand("gamemode survival @a");
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(10);
            context.takeScreenshot("athanor-inventory");
            var tooltips = context.computeOnClient(minecraft ->
            {
                var tooltipContext = net.minecraft.world.item.Item.TooltipContext.of(minecraft.level);
                var flag = net.minecraft.world.item.TooltipFlag.NORMAL;
                return new String[]{
                        String.join("|", new ItemStack(VoidHeartBlocks.ATHANOR).getTooltipLines(tooltipContext, minecraft.player, flag).stream().map(line -> line.getString()).toList()),
                        String.join("|", new ItemStack(VoidHeartItems.QUICKSILVER).getTooltipLines(tooltipContext, minecraft.player, flag).stream().map(line -> line.getString()).toList())};
            });
            if (!tooltips[0].contains("Are you proud now Master Thaumaturge?"))
                throw new AssertionError("Expected the athanor's lore in its tooltip, got " + tooltips[0]);
            if (!tooltips[1].equals("Quicksilver"))
                throw new AssertionError("Expected quicksilver to show only its name, got " + tooltips[1]);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);

            // Breaking the core and a filled crucible drops them with what they held
            server.runOnServer(minecraft ->
            {
                crucible(minecraft, SULFUR_CRUCIBLE).setStack(new ItemStack(Items.SULFUR));
                var level = minecraft.overworld();
                level.destroyBlock(CORE, true);
                level.destroyBlock(SULFUR_CRUCIBLE, true);
            });
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var drops = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CORE).inflate(3)).stream().map(ItemEntity::getItem).toList();
                for (var expected : new ItemStack[]{new ItemStack(VoidHeartBlocks.ATHANOR), new ItemStack(VoidHeartItems.SEARING_OIL),
                        new ItemStack(VoidHeartBlocks.CRUCIBLE), new ItemStack(Items.SULFUR)})
                {
                    if (drops.stream().noneMatch(drop -> drop.is(expected.getItem())))
                        throw new AssertionError("Expected " + expected.getItem() + " among the drops, got " + drops);
                }
            });
        }
    }

    private static void buildWithoutAlembic(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(INTAKE, VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ATHANOR.defaultBlockState());
        // Under the ground, it powers the brews
        level.setBlockAndUpdate(INTAKE.below(2), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(SULFUR_CRUCIBLE.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(QUICKSILVER_CRUCIBLE.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(SULFUR_CRUCIBLE, VoidHeartBlocks.CRUCIBLE.defaultBlockState());
        level.setBlockAndUpdate(QUICKSILVER_CRUCIBLE, VoidHeartBlocks.CRUCIBLE.defaultBlockState());
        level.setBlockAndUpdate(RELAY, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        level.setBlockAndUpdate(STORAGE, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        storage(minecraft).receive(EssenceRegistry.FIERY, STORED);
    }

    /**
     * Places the player's feet there and turns their eyes toward the point.
     */
    private static void aimFrom(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z, int settleTicks)
    {
        double dx = x - feetX;
        double dy = y - (feetY + 1.62);
        double dz = z - feetZ;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        server.runCommand("tp @a " + feetX + " " + feetY + " " + feetZ + " " + yaw + " " + pitch);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(settleTicks);
    }

    private static ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    private static AthanorTile athanor(MinecraftServer minecraft)
    {
        return (AthanorTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static AthanorTile athanor(Minecraft minecraft)
    {
        return (AthanorTile) minecraft.level.getBlockEntity(CORE);
    }

    private static CrucibleTile crucible(MinecraftServer minecraft, BlockPos pos)
    {
        return (CrucibleTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static RavenousStorageTile storage(MinecraftServer minecraft)
    {
        return (RavenousStorageTile) minecraft.overworld().getBlockEntity(STORAGE);
    }
}
