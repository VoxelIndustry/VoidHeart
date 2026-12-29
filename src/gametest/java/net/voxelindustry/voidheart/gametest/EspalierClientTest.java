package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierBoughs;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape.Bearing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Three Changelings lie down together and an Espalier rises between them unless one is struck; its wood takes no harm, its blows are drawn back for and miss
 * whoever steps away; a host beaten hangs down for a sickle and wakes unharmed, or lifts again; it goes through a gap edge on, breaking nothing; it spares
 * planters until struck; it is kept through its ground unloading and falls with its last arm.
 */
public class EspalierClientTest implements FabricClientGameTest
{
    private static final int  G   = FLAT_FEET;
    private static final AABB ALL = new AABB(-80, G - 5, -80, 80, G + 40, 80);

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
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearArea(server, 0);
                tpFlying(server, 0.5, G + 12, -20);
                context.waitTicks(20);
                strikes(context, server);
                beaten(context, server);
                edgeOn(context, server);
                gathers(context, server);
                kept(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0.5 " + G + " 0.5 rotated 0 0 run voidheart invasion overgrowth " + command);
    }

    private static @Nullable Espalier tree(MinecraftServer minecraft)
    {
        var all = minecraft.overworld().getEntitiesOfClass(Espalier.class, ALL);
        return all.isEmpty() ? null : all.getFirst();
    }

