package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.mausoleum.Dullahan;
import net.voxelindustry.voidheart.common.content.mausoleum.MausoleumBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Kernacian Mess and the Dullahan do only against a party, on open ground with a mate who is never online: the Mess turns its swords all
 * the way round with someone at its back and shoots a second fighter while it strikes the first, and the Dullahan staggers for a moment only and
 * charges whoever keeps farthest from it.
 */
public class BossPartyAttacksClientTest implements FabricClientGameTest
{
    private static final int X = 40;
    /** Fabric keeps each fake player it made, a discarded one too, so every scene's mate is a new one. */
    private static int mates;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
            server.runCommand("tp @a " + (X + 0.5) + " " + FLAT_FEET + " 0.5");
            context.waitTicks(20);
            clearArea(server, X);
            for (var piece : new String[][] { { "armor.head", "helmet" }, { "armor.chest", "chestplate" }, { "armor.legs", "leggings" }, { "armor.feet", "boots" } })
                server.runCommand("item replace entity @a " + piece[0] + " with minecraft:netherite_" + piece[1] + "[enchantments={\"minecraft:protection\":4}]");

            spin(context, server);
            aside(context, server);
            stagger(context, server);
            charge(context, server);
            server.runCommand("gamemode creative @a");
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            if (context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden()) != hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** With its mark before it and the player at its back, it chooses the spin by itself, and both blades find the player. */
    private static void spin(ClientGameTestContext context, TestServerContext server)
    {
        look(server, X + 0.5, -3, X + 0.5, 3, 0.5);
        context.waitTicks(4);
        standMess(server, 0, 3);
        survive(server);
        until(context, server, 60, "The Mess never spun with a player at its back", minecraft -> mess(minecraft).action() == Action.SPIN_CUT);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        context.waitTicks(SPIN_WINDUP - 4);
        shot(context, "party-mess-spin-windup");
        context.waitTicks(SPIN_TICKS + 6);
        float lost = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
        // A blade takes about 4.3 on Normal through this armour
        expect(lost >= 4 && lost <= 10, "The spin should find a player at its back once or twice, they lost " + lost);
        discard(server);

        // The same turn from outside its reach
        server.runCommand("gamemode creative @a");
        look(server, X + 0.5, -8, X + 0.5, 3, 0.5);
        context.waitTicks(4);
        standMess(server, 0, 3);
        // Behind it, one block in its blades' reach and one past it, in the corner of the square round it
        var near = new BlockPos(X - 3, FLAT_FEET + 1, -1);
        var corner = new BlockPos(X - 4, FLAT_FEET + 1, -4);
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(near, Blocks.STONE.defaultBlockState());
            minecraft.overworld().setBlockAndUpdate(corner, Blocks.STONE.defaultBlockState());
            expect(mess(minecraft).perform(Action.SPIN_CUT), "The Mess would not spin");
        });
        context.waitTicks(SPIN_WINDUP - 4);
        shot(context, "party-mess-spin-raised");
        for (int step = 0; step < 4; step++)
        {
            context.waitTicks(2);
            shot(context, "party-mess-spin-turn-" + step);
        }
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(near).isAir(), "The spin should fell what is built in its reach");
            expect(minecraft.overworld().getBlockState(corner).is(Blocks.STONE), "The spin should leave what stands past its blades");
            minecraft.overworld().removeBlock(corner, false);
        });
        discard(server);
    }

    /** As it strikes its mark, its arbalest finds the player standing off to its left; stepping aside once the line holds still is safe. */
    private static void aside(ClientGameTestContext context, TestServerContext server)
    {
        for (boolean steps : new boolean[] { false, true })
        {
            server.runCommand("gamemode creative @a");
            // Facing south its left is east
            look(server, X + 10.5, 2.5, X + 0.5, 3, 0.5);
            context.waitTicks(4);
            standMess(server, 0, 3);
            survive(server);
            until(context, server, 60, "The Mess never shot aside at a second fighter", minecraft -> mess(minecraft).aimsAside());
            expect(server.computeOnServer(minecraft -> mess(minecraft).action() == Action.TWIN_CUT || mess(minecraft).action() == Action.HAMMER),
                    "The Mess should be striking its mark as it aims aside");
            float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
            context.waitTicks(ARBALEST_AIM - ASIDE_LOCK);
            if (steps)
                server.runCommand("execute as @a at @s run tp @s ~ ~ ~3");
            else
                shot(context, "party-mess-aside-aim");
            context.waitTicks(ASIDE_LOCK + 2);
            if (!steps)
                shot(context, "party-mess-aside-loosed");
            context.waitTicks(3);
            float lost = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
            expect(steps ? lost <= 0 : lost > 1, steps ? "The bolt should miss a player who stepped out of its line, they lost " + lost
                    : "The bolt aside should strike the player, they lost " + lost);
            if (!steps)
            {
                until(context, server, 40, "The arbalest never came back in", minecraft -> !mess(minecraft).aimsAside());
                server.runCommand("gamemode creative @a");
                discard(server);
                // Seen from the side, which the player shot at doesn't see
                look(server, X + 5.5, 9.5, X + 0.5, 3, 0.5);
                context.waitTicks(4);
                standMess(server, 0, 3);
                survive(server);
                until(context, server, 60, "The Mess never shot aside again", minecraft -> mess(minecraft).aimsAside());
                context.waitTicks(10);
                shot(context, "party-mess-aside-near");
            }
            discard(server);
        }

        // Alone, it never does
        server.runCommand("gamemode creative @a");
        look(server, X + 0.5, 3.5, X + 0.5, 3, 0.5);
        context.waitTicks(4);
        standMess(server, 0, Double.NaN);
        survive(server);
        for (int tick = 0; tick < 80; tick++)
        {
            server.runOnServer(minecraft ->
            {
                heal(minecraft);
                expect(!mess(minecraft).aimsAside() && mess(minecraft).action() != Action.SPIN_CUT, "Against one player the Mess should fight as it always did");
            });
            context.waitTick();
        }
        server.runCommand("gamemode creative @a");
        discard(server);
    }

    /** Against two, a flame leaving holds the rider three seconds, then it rides on with its wisp still burning and still can't be hurt. */
    private static void stagger(ClientGameTestContext context, TestServerContext server)
    {
        look(server, X + 0.5, 12.5, X + 0.5, 2, 0.5);
        context.waitTicks(4);
        standRider(server, 6);
        server.runOnServer(minecraft -> rider(minecraft).release(minecraft.overworld()));
        context.waitTicks(MausoleumBalance.PARTY_STUN_TICKS - 10);
        server.runOnServer(minecraft -> expect(rider(minecraft).phase() == Dullahan.Phase.STUNNED, "The rider should still be staggered"));
        until(context, server, 20, "The rider never shook off its stagger", minecraft -> rider(minecraft).phase() != Dullahan.Phase.STUNNED);
        server.runOnServer(minecraft ->
        {
            var rider = rider(minecraft);
            expect(rider.wispsBurning(), "Its wisp should still burn");
            expect(!rider.hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 20), "It should be out of reach while its wisp burns");
            rider.putOutWisps(minecraft.overworld());
        });
        discard(server);
    }

    /** Its mark stands close and the player far off: it rears at the player, rides the mark's side and runs the player down. */
    private static void charge(ClientGameTestContext context, TestServerContext server)
    {
        look(server, X + 0.5, 16.5, X + 0.5, 2, 0.5);
        context.waitTicks(4);
        standRider(server, 4);
        survive(server);
        until(context, server, MausoleumBalance.CHARGE_FIRST + 120, "The rider never reared to charge", minecraft ->
        {
            heal(minecraft);
            return rider(minecraft).phase() == Dullahan.Phase.CHARGE_WINDUP;
        });
        context.waitTicks(MausoleumBalance.CHARGE_WINDUP - 8);
        shot(context, "party-dullahan-rears");
        var from = server.computeOnServer(minecraft -> rider(minecraft).position());
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        until(context, server, 20, "The rider never went", minecraft -> rider(minecraft).phase() == Dullahan.Phase.CHARGE);
        context.waitTicks(4);
        shot(context, "party-dullahan-charges");
        until(context, server, MausoleumBalance.CHARGE_MOST_TICKS + 5, "The charge never ended", minecraft -> rider(minecraft).phase() != Dullahan.Phase.CHARGE);
        server.runOnServer(minecraft ->
        {
            double rode = rider(minecraft).position().distanceTo(from);
            expect(rode > 12, "The rider should ride past its mark, it rode " + rode);
            float lost = before - player(minecraft).getHealth();
            expect(lost > 2, "The charge should run the player down, they lost " + lost);
        });
        server.runCommand("gamemode creative @a");
        discard(server);

        // From the side, out of its way
        look(server, X + 9.5, 7.5, X + 0.5, 2, 5);
        context.waitTicks(4);
        standRider(server, 16);
        server.runOnServer(minecraft -> expect(rider(minecraft).startCharge(minecraft.overworld()), "The rider found no one to charge"));
        context.waitTicks(MausoleumBalance.CHARGE_WINDUP - 10);
        shot(context, "party-dullahan-rears-side");
        until(context, server, 20, "The rider never went", minecraft -> rider(minecraft).phase() == Dullahan.Phase.CHARGE);
        context.waitTicks(5);
        shot(context, "party-dullahan-charges-side");
        discard(server);
    }

    /** Stands a wakeful Mess facing south at the test's middle, and unless {@code mateZ} is no number a mate there who hurt it most. */
    private static void standMess(TestServerContext server, double z, double mateZ)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mess = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            mess.snapTo(X + 0.5, FLAT_FEET, z + 0.5, 0, 0);
            level.addFreshEntity(mess);
            if (!Double.isNaN(mateZ))
                join(minecraft, mess, mateZ);
            mess.setHealth(mess.getMaxHealth());
        });
        // Told where its floor is, then woken without its alarm
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft);
            mess.standDormant(mess.position(), FLAT_FEET - 1, 0);
            wake(mess);
        });
    }

    /** Has it go straight to stalking: as if it had woken, with no hall to shut. */
    private static void wake(KernacianMess mess)
    {
        try
        {
            var act = KernacianMess.class.getDeclaredMethod("act", Action.class);
            act.setAccessible(true);
            act.invoke(mess, Action.STALKING);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError(e);
        }
    }

    private static void standRider(TestServerContext server, double mateZ)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var rider = VoidHeartEntities.DULLAHAN.create(level, EntitySpawnReason.COMMAND);
            rider.snapTo(X + 0.5, FLAT_FEET, 0.5, 0, 0);
            level.addFreshEntity(rider);
            join(minecraft, rider, mateZ);
        });
    }

    private static void join(MinecraftServer minecraft, net.minecraft.world.entity.LivingEntity boss, double z)
    {
        var level = minecraft.overworld();
        var id = UUID.nameUUIDFromBytes(("boss-party-mate-" + ++mates).getBytes());
        var mate = FakePlayer.get(level, new GameProfile(id, "mate" + mates));
        mate.setGameMode(GameType.SURVIVAL);
        mate.snapTo(X + 0.5, FLAT_FEET, z + 0.5, 180, 0);
        level.addFreshEntity(mate);
        FightParties.engage(boss, mate);
        FightParties.engage(boss, player(minecraft));
        ((net.voxelindustry.voidheart.common.content.fight.PartyBoss) boss).fightParty().threat().add(id, 1000, level.getGameTime());
    }

    private static void survive(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            ServerPlayer player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
        });
    }

    private static void discard(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var entity : minecraft.overworld().getAllEntities())
                if (entity instanceof KernacianMess || entity instanceof Dullahan || entity instanceof FakePlayer
                    || entity instanceof net.voxelindustry.voidheart.common.content.mausoleum.MaleficentWisp)
                    minecraft.schedule(new net.minecraft.server.TickTask(0, entity::discard));
        });
    }

    private static KernacianMess mess(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.KERNACIAN_MESS);
    }

    private static Dullahan rider(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.DULLAHAN);
    }

    private static void look(TestServerContext server, double x, double z, double toX, double height, double toZ)
    {
        server.runCommand("tp @a " + aimedPose(x, FLAT_FEET, z, toX, FLAT_FEET + height, toZ));
    }

    private static void until(ClientGameTestContext context, TestServerContext server, int ticks, String message, Predicate<MinecraftServer> met)
    {
        for (int tick = 0; tick < ticks; tick++)
        {
            if (server.computeOnServer(met::test))
                return;
            context.waitTick();
        }
        throw new AssertionError(message);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
