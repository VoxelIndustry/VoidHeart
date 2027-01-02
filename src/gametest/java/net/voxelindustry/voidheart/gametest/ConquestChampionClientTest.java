package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;

import java.util.Optional;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** A world's champion met through a portal: told of once as it comes out, daylight round it on the table, and a share of what it leaves kept for them. */
public class ConquestChampionClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final BlockPos TABLE   = new BlockPos(0, Y, -6);
    private static final BlockPos ANCHOR  = TABLE.offset(-1, 0, -1);
    private static final BlockPos CORE    = new BlockPos(3, Y + 2, 6);
    private static final int      WAIT    = 1200;
    private static final int      SENT    = 60;
    private static final int      ROLLS   = 400;
    private static final String   OUT     = "The march is on your landing";
    private static final String   SHARE   = "your share of what it left behind was kept here for you";
    private static final String   DOWN    = "The daylight has gone out";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -1 " + Y + " -7 1 " + Y + " -5 voidheart:oculus_table");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    for (int x = -1; x <= 1; x++)
                        for (int z = -1; z <= 1; z++)
                            OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
                    player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
                    player.getInventory().setSelectedSlot(0);
                    useOn(player, TABLE);
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                    leaves(minecraft);
                });
                comesOut(context, server);
                falls(context, server);
                withNoPortal(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void leaves(MinecraftServer minecraft)
    {
        var table = minecraft.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("conquest/champion")));
        int shards = 0;
        for (int roll = 0; roll < ROLLS; roll++)
        {
            var left = table.getRandomItems(new LootParams.Builder(minecraft.overworld()).create(LootContextParamSets.EMPTY));
            expect(left.stream().filter(stack -> stack.is(CreationContent.STRAND_OF_CREATION)).mapToInt(ItemStack::getCount).sum() == 1, "A champion should leave one strand, not " + left);
            shards += (int) left.stream().filter(stack -> stack.is(VoidHeartItems.WARP_SHARD)).count();
        }
        expect(shards > ROLLS * 0.17 && shards < ROLLS * 0.33, "And a warp shard one time in four, not " + shards + " in " + ROLLS);
    }

    private static void comesOut(ClientGameTestContext context, TestServerContext server)
    {
        gate(context, server, "build");
        context.waitTicks(10);
        gate(context, server, "give verdant feudal");
        gate(context, server, "fill");
        for (int squad = 0; squad < 4; squad++)
            gate(context, server, "cross 12 large metal claws+horns beast");
        server.runOnServer(minecraft ->
        {
            for (int minute = 0; minute < 40 && waged(minecraft).war().heldShare() < 0.05; minute++)
                Wars.run(minecraft, waged(minecraft), 60);
            expect(waged(minecraft).fought() && waged(minecraft).war().heldShare() >= 0.05, "The army should hold some land by now, not " + waged(minecraft).war().heldShare());
        });
        waitForClient(context, WAIT, "The war should be shown on the table", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        expectClient(context, "With no daylight of its champion's", minecraft -> WarTables.morning(ANCHOR) == 0);

        server.runCommand("execute as @a at @s run voidheart conquest war champion near");
        waitForClient(context, WAIT, "Its champion should bring daylight onto the table", minecraft -> WarTables.morning(ANCHOR) >= 0.99F);
        waitForClient(context, SENT, "Its owner should be told of it", minecraft -> heard(minecraft, OUT) == 1);
        context.waitTicks(SENT);
        expectClient(context, "But once", minecraft -> heard(minecraft, OUT) == 1);
        expect(server.computeOnServer(minecraft -> strands(minecraft).findAny().isEmpty()), "It should leave nothing while it stands");
    }

    private static void falls(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @s run voidheart conquest war champion fell");
        waitFor(context, server, WAIT, "A share of what it left should be kept for whoever fought it", minecraft -> shares(minecraft) == 1);
        expect(server.computeOnServer(minecraft -> strands(minecraft).findAny().isEmpty()), "But not handed over before they come for it");
        waitFor(context, server, WAIT, "Its fall is a discovery and an advancement", minecraft -> discovered(minecraft, "felled_champion") && advanced(minecraft, "conquest_champion"));
        waitForClient(context, SENT, "Its owner should be told of that too", minecraft -> heard(minecraft, "Their king has fallen. " + DOWN) == 1);
        waitForClient(context, WAIT, "And the daylight go out", minecraft -> WarTables.morning(ANCHOR) == 0);
        aimFrom(context, server, CORE.getX() + 0.9, Y, CORE.getZ() - 2.5, CORE.getX() + 0.5, CORE.getY() + 0.5, CORE.getZ(), 4);
        rightClick(context);
        waitFor(context, server, SENT, "Coming to the portal, they should be handed it", minecraft -> strands(minecraft).findAny().isPresent() && shares(minecraft) == 0);
        waitForClient(context, SENT, "And told so", minecraft -> heard(minecraft, SHARE) == 1);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        server.runOnServer(minecraft ->
        {
            var strand = strands(minecraft).findFirst().orElseThrow();
            var decays = strand.get(CreationContent.DECAYS_AT);
            long left = decays == null ? 0 : decays - minecraft.overworld().getGameTime();
            expect(left > 0 && left <= 72_000, "The strand's hour should run from when it was handed over, not " + left + " ticks");
            expect(waged(minecraft).war().championFell(), "The war should remember it");
            Wars.run(minecraft, waged(minecraft), 10);
        });
        context.waitTicks(SENT * 2);
        server.runOnServer(minecraft -> expect(strands(minecraft).count() == 1 && shares(minecraft) == 0, "It should leave that but once"));
    }

    private static void withNoPortal(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> minecraft.gui.hud.getChat().clearMessages(false));
        server.runCommand("execute as @a run voidheart conquest war start small 4 frozen giants strong");
        server.runCommand("execute as @a run voidheart conquest war champion near");
        waitForClient(context, SENT, "A champion should be told of in a war begun by hand", minecraft -> heard(minecraft, OUT) == 1);
        server.runCommand("execute as @a run voidheart conquest war champion fell");
        context.waitTicks(SENT);
        expectClient(context, "But with no hold, nothing is said to lie in one", minecraft -> heard(minecraft, DOWN) == 0);
    }

    private static void gate(ClientGameTestContext context, TestServerContext server, String what)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 10);
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
        context.waitTicks(2);
    }

    private static long heard(Minecraft minecraft, String line)
    {
        return ((ChatComponentAccessor) minecraft.gui.hud.getChat()).voidheart$allMessages().stream().filter(message -> message.content().getString().contains(line)).count();
    }

    private static ConquestCoreTile core(MinecraftServer minecraft)
    {
        return (ConquestCoreTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return Wars.of(player(minecraft).getUUID());
    }

    private static int shares(MinecraftServer minecraft)
    {
        return core(minecraft).hold().sharesOf(player(minecraft).getUUID());
    }

    private static Stream<ItemStack> strands(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(CreationContent.STRAND_OF_CREATION));
    }
}
