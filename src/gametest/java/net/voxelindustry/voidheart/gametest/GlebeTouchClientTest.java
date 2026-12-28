package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a ripe belt of each harsh temper does to foes: a Guard and a Knight walking across a Thorned one are pricked through their armour and come out alive,
 * a husk standing in a Hungry one is gnawed at its pace without its grace against other blows being spent, a Snaring one slows harder than a grown one, and
 * a husk in a Soporific one sees nobody past a few blocks, but for whoever just struck it.
 */
public class GlebeTouchClientTest implements FabricClientGameTest
{
    private static final int      GROUND = FLAT_GROUND;
    private static final int      CELL   = FLAT_FEET;
    /** Half a belt's width, and how far from its middle it reaches along the way across. */
    private static final int      HALF   = 4;
    private static final BlockPos BELT   = new BlockPos(0, CELL, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                for (var research : List.of(GlebeStudies.ROGATION, GlebeStudies.TARES, GlebeStudies.HUNGRY_GROUND, GlebeStudies.LAMMAS))
                    server.runCommand("execute as @a run voidheart research grant " + research);

                belt(context, server, Allele.THORNED);
                hideGui(context, true);
                waitForClient(context, 100, "the belt to reach the client", minecraft -> !minecraft.level.getBlockState(BELT.offset(HALF, 0, HALF)).isAir());
                world.getConnection().waitForChunksRender();
                aimFrom(context, server, -8.5, CELL + 5, -9.5, 0.5, CELL, 0.5);
                context.takeScreenshot("glebe-touch-belt");
                hideGui(context, false);
                crossing(context, server, VoidHeartEntities.FALLEN_GUARD);
                crossing(context, server, VoidHeartEntities.FALLEN_KNIGHT);

                belt(context, server, Allele.HUNGRY);
                gnawed(context, server);

                belt(context, server, Allele.SNARING);
                server.runOnServer(minecraft -> still(minecraft, 0.5));
                waitFor(context, server, 40, "the husk to be slowed at the third level", minecraft ->
                {
                    var slowness = first(minecraft, EntityTypes.HUSK).getEffect(MobEffects.SLOWNESS);
                    return slowness != null && slowness.getAmplifier() == 2;
                });

                belt(context, server, Allele.SOPORIFIC);
                dulled(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Walks a foe straight across and reads what the thorns took. */
    private static void crossing(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type)
    {
        server.runOnServer(minecraft -> spawn(minecraft, type, -HALF - 2.5, CELL, 0.5));
        float health = server.computeOnServer(minecraft -> first(minecraft, type).getHealth());
        long[] when = new long[2];
        waitFor(context, server, 600, () -> "a foe to cross the belt; " + server.computeOnServer(minecraft -> first(minecraft, type).position() + " " + first(minecraft, type).getHealth()),
                minecraft ->
                {
                    var foe = first(minecraft, type);
                    foe.setTarget(null);
                    foe.getNavigation().moveTo(HALF + 4.5, CELL, 0.5, 1);
                    long now = minecraft.overworld().getGameTime();
                    if (when[0] == 0 && foe.getX() > -HALF)
                        when[0] = now;
                    when[1] = now;
                    return foe.getX() > HALF + 1.5;
                });
        server.runOnServer(minecraft ->
        {
            var foe = first(minecraft, type);
            float taken = health - foe.getHealth();
            long ticks = when[1] - when[0];
            System.out.println("GLEBE TOUCH " + EntityType.getKey(type) + " lost " + taken + " of " + health + " crossing in " + ticks + " ticks");
            expect(foe.isAlive() && taken >= 4 * GlebeBalance.THORN_PRICK_RIPE, "crossing took " + taken);
            expect(taken % GlebeBalance.THORN_PRICK_RIPE == 0, "its armour cut the thorns to " + taken);
            expect(taken <= GlebeBalance.THORN_PRICK_RIPE * (ticks / GlebeBalance.PRICK_EVERY + 2), "it was pricked faster than twice a second, " + taken + " in " + ticks);
            foe.discard();
        });
    }

    /** A husk standing on hunger loses a health every two seconds, and a blow landing just after still lands whole. */
    private static void gnawed(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> still(minecraft, 0.5));
        waitFor(context, server, 60, "the husk to be gnawed", minecraft -> first(minecraft, EntityTypes.HUSK).getHealth() < 400);
        server.runOnServer(minecraft ->
        {
            var husk = first(minecraft, EntityTypes.HUSK);
            expect(husk.getHealth() == 400 - GlebeBalance.GNAW, "it was gnawed for " + (400 - husk.getHealth()));
            expect(husk.damageCooldownTime == 0, "the gnawing left it a grace of " + husk.damageCooldownTime);
        });
        context.waitTicks(GlebeBalance.GNAW_EVERY * 3);
        float left = server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).getHealth());
        expect(left == 400 - GlebeBalance.GNAW * 4, "after three more bites it had " + left);
    }

    /** Dulled, a husk only makes out who is near, or who struck it lately. */
    private static void dulled(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> still(minecraft, 0.5));
        waitFor(context, server, 40, "the husk to grow drowsy", minecraft -> first(minecraft, EntityTypes.HUSK).hasEffect(VoidHeartEffects.DROWSY));
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 4 true");
        tp(server, 12.5, CELL, 0.5);
        context.waitTicks(80);
        expect(!hunted(server), "a drowsy husk made out a player 12 blocks away");
        server.runOnServer(minecraft ->
        {
            var husk = first(minecraft, EntityTypes.HUSK);
            husk.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 1);
        });
        waitFor(context, server, 40, "the husk to turn on who struck it", minecraft -> first(minecraft, EntityTypes.HUSK).getTarget() == player(minecraft));
        waitFor(context, server, GlebeBalance.DROWSY_MINDS_BLOW + 40, "the husk to lose them again", minecraft -> first(minecraft, EntityTypes.HUSK).getTarget() == null);
        tp(server, 6.5, CELL, 0.5);
        waitFor(context, server, 100, "the husk to make out a player near it", minecraft -> first(minecraft, EntityTypes.HUSK).getTarget() == player(minecraft));
        server.runCommand("gamemode creative @a");
    }

    private static boolean hunted(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).getTarget() == player(minecraft));
    }

    /** A husk with plenty of health that stays where it is put, though it still looks for someone to hunt. */
    private static void still(MinecraftServer minecraft, double x)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, CELL, 0.5);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        husk.setHealth(400);
    }

    /** Lays a square of ground nine blocks across, ringed with planks nothing grows on, and grows a carpet of a temper over it until it is ripe. */
    private static void belt(ClientGameTestContext context, TestServerContext server, Allele temper)
    {
        server.runCommand("gamemode creative @a");
        tpFlying(server, 0.5, CELL + 8, 0.5);
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -14 " + CELL + " -14 14 " + (CELL + 6) + " 14 air");
        server.runCommand("fill -14 " + GROUND + " -14 14 " + GROUND + " 14 oak_planks");
        context.waitTicks(5);
        server.runCommand("fill " + -HALF + " " + GROUND + " " + -HALF + " " + HALF + " " + GROUND + " " + HALF + " grass_block");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND,
                    ScionItem.of(Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, temper, Allele.YIELDS, Allele.FIXED)));
            useOn(player(minecraft), BELT.below());
        });
        server.runCommand("voidheart glebe grow 1500");
        waitFor(context, server, 200, () -> "the " + temper + " belt to ripen; " + server.computeOnServer(GlebeTouchClientTest::ripe) + " cells are", minecraft ->
                ripe(minecraft) == (2 * HALF + 1) * (2 * HALF + 1));
    }

    private static int ripe(MinecraftServer minecraft)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        int ripe = 0;
        for (var pos : BlockPos.betweenClosed(BELT.offset(-HALF, 0, -HALF), BELT.offset(HALF, 0, HALF)))
        {
            var cell = glebe.cell(pos.asLong());
            if (cell != null && cell.stage() == net.voxelindustry.voidheart.common.content.glebe.Glebe.Stage.RIPE)
                ripe++;
        }
        return ripe;
    }
}
