package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.HELM;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ABLATIVE_PLATING;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.BATTERY_CELL;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.NIGHT_VISION;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Kernacian Mess does to a player who stands before it and strikes back, by what they wear: netherite, Chthonian, and Chthonian under a
 * Void Armor frame with ablative plating, all of Protection IV. Writes {@code mess-balance.txt} into the run folder, so rerun it after changing one
 * of its numbers.
 */
public class MessBalanceClientTest implements FabricClientGameTest
{
    private static final int X = 40;
    private static final int TICKS = 600;
    /** A netherite sword's swing, in ticks. */
    private static final int SWING_TICKS = 13;
    /** The span its hardest stretch is taken over, about what a player has to answer in. */
    private static final int BURST_TICKS = 60;

    private enum Outfit
    {
        NETHERITE("minecraft:netherite", false), CHTHONIAN("voidheart:chthonian", false), FRAMED("voidheart:chthonian", true);

        private final String set;
        private final boolean framed;

        Outfit(String set, boolean framed)
        {
            this.set = set;
            this.framed = framed;
        }
    }

    private record Taken(double perSecond, double burst, double hardest, double dealtPerSecond)
    {
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var lines = new ArrayList<String>();
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("tp @a " + (X + 0.5) + " " + FLAT_FEET + " 3.5 180 0");
            context.waitTicks(20);
            clearArea(server, X);
            var taken = new Taken[Outfit.values().length];
            for (var outfit : Outfit.values())
            {
                taken[outfit.ordinal()] = fight(context, server, outfit);
                var row = taken[outfit.ordinal()];
                lines.add(String.format(Locale.ROOT, "%-10s loses %5.2f a second, %5.1f at worst in %d s, %4.1f at once; deals %5.1f a second", outfit, row.perSecond,
                        row.burst, BURST_TICKS / 20, row.hardest, row.dealtPerSecond));
            }
            lines.forEach(line -> System.out.println("MESS " + line));
            Files.write(Path.of("mess-balance.txt"), lines);
            check(taken);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }

    /** A frame helps, but never so much that its wearer may stand there, and nobody dies to one blow or can't answer a chain. */
    private static void check(Taken[] taken)
    {
        var framed = taken[Outfit.FRAMED.ordinal()];
        var chthonian = taken[Outfit.CHTHONIAN.ordinal()];
        expect(framed.perSecond >= 1.8, "The Mess should wear down a player in a frame, they lose only " + framed.perSecond + " a second");
        expect(framed.burst >= 10, "A chain should cost a player in a frame half their health, it takes " + framed.burst);
        expect(framed.burst < chthonian.burst && framed.perSecond < chthonian.perSecond, "A frame should still help");
        expect(taken[Outfit.NETHERITE.ordinal()].hardest < 15, "One blow should not all but kill a player in netherite");
    }

    private static Taken fight(ClientGameTestContext context, TestServerContext server, Outfit outfit)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        for (var piece : new String[][] { { "armor.head", "helmet" }, { "armor.chest", "chestplate" }, { "armor.legs", "leggings" }, { "armor.feet", "boots" } })
            server.runCommand("item replace entity @a " + piece[0] + " with " + outfit.set + "_" + piece[1] + "[enchantments={\"minecraft:protection\":4}]");
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
        if (outfit.framed)
        {
            server.runOnServer(minecraft -> ArmorWear.stepIn(player(minecraft), frame(), player(minecraft).position()));
            context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
            expect(server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) != null), "The frame should be worn");
        }
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mess = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            mess.snapTo(X + 0.5, FLAT_FEET, 0.5, 0, 0);
            level.addFreshEntity(mess);
            mess.standDormant(mess.position(), FLAT_FEET - 1, 0);
            wake(mess);
            heal(minecraft);
            player(minecraft).setGameMode(GameType.SURVIVAL);
        });
        var lost = new double[TICKS];
        double[] dealt = { 0 };
        for (int tick = 0; tick < TICKS; tick++)
        {
            int at = tick;
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                if (outfit.framed)
                    ArmorWear.setCharge(player, Long.MAX_VALUE);
                var mess = first(minecraft, VoidHeartEntities.KERNACIAN_MESS);
                // Never so low that its chest opens
                mess.setHealth(mess.getMaxHealth());
                if (at % SWING_TICKS == 0 && player.distanceTo(mess) < 5)
                {
                    player.attack(mess);
                    dealt[0] += mess.getMaxHealth() - mess.getHealth();
                    mess.setHealth(mess.getMaxHealth());
                }
            });
            // Thrown back it steps up again, as a fighter with a sword does
            if (tick % 10 == 9)
                server.runCommand("execute as @a at @e[type=voidheart:kernacian_mess,limit=1] run tp @s ^ ^ ^2.5 facing entity @e[type=voidheart:kernacian_mess,limit=1]");
            context.waitTick();
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.isAlive(), outfit + " died at once on tick " + at);
                lost[at] = player.getMaxHealth() - player.getHealth();
                heal(minecraft);
                player.clearFire();
            });
        }
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.KERNACIAN_MESS).discard());
        context.waitTicks(5);
        double all = 0, burst = 0, hardest = 0;
        for (int tick = 0; tick < TICKS; tick++)
        {
            all += lost[tick];
            hardest = Math.max(hardest, lost[tick]);
            double span = 0;
            for (int i = tick; i < Math.min(TICKS, tick + BURST_TICKS); i++)
                span += lost[i];
            burst = Math.max(burst, span);
        }
        return new Taken(all * 20 / TICKS, burst, hardest, dealt[0] * 20 / TICKS);
    }

    private static ItemStack frame()
    {
        var grids = ArmorGrids.EMPTY
                .with(HELM, new Placement(NIGHT_VISION, 0, 0, 0))
                .with(LIMBS, new Placement(EXOSKELETON_POWER, 0, 0, 0))
                .with(CORE, new Placement(BATTERY_CELL, 0, 3, 0))
                .with(CORE, new Placement(ABLATIVE_PLATING, 3, 3, 0));
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
        return frame;
    }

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
}