    private static String told(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var tree = tree(minecraft);
            if (tree == null)
                return "no Espalier";
            var line = new StringBuilder("an Espalier " + tree.boughs().stage() + " at " + tree.position() + " turned " + tree.getYRot());
            for (int arm = 0; arm < tree.boughs().arms().size(); arm++)
                line.append(", ").append(tree.boughs().arms().get(arm).bearing()).append(tree.host(arm) == null ? " bare" : " with " + tree.host(arm).getHealth());
            return line.toString();
        });
    }

    private static boolean any(MinecraftServer minecraft, Bearing bearing)
    {
        return tree(minecraft) != null && tree(minecraft).boughs().arms().stream().anyMatch(arm -> arm.bearing() == bearing);
    }

    private static Mood mood(Mob host)
    {
        return host.getAttachedOrThrow(ChangelingGraft.GRAFT).mood();
    }

    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("kill @e[type=!player,type=!voidheart:monstrance,type=!voidheart:garden_bud_head]");
        context.waitTicks(30);
        server.runCommand("kill @e[type=item]");
    }

    /** A hard blow by the player, with nothing left of the last one's grace. */
    private static void blow(MinecraftServer minecraft, net.minecraft.world.entity.LivingEntity at, float harm)
    {
        at.damageCooldownTime = 0;
        at.hurtServer(player(minecraft).level(), player(minecraft).damageSources().playerAttack(player(minecraft)), harm);
    }

    /** Drawn back before it lands, and nowhere near whoever stepped away. Its wood takes no harm. */
    private static void strikes(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "espalier raise inert");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var tree = tree(minecraft);
            expect(tree != null && tree.getPassengers().size() == EspalierShape.ARMS, "it bears " + (tree == null ? "nobody" : tree.getPassengers()));
            for (int arm = 0; arm < EspalierShape.ARMS; arm++)
            {
                var rest = EspalierShape.rest(tree.boughs().seed(), arm);
                var host = tree.host(arm);
                expect(host.position().distanceTo(tree.position().add(rest.x(), rest.y(), rest.z())) < 0.2, "arm " + arm + " holds its host at " + host.position());
                expect(mood(host) == Mood.BORNE, "its host is " + mood(host));
            }
        });
        int id = server.computeOnServer(minecraft -> tree(minecraft).getId());
        waitForClient(context, 20, "the client to be told whom it bears", minecraft -> minecraft.level.getEntity(id) instanceof Espalier seen && seen.boughs().arms().size() == EspalierShape.ARMS
                && seen.host(EspalierShape.CROWN) != null);

        server.runCommand("gamemode survival @a");
        tp(server, 0.5, G, 3.2);
        waitFor(context, server, 100, () -> "no arm drew back: " + told(server), minecraft -> any(minecraft, Bearing.DRAWN));
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "it struck before it drew back"));
        waitFor(context, server, EspalierRules.WIND_UP + EspalierRules.LANDS + 6, () -> "its blow never landed: " + told(server),
                minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());

        waitFor(context, server, 100, () -> "no arm drew back again: " + told(server), minecraft -> any(minecraft, Bearing.DRAWN));
        context.waitTicks(EspalierRules.SETTLES + 1);
        server.runOnServer(GameTestKit::heal);
        tp(server, 0.5, G, 14.5);
        waitFor(context, server, 60, () -> "its blow never passed: " + told(server), minecraft -> !any(minecraft, Bearing.DRAWN) && !any(minecraft, Bearing.STRUCK));
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "a blow landed on a player far out of reach");
            blow(minecraft, tree(minecraft), 500);
            expect(tree(minecraft).getHealth() == tree(minecraft).getMaxHealth() && tree(minecraft).isAlive(), "its wood took harm");
        });
        clear(context, server);
    }

    /** A host beaten hangs in reach: left there it lifts at half its health, cut it wakes whole, and struck again it dies. The trunk falls with the last. */
    private static void beaten(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G + 2, -4);
        run(server, "espalier raise inert");
        context.waitTicks(10);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE)));
        sickle(context, server);
        server.runOnServer(minecraft ->
        {
            var low = tree(minecraft).host(EspalierShape.LOW);
            expect(mood(low) == Mood.BORNE, "a sickle cut one that wasn't beaten");
            blow(minecraft, low, 500);
            expect(low.isAlive() && mood(low) == Mood.DROOPING, "a hard blow left it " + mood(low) + ", alive " + low.isAlive());
            expect(tree(minecraft).boughs().arms().getFirst().bearing() == Bearing.DROOPING, "its arm is " + tree(minecraft).boughs().arms().getFirst().bearing());
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            double over = tree(minecraft).host(EspalierShape.LOW).getY() - tree(minecraft).getY();
            expect(over < 0.6, "a beaten arm hangs " + over + " over the ground");
        });
        waitFor(context, server, EspalierRules.DROOPS + 20, () -> "a beaten arm never lifted: " + told(server), minecraft -> tree(minecraft).boughs().arms().getFirst().bearing() == Bearing.HELD);
        server.runOnServer(minecraft ->
        {
            var low = tree(minecraft).host(EspalierShape.LOW);
            expect(Math.abs(low.getHealth() - low.getMaxHealth() * EspalierRules.LIFTS_AT) < 1, "it lifted with " + low.getHealth() + " of " + low.getMaxHealth());
        });

        // Cut
        var cow = server.computeOnServer(minecraft ->
        {
            var low = tree(minecraft).host(EspalierShape.LOW);
            blow(minecraft, low, 500);
            return low;
        });
        // Once it hangs
        context.waitTicks(20);
        sickle(context, server);
        server.runOnServer(minecraft -> expect(mood(cow) == Mood.CUT && !cow.isPassenger(), "a sickle left it " + mood(cow)));
        waitFor(context, server, 80, () -> "the plant never fell off it", minecraft -> !cow.hasAttached(ChangelingGraft.GRAFT));
        server.runOnServer(minecraft ->
        {
            expect(cow.getHealth() == cow.getMaxHealth() && cow.onGround(), "it woke with " + cow.getHealth() + " of " + cow.getMaxHealth() + ", on the ground " + cow.onGround());
            expect(tree(minecraft).boughs().arms().getFirst().bearing() == Bearing.BARE, "its arm isn't bare");
        });

        // Struck on
        var sheep = server.computeOnServer(minecraft ->
        {
            var high = tree(minecraft).host(EspalierShape.HIGH);
            blow(minecraft, high, 500);
            return high;
        });
        context.waitTicks(40);
        server.runOnServer(minecraft -> blow(minecraft, sheep, 500));
        waitFor(context, server, 40, () -> "a second beating didn't kill it: " + told(server), minecraft -> !sheep.isAlive());
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(tree(minecraft).boughs().stage() == EspalierBoughs.Stage.STANDING, "it fell with one arm left"));
        run(server, "espalier cut crown");
        waitFor(context, server, 20, () -> "it didn't fall with its last arm: " + told(server), minecraft -> tree(minecraft).boughs().stage() == EspalierBoughs.Stage.FALLING);
        waitFor(context, server, EspalierShape.TOPPLES + EspalierShape.WITHERS + 20, () -> "it never withered: " + told(server), minecraft -> tree(minecraft) == null);
        clear(context, server);
    }

    /** By hand, on the host its lowest arm bears. */
    private static void sickle(ClientGameTestContext context, TestServerContext server)
    {
        int id = server.computeOnServer(minecraft -> tree(minecraft).host(EspalierShape.LOW).getId());
        clickOn(context, server, minecraft -> tree(minecraft).host(EspalierShape.LOW).getBoundingBox().getCenter(), new Vec3(0, 0.8, -2.8), 10, InputConstants.MOUSE_BUTTON_RIGHT, "the host it bears lowest",
                entity -> entity.getId() == id);
    }

    /** Through a way two blocks wide between tall walls, which its arms are far too wide for. */
    private static void edgeOn(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -12 " + G + " 6 -1 " + (G + 8) + " 12 stone");
        server.runCommand("fill 2 " + G + " 6 12 " + (G + 8) + " 12 stone");
        tp(server, 1, G, 18);
        run(server, "espalier raise inert");
        context.waitTicks(5);
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        server.runCommand("effect give @a resistance infinite 4 true");
        // Through the gap, and not round an end of the wall
        waitFor(context, server, 700, () -> "it never came through: " + told(server), minecraft ->
        {
            var at = tree(minecraft).position();
            expect(at.z < 6 || at.z > 13 || at.x > 0 && at.x < 2, "it came past the wall at " + at + " and not through its gap");
            return at.z > 13.5;
        });
        server.runOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(-12, G, 6, 12, G + 8, 12))
                expect(minecraft.overworld().getBlockState(pos).is(pos.getX() < 0 || pos.getX() > 1 ? Blocks.STONE : Blocks.AIR), "it broke the wall at " + pos);
        });
        server.runCommand("effect clear @a");
        clear(context, server);
        server.runCommand("fill -12 " + G + " 6 12 " + (G + 8) + " 12 air");
    }

    /** Its own come together, lie down and are taken up; a blow meanwhile stops it, and it spares whoever planted it until struck. */
    private static void gathers(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G + 12, 0.5);
        run(server, "bud mixed");
        run(server, "open");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        run(server, "monstrance stage orchard");
        for (var kind : new String[] { "cow", "sheep", "villager" })
        {
            server.runCommand("execute positioned " + (kind.equals("cow") ? 8 : 12) + " " + G + " " + (kind.equals("sheep") ? 14 : 9) + " run voidheart invasion overgrowth changeling " + kind);
            context.waitTicks(2);
        }
        run(server, "espalier gather");
        waitFor(context, server, 700, () -> "no Espalier rose between them: " + told(server), minecraft -> tree(minecraft) != null);
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            var tree = tree(minecraft);
            expect(tree.boughs().stage() == EspalierBoughs.Stage.RISING, "it stood at once");
            expect(Math.abs(tree.host(EspalierShape.LOW).getY() - tree.getY()) < 0.3, "its hosts were lifted before it was up");
            blow(minecraft, tree.host(EspalierShape.LOW), 1);
            expect(tree.boughs().stage() == EspalierBoughs.Stage.FALLING, "a blow didn't stop it");
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var freed = minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, mob -> Changelings.holds(mob) && !(mob instanceof Espalier));
            expect(freed.size() == 3 && freed.stream().noneMatch(mob -> mob.isPassenger() || mood(mob) == Mood.BORNE), "those it rose between are " + freed);
        });
        clear(context, server);

        server.runCommand("execute as @a run voidheart invasion overgrowth truce forget");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce spare");
        server.runCommand("execute positioned 14.5 " + G + " 0.5 rotated -90 0 run voidheart invasion overgrowth espalier raise inert");
        tp(server, 18, G, 0.5);
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "it struck whoever it spares");
            blow(minecraft, tree(minecraft), 1);
            expect(!OvergrowthTruce.get(player(minecraft).level()).spares(player(minecraft).getUUID()), "a blow on its wood didn't end the truce");
        });
        waitFor(context, server, 200, () -> "it never turned on them: " + told(server), minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        clear(context, server);
    }

    private static void kept(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute positioned 14.5 " + G + " 0.5 rotated 0 0 run voidheart invasion overgrowth espalier raise inert");
        context.waitTicks(10);
        int seed = server.computeOnServer(minecraft ->
        {
            Changelings.kneel(tree(minecraft).host(EspalierShape.LOW));
            return tree(minecraft).boughs().seed();
        });
        tpFlying(server, 3000, G + 12, 3000);
        waitFor(context, server, 1200, () -> "its ground never unloaded", minecraft -> tree(minecraft) == null && !minecraft.overworld().isLoaded(new BlockPos(14, G, 0)));
        tpFlying(server, 14.5, G + 12, 0.5);
        waitFor(context, server, 1200, () -> "it didn't come back as it was: " + told(server), minecraft -> tree(minecraft) != null && tree(minecraft).boughs().seed() == seed
                && tree(minecraft).getPassengers().size() == EspalierShape.ARMS && tree(minecraft).host(EspalierShape.CROWN) != null);
        clear(context, server);
    }
}
