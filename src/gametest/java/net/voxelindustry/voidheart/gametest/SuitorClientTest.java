package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Dusted;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Suitor;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Suitor walks a penned cow to a pod, whose kind counts once it shuts; blows and a sickle open one, a blow on the Suitor has it drop its catch; what is
 * shut in or somebody's pet is let be; pollen is taken off plants left standing; a sleeper is kept through its ground unloading, and is walked off by a strain
 * from the Nursery on.
 */
public class SuitorClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_FEET;
    private static final AABB ALL = new AABB(-70, G - 5, -70, 70, G + 40, 70);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tpFlying(server, 0.5, G + 12, 0.5);
                context.waitTicks(20);
                run(server, "bud");
                run(server, "open");
                run(server, "monstrance at 100");
                run(server, "monstrance free");
                run(server, "verdure reach 24");
                letsBe(context, server);
                fetches(context, server);
                beatenOpen(context, server);
                dropsItsCatch(context, server);
                hops(context, server);
                pollen(context, server);
                keptAndWalkedOff(context, server);
                ledThroughTeeth(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0 " + G + " 0 run voidheart invasion overgrowth " + command);
    }

    private static <T extends Entity> @Nullable T one(MinecraftServer minecraft, Class<T> kind)
    {
        var all = minecraft.overworld().getEntitiesOfClass(kind, ALL);
        return all.isEmpty() ? null : all.getFirst();
    }

    private static @Nullable Mob cow(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Mob.class, ALL).stream().filter(mob -> mob.getType() == net.minecraft.world.entity.EntityTypes.COW).findFirst().orElse(null);
    }

    private static Dusted.@Nullable Phase phase(@Nullable Mob mob)
    {
        var dusted = mob == null ? null : mob.getAttached(Dusted.DUSTED);
        return dusted == null ? null : dusted.phase();
    }

    /** Whether its wheel has a petal of a kind, which only clients are shown. */
    private static boolean taken(ClientGameTestContext context, String kind)
    {
        context.waitTicks(5);
        return context.computeOnClient(minecraft -> minecraft.level.getEntitiesOfClass(Monstrance.class, ALL).stream()
                .anyMatch(monstrance -> monstrance.petals().stream().anyMatch(petal -> petal.kinds().contains(kind))));
    }

    private static boolean pod(MinecraftServer minecraft, SleeperPod.Phase phase)
    {
        var pod = one(minecraft, SleeperPod.class);
        return pod != null && pod.phase() == phase;
    }

    private static String told(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var suitor = one(minecraft, Suitor.class);
            var pod = one(minecraft, SleeperPod.class);
            var cow = cow(minecraft);
            return "Suitor " + (suitor == null ? "gone" : suitor.errand() + " at " + suitor.position()) + ", pod " + (pod == null ? "gone" : pod.phase() + " at " + pod.position())
                    + ", cow " + (cow == null ? "gone" : phase(cow) + " at " + cow.position() + " with " + cow.getHealth() + " health");
        });
    }

    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player,type=!voidheart:monstrance,type=!voidheart:garden_bud_head]");
        context.waitTicks(30);
        server.runCommand("kill @e[type=item]");
    }

    /** Nothing shut in and nobody's pet, but one under a roof with a way out. */
    private static void letsBe(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 18 " + (G - 1) + " -4 26 " + (G + 3) + " 4 stone hollow");
        server.runCommand("setblock 18 " + G + " 0 oak_door[facing=east,half=lower]");
        server.runCommand("setblock 18 " + (G + 1) + " 0 oak_door[facing=east,half=upper]");
        server.runCommand("summon cow 22 " + G + " 0");
        server.runCommand("execute as @a at @s run summon wolf 10 " + G + " 10");
        server.runOnServer(minecraft ->
        {
            var wolf = one(minecraft, net.minecraft.world.entity.animal.wolf.Wolf.class);
            wolf.tame(player(minecraft));
        });
        context.waitTicks(20);
        run(server, "suitor kind");
        expect(server.computeOnServer(minecraft -> one(minecraft, Suitor.class) == null), "a Suitor went out for a pet or one shut in");
        server.runCommand("setblock 18 " + (G + 1) + " 0 air");
        server.runCommand("setblock 18 " + G + " 0 air");
        context.waitTicks(5);
        run(server, "suitor kind");
        expect(server.computeOnServer(minecraft -> one(minecraft, Suitor.class) != null), "no Suitor went out for one whose door stands open");
        waitFor(context, server, 1200, () -> "it wasn't walked out of an open door to a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        // Freed before it shuts, so its kind doesn't count
        run(server, "pod part");
        context.waitTicks(30);
        expect(!taken(context, "minecraft:cow") && server.computeOnServer(minecraft -> cow(minecraft) != null && phase(cow(minecraft)) == null && !cow(minecraft).isPassenger()), "a kind freed in time counted, or its cow didn't wake: " + told(server));
        clear(context, server);
        // Left behind in there by one that walked out, it comes after it through the door, not against the wall over it
        server.runCommand("summon cow 13 " + G + " 0 {attributes:[{id:\"minecraft:movement_speed\",base:0}]}");
        context.waitTicks(10);
        run(server, "suitor kind");
        server.runCommand("tp @e[type=voidheart:suitor] 19.4 " + (G + 2.17) + " 0.86");
        waitFor(context, server, 200, () -> "it didn't come out of the door after its cow: " + told(server), minecraft -> phase(cow(minecraft)) == Dusted.Phase.DROWSING);
        clear(context, server);
        server.runCommand("fill 18 " + G + " -4 26 " + (G + 4) + " 4 air");
        expect(server.computeOnServer(minecraft -> one(minecraft, Suitor.class) == null), "the Suitor outlived a kill");
    }

    private static void fetches(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 28 " + G + " 8 34 " + G + " 14 oak_fence");
        server.runCommand("fill 29 " + G + " 9 33 " + G + " 13 air");
        server.runCommand("summon cow 31 " + G + " 11");
        context.waitTicks(10);
        run(server, "suitor kind");
        waitFor(context, server, 600, () -> "it never dusted the cow: " + told(server), minecraft -> phase(cow(minecraft)) == Dusted.Phase.DROWSING);
        expect(server.computeOnServer(minecraft -> one(minecraft, Suitor.class).errand() == Suitor.Errand.DUSTS), "it dusts it");
        context.waitTicks(3);
        expect(context.computeOnClient(minecraft -> minecraft.level.getEntitiesOfClass(Suitor.class, ALL).stream().anyMatch(suitor -> suitor.coat() != null
                && suitor.coat().kinds().contains("minecraft:cow"))), "its wings didn't take the cow's looks");
        waitFor(context, server, 1600, () -> "it never led the cow over its fence to a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        expect(!taken(context, "minecraft:cow"), "its kind counted before its pod shut");
        waitFor(context, server, 260, () -> "the pod didn't shut: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUT));
        expect(taken(context, "minecraft:cow"), "the kind didn't count once its pod shut");
        expect(server.computeOnServer(minecraft -> cow(minecraft).getHealth() == cow(minecraft).getMaxHealth()), "the cow came to harm: " + told(server));
        waitFor(context, server, 400, () -> "it didn't go back into its flower: " + told(server), minecraft -> one(minecraft, Suitor.class) == null);
    }

    /** Three blows, which end the truce, and wake the cow with its petal kept. */
    private static void beatenOpen(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart invasion overgrowth truce forget");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce spare");
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        for (int blow = 0; blow < 3; blow++)
        {
            expect(server.computeOnServer(minecraft -> pod(minecraft, SleeperPod.Phase.SHUT)), "it opened after " + blow + " blows: " + told(server));
            atPod(context, server, InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(7);
        }
        expect(server.computeOnServer(minecraft -> pod(minecraft, SleeperPod.Phase.PARTING)), "three blows didn't open it: " + told(server));
        expect(server.computeOnServer(minecraft -> !OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID())), "beating a pod open didn't end the truce");
        context.waitTicks(30);
        expect(taken(context, "minecraft:cow") && server.computeOnServer(minecraft -> phase(cow(minecraft)) == null && !cow(minecraft).isPassenger()), "the cow didn't wake: " + told(server));
        context.waitTicks(80);
        expect(server.computeOnServer(minecraft -> one(minecraft, SleeperPod.class) == null), "the pod didn't wither");

        // And one cut
        server.runOnServer(minecraft -> cow(minecraft).snapTo(6.5, G, 9.5));
        server.runCommand("execute positioned 6 " + G + " 9 run voidheart invasion overgrowth pod lay");
        waitFor(context, server, 80, () -> "it wasn't laid in a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE)));
        atPod(context, server, InputConstants.MOUSE_BUTTON_RIGHT);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        expect(server.computeOnServer(minecraft -> pod(minecraft, SleeperPod.Phase.PARTING)), "a sickle didn't cut it open: " + told(server));
        clear(context, server);
    }

    private static void atPod(ClientGameTestContext context, TestServerContext server, int button)
    {
        clickOn(context, server, minecraft -> one(minecraft, SleeperPod.class).getBoundingBox().getCenter(), new Vec3(0, 1.5, 2.8), 5, button, "the pod", entity -> entity instanceof SleeperPod);
    }

    private static void dropsItsCatch(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("summon pig 30 " + G + " 0");
        context.waitTicks(10);
        run(server, "suitor kind");
        waitFor(context, server, 800, () -> "it never led the pig: " + told(server), minecraft ->
        {
            var suitor = one(minecraft, Suitor.class);
            return suitor != null && suitor.errand() == Suitor.Errand.LEADS;
        });
        context.waitTicks(30);
        clickOn(context, server, minecraft -> one(minecraft, Suitor.class).getBoundingBox().getCenter(), new Vec3(0, 0.8, 2.4), 2, InputConstants.MOUSE_BUTTON_LEFT, "the Suitor", entity -> entity instanceof Suitor);
        context.waitTicks(Dusted.WAKES + 5);
        expect(server.computeOnServer(minecraft ->
        {
            var pig = one(minecraft, net.minecraft.world.entity.animal.pig.Pig.class);
            var suitor = one(minecraft, Suitor.class);
            return pig != null && phase(pig) == null && pig.getHealth() == pig.getMaxHealth() && (suitor == null || suitor.errand() == Suitor.Errand.HOME);
        }), "a blow didn't have it drop its catch: " + told(server));
        waitFor(context, server, 600, () -> "it didn't flee home: " + told(server), minecraft -> one(minecraft, Suitor.class) == null);
        expect(!taken(context, "minecraft:pig"), "a kind it dropped counted");
        clear(context, server);
    }

    /** A rabbit gets nowhere but by hopping. */
    private static void hops(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("summon rabbit 30 " + G + " 0");
        context.waitTicks(10);
        run(server, "suitor kind");
        waitFor(context, server, 1600, () -> "it never led the rabbit to a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        clear(context, server);
    }

    /** Three kinds of plant make one petal, and all three are left standing. */
    private static void pollen(ClientGameTestContext context, TestServerContext server)
    {
        // Whole beds of them, so that looking about at random comes on them
        server.runCommand("fill 36 " + G + " 4 44 " + G + " 14 poppy");
        server.runCommand("fill 36 " + G + " -6 44 " + G + " 3 dandelion");
        server.runCommand("fill 36 " + G + " -18 44 " + G + " -7 cornflower");
        for (int trip = 0; trip < 3; trip++)
            run(server, "suitor plant");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Suitor.class, ALL).size()) == 3, "three didn't go out for three kinds");
        waitFor(context, server, 1500, () -> "the three never came home: " + told(server), minecraft -> one(minecraft, Suitor.class) == null);
        context.waitTicks(5);
        expect(context.computeOnClient(minecraft -> minecraft.level.getEntitiesOfClass(Monstrance.class, ALL).stream().flatMap(monstrance -> monstrance.petals().stream())
                .anyMatch(petal -> petal.kinds().containsAll(List.of("minecraft:poppy", "minecraft:dandelion", "minecraft:cornflower")))), "three kinds' pollen didn't make one petal");
        server.runOnServer(minecraft ->
        {
            for (var at : BlockPos.betweenClosed(36, G, -18, 44, G, 14))
                expect(minecraft.overworld().getBlockState(at).is(at.getZ() > 3 ? Blocks.POPPY : at.getZ() > -7 ? Blocks.DANDELION : Blocks.CORNFLOWER), "it took more than its pollen at " + at);
        });
        server.runCommand("fill 36 " + G + " -18 44 " + G + " 14 air");
        clear(context, server);
    }

    /** A founder that gnaws whatever stands in it doesn't gnaw, and so wake, what is led through it. */
    private static void ledThroughTeeth(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        run(server, "verdure strain light fruit hungry");
        run(server, "verdure cover 24");
        server.runCommand("summon goat 16 " + G + " 9");
        context.waitTicks(10);
        run(server, "suitor kind");
        waitFor(context, server, 2200, () -> "it was never led through hungry Verdure to a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        expect(server.computeOnServer(minecraft ->
        {
            var goat = one(minecraft, net.minecraft.world.entity.animal.goat.Goat.class);
            return goat.getHealth() == goat.getMaxHealth();
        }), "its founder gnawed what was led through it");
    }

    private static void keptAndWalkedOff(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("summon cow 6.5 " + G + " 9.5");
        context.waitTicks(5);
        run(server, "verdure cover 16");
        server.runCommand("execute positioned 6 " + G + " 9 run voidheart invasion overgrowth pod lay");
        waitFor(context, server, 80, () -> "it wasn't laid in a pod: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUTTING));
        // Which has the Verdure lie low about it
        for (int out : new int[] { 0, 3, 7 })
        {
            int stage = server.computeOnServer(minecraft ->
            {
                var state = minecraft.overworld().getBlockState(new BlockPos(6, G, 9 - out));
                return state.getBlock() instanceof VerdureBlock ? state.getValue(VerdureBlock.STAGE) : -1;
            });
            expect(stage == (out == 0 ? -1 : out == 3 ? 0 : VerdureBlock.RIPE), "the Verdure " + out + " blocks from a pod was at stage " + stage);
        }
        run(server, "pod hurry");
        context.waitTicks(3);
        // Not before the Nursery
        run(server, "pod hurry");
        context.waitTicks(45);
        expect(server.computeOnServer(minecraft -> pod(minecraft, SleeperPod.Phase.SHUT)), "it was walked off at the Bloom: " + told(server));

        tpFlying(server, 3000, G + 12, 3000);
        waitFor(context, server, 1200, () -> "its ground never unloaded", minecraft -> one(minecraft, SleeperPod.class) == null && !minecraft.overworld().isLoaded(new BlockPos(6, G, 9)));
        tpFlying(server, 0.5, G + 12, 0.5);
        waitFor(context, server, 1200, () -> "it didn't come back with its ground: " + told(server), minecraft -> pod(minecraft, SleeperPod.Phase.SHUT) && cow(minecraft) != null
                && cow(minecraft).getVehicle() instanceof SleeperPod && phase(cow(minecraft)) == Dusted.Phase.LYING);

        run(server, "monstrance stage nursery");
        run(server, "pod hurry");
        waitFor(context, server, 80, () -> "no strain walked it off: " + told(server), minecraft -> cow(minecraft) != null && Changelings.holds(cow(minecraft)) && !cow(minecraft).isPassenger());
        expect(server.computeOnServer(minecraft -> phase(cow(minecraft)) == null), "a Changeling was left dusted");
        clear(context, server);
    }
}
