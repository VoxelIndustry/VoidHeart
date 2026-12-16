package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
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
