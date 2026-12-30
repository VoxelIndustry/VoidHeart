package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageTile;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeedItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Perennial creatures: the sickle cuts a seed of an earth creature for a Void Clot, a second seed withers the first, metal is refused, and killed with a
 * living seed the creature lies fallow, its place held, until releasing it from the organ frees the place.
 */
public class AbominationPerennialClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var knowledge = knowledge(minecraft);
                for (var research : List.of("maker_of_life", "living_sod", "perennial"))
                    knowledge.grant(id(research));
            });
            seedAndFallow(context, server);
            growsBack(context, server);
            heavesForRoom(context, server);
            flesh(context, server);
            looks(context, server);
        }
    }

    private static void seedAndFallow(ClientGameTestContext context, TestServerContext server)
    {
        // Metal never grows back
        var metal = spawn(context, server, "small metal");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(5, new ItemStack(AbominationContent.VOID_CLOT, 4));
            expect(net.voxelindustry.voidheart.common.content.research.Knowledge.hasCompleted(minecraft, player.getUUID(),
                    net.voxelindustry.voidheart.common.content.abomination.Perennials.RESEARCH), "Expected Perennial known");
            cut(minecraft, metal);
            expect(seeds(minecraft) == 0, "Expected no seed cut of a metal creature");
        });
        server.runCommand("execute as @a run voidheart abomination release small");

        // Earth: a seed for a clot, then a second, which withers the first
        var earth = spawn(context, server, "medium earth");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var result = cut(minecraft, earth);
            expect(seeds(minecraft) == 1, "Expected a seed cut of the earth creature, the sickle gave " + result + ", inventory " + player.getInventory().getNonEquipmentItems());
            expect(count(minecraft, AbominationContent.VOID_CLOT) == 3, "Expected the seed to cost a Void Clot");
            var first = PerennialSeedItem.seed(seedStack(minecraft));
            cut(minecraft, earth);
            var roster = AbominationRoster.get(minecraft);
            expect(!roster.seedLives(earth, first.number()), "Expected the second seed to wither the first");
            expect(roster.hasSeed(earth), "Expected the creature to keep a living seed");
        });

        // Killed, it lies fallow: its place is held, and the organ's list says so
        server.runOnServer(minecraft -> body(minecraft, earth).kill(minecraft.overworld()));
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var roster = AbominationRoster.get(minecraft);
            var maker = player(minecraft).getUUID();
            expect(roster.isFallow(earth), "Expected the seeded creature to lie fallow");
            expect(roster.keptBy(maker, FrameSize.MEDIUM).filter(earth::equals).isPresent(), "Expected its place held while it lies fallow");
            expect(roster.keptOf(minecraft, maker).stream().anyMatch(AbominationRoster.Kept::fallow), "Expected the organ's list to show it fallow");
        });

        // Released from the organ, the place is freed and the seed withers
        server.runCommand("execute as @a run voidheart abomination release medium");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var roster = AbominationRoster.get(minecraft);
            expect(roster.keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).isEmpty(), "Expected releasing the fallow creature to free its place");
            expect(!roster.hasSeed(earth) && !roster.isFallow(earth), "Expected its seed withered once released");
            player(minecraft).getInventory().clearContent();
        });
    }

    /**
     * A named earth creature with a seed is killed; its seed is refused while it lives and takes root once it lies fallow; the cabbage grows in the noon
     * light and, ripe, opens on the very creature, named, whole and waiting, its seed spent.
     */
    private static void growsBack(ClientGameTestContext context, TestServerContext server)
    {
        var earth = spawn(context, server, "medium earth");
        var ground = new BlockPos(3, FLAT_GROUND, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(5, new ItemStack(AbominationContent.VOID_CLOT, 2));
            body(minecraft, earth).setCustomName(Component.literal("Clod"));
            cut(minecraft, earth);
            player.setItemInHand(InteractionHand.MAIN_HAND, seedStack(minecraft).copy());
            clearSeeds(minecraft);
            useOn(player, ground);
            expect(!minecraft.overworld().getBlockState(ground.above()).is(AbominationContent.PERENNIAL_CABBAGE), "Expected the seed refused while its creature lives");
            body(minecraft, earth).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
        });
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            useOn(player(minecraft), ground);
            expect(minecraft.overworld().getBlockState(ground.above()).is(AbominationContent.PERENNIAL_CABBAGE), "Expected the seed to take root once fallow");
            expect(AbominationLegacy.get(minecraft).find(player(minecraft).getUUID(), earth).isPresent(), "Expected its death listed while it lies fallow");
        });
        waitFor(context, server, 100, "Expected the earth cabbage to grow in the noon light", minecraft -> cabbage(minecraft, ground.above()).grown() > 0);
        server.runOnServer(minecraft -> cabbage(minecraft, ground.above()).ripen());
        waitFor(context, server, 60, "Expected the ripe cabbage to open on the creature", minecraft -> minecraft.overworld().getEntity(earth) != null);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, earth);
            var roster = AbominationRoster.get(minecraft);
            expect(body.getHealth() == body.getMaxHealth(), "Expected it back whole, health " + body.getHealth());
            expect(body.getCustomName() != null && body.getCustomName().getString().equals("Clod"), "Expected it to keep its name");
            expect(AbominationLegacy.get(minecraft).find(player(minecraft).getUUID(), earth).isEmpty(), "Expected it off the list of the lost once grown back");
            expect(!roster.isFallow(earth) && !roster.hasSeed(earth), "Expected its seed spent and it no longer fallow");
            expect(roster.keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).filter(earth::equals).isPresent(), "Expected it to keep its place");
            expect(minecraft.overworld().getBlockState(ground.above()).isAir(), "Expected the cabbage gone once open");
        });
        context.waitTicks(10);
        aimFrom(context, server, 3.5, FLAT_FEET + 1, 7.5, 3.5, FLAT_FEET + 0.8, 3.5, 10);
        context.takeScreenshot("perennial-regrown");
        server.runCommand("execute as @a run voidheart abomination release medium");
    }

    /** A large body's ripe cabbage under a low roof heaves until the roof is taken away, then opens. */
    private static void heavesForRoom(ClientGameTestContext context, TestServerContext server)
    {
        var large = spawn(context, server, "large earth");
        var ground = new BlockPos(-6, FLAT_GROUND, 3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(5, new ItemStack(AbominationContent.VOID_CLOT, 1));
            cut(minecraft, large);
            player.setItemInHand(InteractionHand.MAIN_HAND, seedStack(minecraft).copy());
            clearSeeds(minecraft);
            body(minecraft, large).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
        });
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            useOn(player(minecraft), ground);
            minecraft.overworld().setBlockAndUpdate(ground.above(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            cabbage(minecraft, ground.above()).ripen();
        });
        waitFor(context, server, 60, "Expected the large cabbage to heave under the roof", minecraft ->
                minecraft.overworld().getBlockState(ground.above()).getValue(PerennialCabbageBlock.HEAVING));
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(large) == null), "Expected no large body out under the roof");
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(ground.above(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
        waitFor(context, server, 60, "Expected the large cabbage to open once there is room", minecraft -> minecraft.overworld().getEntity(large) != null);
        server.runCommand("execute as @a run voidheart abomination release large");
    }

    /**
     * A flesh cabbage planted far from where its creature died waits unfed; Quickened Blood poured on it feeds it; its maker breaking it gets the seed back.
     */
    private static void flesh(ClientGameTestContext context, TestServerContext server)
    {
        var meat = spawn(context, server, "small flesh");
        var ground = new BlockPos(-6, FLAT_GROUND, 20);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(5, new ItemStack(AbominationContent.VOID_CLOT, 1));
            cut(minecraft, meat);
            player.setItemInHand(InteractionHand.MAIN_HAND, seedStack(minecraft).copy());
            clearSeeds(minecraft);
            body(minecraft, meat).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
        });
        context.waitTicks(30);
        server.runOnServer(minecraft -> useOn(player(minecraft), ground));
        context.waitTicks(60);
        expect(server.computeOnServer(minecraft -> cabbage(minecraft, ground.above()).grown() == 0), "Expected the flesh cabbage unfed far from any death");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.QUICKENED_BLOOD));
            useOn(player, ground.above());
        });
        waitFor(context, server, 60, "Expected Quickened Blood to feed the flesh cabbage", minecraft -> cabbage(minecraft, ground.above()).grown() > 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.gameMode.destroyBlock(ground.above());
        });
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(ground.above()).inflate(2), item -> item.getItem().is(AbominationContent.PERENNIAL_SEED)).isEmpty()),
                "Expected the broken cabbage to give its seed back");
        server.runCommand("kill @e[type=item]");
        server.runCommand("execute as @a run voidheart abomination release small");
    }

    /**
     * Each stage of both forms side by side, a flesh heart beating, each creature curled dark inside its last stage, and the leaves peeling back half
     * way with the creature unfolding.
     */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        var earth = new net.voxelindustry.voidheart.common.content.abomination.AbominationDesign(FrameSize.SMALL,
                net.voxelindustry.voidheart.common.content.abomination.FrameForm.EARTH, net.voxelindustry.voidheart.common.content.abomination.BloodTier.MAKER,
                List.of(net.voxelindustry.voidheart.common.content.abomination.AbominationPart.LEGS), java.util.Set.of(),
                net.voxelindustry.voidheart.common.content.abomination.Calling.COMPANION, 77);
        var flesh = new net.voxelindustry.voidheart.common.content.abomination.AbominationDesign(FrameSize.MEDIUM,
                net.voxelindustry.voidheart.common.content.abomination.FrameForm.FLESH, net.voxelindustry.voidheart.common.content.abomination.BloodTier.QUICKENED,
                List.of(), java.util.Set.of(), net.voxelindustry.voidheart.common.content.abomination.Calling.COMPANION, 91);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int stage = 0; stage <= PerennialCabbageTile.LAST_STAGE; stage++)
                for (int form = 0; form < 2; form++)
                {
                    var pos = new BlockPos(10 + stage * 2, FLAT_FEET, 10 + form * 2);
                    level.setBlockAndUpdate(pos, AbominationContent.PERENNIAL_CABBAGE.defaultBlockState()
                            .setValue(PerennialCabbageBlock.STAGE, stage).setValue(PerennialCabbageBlock.FLESH, form == 1));
                    cabbage(minecraft, pos).plant(new net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeed(UUID.randomUUID(),
                            UUID.randomUUID(), form == 1 ? flesh : earth, 0, java.util.Optional.empty()));
                    cabbage(minecraft, pos).grownTo((stage + 0.4F) / (PerennialCabbageTile.LAST_STAGE + 1));
                }
        });
        hideGui(context, true);
        aimFrom(context, server, 13.5, FLAT_FEET + 2.5, 16.5, 13.5, FLAT_FEET + 0.3, 11, 20);
        context.takeScreenshot("perennial-stages");
        aimFrom(context, server, 17.5, FLAT_FEET + 1.1, 14.6, 16.5, FLAT_FEET + 0.3, 11.5, 10);
        context.takeScreenshot("perennial-ripe-close");
        aimFrom(context, server, 12.5, FLAT_FEET + 1.0, 14.3, 12.5, FLAT_FEET + 0.2, 12.5, 4);
        context.takeScreenshot("perennial-heart-beat-a");
        context.waitTicks(7);
        context.takeScreenshot("perennial-heart-beat-b");

        // Peeling back half way, the creature unfolding
        for (int form = 0; form < 2; form++)
        {
            var pos = new BlockPos(16, FLAT_FEET, 10 + form * 2);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(PerennialCabbageBlock.PEELING, true));
                cabbage(minecraft, pos).showPeeling(level.getGameTime() - PerennialCabbageTile.PEEL_TICKS / 2);
            });
        }
        context.waitTicks(3);
        aimFrom(context, server, 18.5, FLAT_FEET + 1.4, 15.5, 16.5, FLAT_FEET + 0.3, 11.5, 2);
        context.takeScreenshot("perennial-peeling");
        hideGui(context, false);
    }

    static PerennialCabbageTile cabbage(MinecraftServer minecraft, BlockPos pos)
    {
        return (PerennialCabbageTile) minecraft.overworld().getBlockEntity(pos);
    }

    /** Takes every seed out of the inventory, so the next cut is the only one counted. */
    static void clearSeeds(MinecraftServer minecraft)
    {
        var inventory = player(minecraft).getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (slot != inventory.getSelectedSlot() && inventory.getItem(slot).is(AbominationContent.PERENNIAL_SEED))
                inventory.setItem(slot, ItemStack.EMPTY);
    }

    static UUID spawn(ClientGameTestContext context, TestServerContext server, String sizeAndForm)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + sizeAndForm);
        context.waitTicks(5);
        return server.computeOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(6), mob -> !mob.isNoAi()).getFirst();
            body.setNoAi(true);
            return body.getUUID();
        });
    }

    static net.minecraft.world.InteractionResult cut(MinecraftServer minecraft, UUID id)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
        return player.interactOn(body(minecraft, id), InteractionHand.MAIN_HAND, body(minecraft, id).position());
    }

    static Abomination body(MinecraftServer minecraft, UUID id)
    {
        return (Abomination) minecraft.overworld().getEntity(id);
    }

    static int seeds(MinecraftServer minecraft)
    {
        return count(minecraft, AbominationContent.PERENNIAL_SEED);
    }

    static ItemStack seedStack(MinecraftServer minecraft)
    {
        var inventory = player(minecraft).getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (inventory.getItem(slot).is(AbominationContent.PERENNIAL_SEED))
                return inventory.getItem(slot);
        return ItemStack.EMPTY;
    }

    static int count(MinecraftServer minecraft, net.minecraft.world.item.Item item)
    {
        var inventory = player(minecraft).getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (inventory.getItem(slot).is(item))
                count += inventory.getItem(slot).getCount();
        return count;
    }
}
