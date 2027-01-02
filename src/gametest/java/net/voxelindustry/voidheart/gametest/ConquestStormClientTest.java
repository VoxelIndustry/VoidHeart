package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;

import java.util.Optional;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** A landing stormed: nothing said of those it can hold off, one warning of more, both sides told to the portal, and the portal gone with the landing. */
public class ConquestStormClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final BlockPos TABLE  = new BlockPos(0, Y, -6);
    private static final BlockPos ANCHOR = TABLE.offset(-1, 0, -1);
    private static final BlockPos CORE   = new BlockPos(3, Y + 2, 6);
    private static final int      WAIT   = 1200, SENT = 60, LONGEST = 400;
    private static final String   WARNS  = "They are coming for your landing";
    private static final String   FELL   = "The landing has fallen";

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
                });
                aFewAreNotWorthAHorn(context, server);
                manyAre(context, server);
                theyFight(context, server);
                theLandingFalls(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void aFewAreNotWorthAHorn(ClientGameTestContext context, TestServerContext server)
    {
        gate(context, server, "build");
        context.waitTicks(10);
        gate(context, server, "give verdant feudal");
        gate(context, server, "fill");
        for (int squad = 0; squad < 3; squad++)
            gate(context, server, "cross 12 large metal claws+horns beast");
        waitForClient(context, WAIT, "The war should be shown on the table", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        server.runCommand("execute as @a at @s run voidheart conquest war storm light");
        server.runOnServer(minecraft -> expect(!WarSight.comers(war(minecraft), war(minecraft).plan().landing()).isEmpty(), "Somebody should be on their way to the landing"));
        until(server, "Those few should reach it", war -> war.fought(war.plan().landing()) || WarSight.comers(war, war.plan().landing()).isEmpty());
        context.waitTicks(SENT);
        server.runOnServer(minecraft ->
        {
            expect(war(minecraft).storm() == Storm.NONE, "A few should be no storm");
            expect(!core(minecraft).look().storming().dire(), "Nor should the portal gutter for them");
        });
        expectClient(context, "No horn should blow for them", minecraft -> heard(minecraft, WARNS) == 0 && WarTables.storm(ANCHOR) == 0);
    }

    private static void manyAre(ClientGameTestContext context, TestServerContext server)
    {
        until(server, "The few should be gone", war -> WarSight.comers(war, war.plan().landing()).isEmpty());
        server.runCommand("execute as @a at @s run voidheart conquest war storm");
        server.runOnServer(minecraft -> expect(war(minecraft).storm() == Storm.COMES, "Many should be a storm on its way, not " + war(minecraft).storm()));
        waitForClient(context, SENT, "Its owner should be warned", minecraft -> heard(minecraft, WARNS) == 1);
        waitForClient(context, WAIT, "The landing's edge should go rose on the table", minecraft -> WarTables.storm(ANCHOR) > 0.9F);
        waitForClient(context, WAIT, "And the portal gutter", minecraft -> GateDoors.alarm(CORE) > 0.9F);
        server.runCommand("execute as @a at @s run voidheart conquest war storm");
        context.waitTicks(SENT);
        expectClient(context, "More of them on the same way are warned of no second time", minecraft -> heard(minecraft, WARNS) == 1);
    }

    private static void theyFight(ClientGameTestContext context, TestServerContext server)
    {
        until(server, "The storm should break on the landing", war -> war.storm() == Storm.BREAKS);
        waitFor(context, server, SENT, "The portal should be told they are there", minecraft -> core(minecraft).look().storming().here());
        waitForClient(context, WAIT, "And show them", minecraft -> GateDoors.against(CORE) > 0);
        context.waitTicks(SENT * 2);
        server.runOnServer(minecraft ->
        {
            var near = minecraft.overworld().getEntitiesOfClass(Entity.class, new AABB(CORE).inflate(24), entity -> entity != player(minecraft));
            expect(near.isEmpty(), "Nothing should come out of it, not " + near);
        });
    }

    private static void theLandingFalls(ClientGameTestContext context, TestServerContext server)
    {
        for (int more = 0; more < 3; more++)
            server.runCommand("execute as @a at @s run voidheart conquest war storm");
        until(server, "So many should take it", war -> war.outcome() != War.Outcome.FOUGHT);
        server.runOnServer(minecraft -> expect(waged(minecraft) == null || war(minecraft).outcome() == War.Outcome.LOST, "And the war be lost"));
        waitFor(context, server, SENT, "The portal should shatter with it", minecraft -> !core(minecraft).look().open() && core(minecraft).look().fell());
        waitForClient(context, SENT, "Its owner should be told", minecraft -> heard(minecraft, FELL) == 1);
        waitForClient(context, WAIT, "And nobody be seen there any longer", minecraft -> GateDoors.against(CORE) == 0 && GateDoors.alarm(CORE) < 0.05F);
        waitForClient(context, WAIT, "Nor on the table", minecraft -> WarTables.storm(ANCHOR) == 0);
    }

    private static void until(TestServerContext server, String what, Predicate<War> done)
    {
        server.runOnServer(minecraft ->
        {
            var waged = waged(minecraft);
            for (int second = 0; second < LONGEST && !done.test(waged.war()); second++)
                Wars.run(minecraft, waged, 1);
            expect(done.test(waged.war()), what);
        });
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

    private static War war(MinecraftServer minecraft)
    {
        return waged(minecraft).war();
    }
}
