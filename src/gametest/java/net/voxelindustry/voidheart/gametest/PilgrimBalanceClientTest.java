package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.HELM;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ABLATIVE_PLATING;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.BATTERY_CELL;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.NIGHT_VISION;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What each pilgrim does to a player who fights it hand to hand in its hall, at each step of its pattern: one standing still in Chthonian, the same under
 * a Void Armor frame with ablative plating, and one in that frame walking round it, all of Protection IV. Writes {@code pilgrim-balance.txt} into the run
 * folder, so rerun it after changing one of their numbers.
 */
public class PilgrimBalanceClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    RAISE_WAIT_TICKS    = 400;
    private static final int    STEP_TICKS          = 500;
    /** Runes broken at each step of the pattern the fight is held at. */
    private static final int[]  BROKEN              = { 0, 5, 10 };
    private static final int    SWING_TICKS         = 13;
    private static final int    BURST_TICKS         = 60;
    /** How long one of the Taken it raises lives before the player would have cut it down. */
    private static final int    TAKEN_LIVES         = 200;
    private static final double STANDS              = 2.2;
    /** The least health a second someone standing still should lose over the three steps, in Chthonian and under a frame, and the most at once. */
    private static final double LOSES_LEAST         = 1;
    private static final double LOSES_FRAMED        = 0.7;
    private static final double AT_ONCE_MOST        = 10;
    private static final double WALK                = 0.2;

    private enum Fighter
    {
        STANDS(false, false), FRAMED(true, false), WALKS_FRAMED(true, true);

        private final boolean framed;
        private final boolean walks;

        Fighter(boolean framed, boolean walks)
        {
            this.framed = framed;
            this.walks = walks;
        }
    }

    private static final Map<String, Double> FROM = new TreeMap<>();
    private static boolean listening;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) ->
        {
            if (listening && entity instanceof Player)
            {
                var direct = source.getDirectEntity();
                FROM.merge(direct == null ? source.getMsgId() : direct.getType().toShortString(), (double) taken, Double::sum);
            }
        });
        var lines = new ArrayList<String>();
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart shores pilgrim seen precentor");
            for (var piece : new String[][] { { "armor.head", "helmet" }, { "armor.chest", "chestplate" }, { "armor.legs", "leggings" }, { "armor.feet", "boots" } })
                server.runCommand("item replace entity @a " + piece[0] + " with voidheart:chthonian_" + piece[1] + "[enchantments={\"minecraft:protection\":4},unbreakable={}]");
            server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5},unbreakable={}]");
            var plan = ShoresPlan.of(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed()));
            boolean framed = false;
            for (var fighter : new Fighter[][] { { Fighter.STANDS }, { Fighter.FRAMED, Fighter.WALKS_FRAMED } })
            {
                if (fighter[0].framed && !framed)
                {
                    framed = true;
                    server.runOnServer(minecraft -> ArmorWear.stepIn(player(minecraft), frame(), player(minecraft).position()));
                    context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
                    expect(server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) != null), "The frame should be worn");
                }
                for (var kind : ShoresPilgrim.values())
                {
                    if (PilgrimHalls.type(kind) == null)
                        continue;
                    int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == kind).findFirst().orElseThrow();
                    var citadel = plan.citadel(dominion);
                    server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                    context.waitTicks(20);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    waitFor(context, server, RAISE_WAIT_TICKS, kind + " should hang in its hall",
                            minecraft -> PilgrimHalls.find(VoidShores.level(minecraft), citadel, null) != null);
                    for (var each : fighter)
                        fight(context, server, citadel, kind, each, lines);
                }
            }
            Files.write(Path.of("pilgrim-balance.txt"), lines);
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }

    private static void fight(ClientGameTestContext context, TestServerContext server, ShoresCitadel citadel, ShoresPilgrim kind, Fighter fighter,
                              ArrayList<String> lines)
    {
        server.runOnServer(minecraft ->
        {
            var pilgrim = PilgrimHalls.find(VoidShores.level(minecraft), citadel, null);
            pilgrim.layOut(VoidShores.level(minecraft));
            stand(pilgrim, citadel, minecraft, 0);
            player(minecraft).setGameMode(GameType.SURVIVAL);
            heal(minecraft);
            pilgrim.wake(VoidShores.level(minecraft));
        });
        double overall = 0;
        for (int step = 0; step < BROKEN.length; step++)
        {
            int broken = BROKEN[step];
            var lost = new double[STEP_TICKS];
            double[] dealt = { 0 };
            int[] swings = { 0, 0 }, moves = { 0 };
            byte[] last = { Pilgrim.RESTING };
            FROM.clear();
            listening = true;
            for (int tick = 0; tick < STEP_TICKS; tick++)
            {
                int at = tick;
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    expect(player.isAlive(), fighter + " died at once to the " + kind + " on tick " + at + " at rune " + broken);
                    lost[at] = player.getMaxHealth() - player.getHealth();
                    heal(minecraft);
                    // Hunger would wear them down too
                    player.getFoodData().eat(20, 1);
                    if (fighter.framed)
                        ArmorWear.setCharge(player, Long.MAX_VALUE);
                    var pilgrim = PilgrimHalls.find(level, citadel, null);
                    float held = pilgrim.getMaxHealth() * (1 - (broken + 0.5F) / PilgrimRunes.RUNES);
                    pilgrim.setHealth(held);
                    if (pilgrim.move() != last[0] && pilgrim.move() != Pilgrim.RESTING)
                        moves[0]++;
                    last[0] = pilgrim.move();
                    for (var taken : level.getEntitiesOfClass(Taken.class, pilgrim.getBoundingBox().inflate(48)))
                        if (taken.tickCount > TAKEN_LIVES && citadel.inHall(taken.getX(), taken.getY(), taken.getZ()))
                            taken.discard();
                    if (fighter.walks)
                        stand(pilgrim, citadel, minecraft, at * WALK / STANDS);
                    else if (at % 10 == 0 && player.distanceTo(pilgrim) > STANDS + 0.8)
                        stand(pilgrim, citadel, minecraft, 0);
                    if (at % SWING_TICKS == 0)
                    {
                        swings[0]++;
                        if (player.isWithinEntityInteractionRange(pilgrim, 0))
                        {
                            swings[1]++;
                            player.attack(pilgrim);
                            dealt[0] += held - pilgrim.getHealth();
                            pilgrim.setHealth(held);
                        }
                    }
                });
                if (tick % 100 == 0)
                    server.runCommand("voidheart corruption set 0 @a");
                context.waitTick();
            }
            listening = false;
            double all = 0, burst = 0, hardest = 0;
            for (int tick = 0; tick < STEP_TICKS; tick++)
            {
                all += lost[tick];
                hardest = Math.max(hardest, lost[tick]);
                double span = 0;
                for (int i = tick; i < Math.min(STEP_TICKS, tick + BURST_TICKS); i++)
                    span += lost[i];
                burst = Math.max(burst, span);
            }
            overall += all * 20 / STEP_TICKS / BROKEN.length;
            expect(hardest <= AT_ONCE_MOST, "The " + kind + " should never take half of a " + fighter + "'s health at once, it took " + hardest);
            var line = new StringBuilder(String.format(Locale.ROOT,
                    "%-11s %-12s %2d broken: loses %5.2f/s, %5.1f worst in 3 s, %4.1f at once; %d moves; deals %5.1f/s, %d of %d swings in reach; from",
                    kind, fighter, broken, all * 20 / STEP_TICKS, burst, hardest, moves[0], dealt[0] * 20 / STEP_TICKS, swings[1], swings[0]));
            FROM.forEach((from, amount) -> line.append(String.format(Locale.ROOT, " %s %.1f", from, amount)));
            lines.add(line.toString());
            System.out.println("MESS " + line);
        }
        if (!fighter.walks)
        {
            double least = fighter.framed ? LOSES_FRAMED : LOSES_LEAST;
            expect(overall >= least, "The " + kind + " should wear a " + fighter + " down by " + least + " a second at least, it does " + overall);
        }
        server.runCommand("gamemode creative @a");
    }

    /** Stands the player beside a pilgrim on its hall's floor, so far round it, on the side away from its throne at 0. */
    private static void stand(Pilgrim pilgrim, ShoresCitadel citadel, net.minecraft.server.MinecraftServer minecraft, double round)
    {
        var level = VoidShores.level(minecraft);
        var player = player(minecraft);
        double x = pilgrim.getX() + Math.sin(round) * STANDS, z = pilgrim.getZ() + Math.cos(round) * STANDS;
        double top = HymnRing.floorTop(level, x, pilgrim.getY() + 0.5, z);
        if (Double.isNaN(top) || !citadel.inHall(x, top, z) || !level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(x, top + 0.01, z)))
            return;
        player.teleportTo(x, top, z);
        player.resetFallDistance();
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
}
