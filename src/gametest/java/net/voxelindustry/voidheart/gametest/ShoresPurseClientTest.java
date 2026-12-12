package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonersPurse;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PurseCoin;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PurseCoins;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Almoner's Purse on real blocks, in the overworld: carried in the relic slot it hangs at the front of the hip; a husk its carrier slays drops a coin
 * that hops to the floor where it fell and lies waiting; the next husk to stand on it springs it, and it opens quickly and bites, hurting and holding it;
 * its carrier standing on one is never bitten; a slain cow drops none, and nor does a husk slain without the purse; one coin more than a carrier may have
 * waiting springs the oldest; and a coin left lying springs on its own in time. Takes pictures of it carried, from the front and the side, of a coin
 * lying where its husk fell and of one opening under a husk.
 */
public class ShoresPurseClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    private static final double X = 0.5, Z = 0.5;
    /** How far before the player the husks fall. */
    private static final double AHEAD = 3;
    /** How far apart the husks of a row fall, so their coins lie apart. */
    private static final double APART = 2.5;
    /** Long enough for a dropped coin to land. */
    private static final int    LANDS = PurseCoins.HOP + 4;
    /** How far from where its husk fell a coin may lie. */
    private static final double NEAR  = PurseCoins.SCATTER * 1.5 + 0.05;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            clearScene(server);
            clearArea(server, 0);
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 1000 4 true");
            server.runCommand("effect give @a minecraft:saturation 1000 0 true");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                hideGui(context, true);

                // Carried, it hangs at the front of the hip
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-purse-carried");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -60 0");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-purse-side");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 40");

                // A husk it slays drops a coin that hops to the floor where it fell and lies waiting
                double fellX = X, fellZ = Z + AHEAD;
                slay(server, EntityTypes.HUSK, fellX, fellZ);
                context.waitTicks(LANDS);
                PurseCoin coin = server.computeOnServer(minecraft ->
                {
                    var coins = coins(minecraft, fellX, fellZ, NEAR);
                    expect(coins.size() == 1, "A slain husk should drop one coin where it fell, not " + coins.size());
                    var dropped = coins.getFirst();
                    expect(dropped.lying() && dropped.waiting(), "Its coin should lie waiting on the floor");
                    expect(Math.abs(dropped.getY() - FLAT_FEET) < 0.01, "Its coin should lie on the floor's top, not at " + dropped.getY());
                    return dropped;
                });
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-purse-coin");

                // The next husk to stand on it springs it: it opens quickly and bites, hurting and holding it
                int husk = server.computeOnServer(minecraft -> hardy(minecraft, EntityTypes.HUSK, coin.getX(), coin.getZ()).getId());
                context.waitTicks(2);
                context.takeScreenshot("shores-purse-opening");
                waitFor(context, server, PurseCoins.SPRING + SETTLE_TICKS, "The coin should snap shut on the husk standing on it", minecraft -> coin.bit());
                server.runOnServer(minecraft ->
                {
                    var living = (LivingEntity) minecraft.overworld().getEntity(husk);
                    expect(living.getHealth() < living.getMaxHealth(), "The coin's bite should hurt the husk");
                    expect(living.hasEffect(MobEffects.SLOWNESS), "The coin's bite should hold the husk");
                    expect(living.getLastHurtByMob() == player(minecraft), "The coin's bite should be its carrier's");
                    living.discard();
                });
                waitFor(context, server, AlmonerPattern.CHEWS + SETTLE_TICKS, "The bitten coin should go", minecraft -> coin.isRemoved());

                // Its carrier standing on a coin is never bitten
                slay(server, EntityTypes.HUSK, fellX, fellZ);
                context.waitTicks(LANDS);
                PurseCoin under = server.computeOnServer(minecraft -> coins(minecraft, fellX, fellZ, NEAR).getFirst());
                float[] health = new float[1];
                server.runOnServer(minecraft ->
                {
                    player(minecraft).teleportTo(under.getX(), FLAT_FEET, under.getZ());
                    health[0] = player(minecraft).getHealth();
                });
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft ->
                {
                    expect(under.waiting(), "A coin should not spring under its carrier");
                    expect(player(minecraft).getHealth() >= health[0], "A coin should never bite its carrier");
                    player(minecraft).teleportTo(X, FLAT_FEET, Z);
                    under.discard();
                });

                // A slain cow drops none, and nor does a husk slain without the purse
                slay(server, EntityTypes.COW, fellX, fellZ);
                context.waitTicks(LANDS);
                server.runOnServer(minecraft -> expect(coins(minecraft, fellX, fellZ, NEAR).isEmpty(), "A slain cow should drop no coin"));
                carry(server, false);
                slay(server, EntityTypes.HUSK, fellX, fellZ);
                context.waitTicks(LANDS);
                server.runOnServer(minecraft -> expect(coins(minecraft, fellX, fellZ, NEAR).isEmpty(), "A husk slain without the purse should drop no coin"));
                carry(server, true);

                // One coin more than may wait springs the oldest
                for (int fallen = 0; fallen <= PurseCoins.MOST; fallen++)
                {
                    slay(server, EntityTypes.HUSK, X + (fallen - PurseCoins.MOST / 2.0) * APART, Z + AHEAD + APART);
                    context.waitTicks(LANDS);
                }
                server.runOnServer(minecraft ->
                {
                    var row = coins(minecraft, X, Z + AHEAD + APART, PurseCoins.MOST * APART);
                    long waiting = row.stream().filter(PurseCoin::waiting).count();
                    expect(waiting == PurseCoins.MOST, "A carrier should have at most " + PurseCoins.MOST + " coins waiting, not " + waiting);
                    expect(coins(minecraft, X - PurseCoins.MOST / 2.0 * APART, Z + AHEAD + APART, NEAR).stream().noneMatch(PurseCoin::waiting),
                            "The oldest coin should spring");
                });

                // Left lying, they spring on their own in time
                waitFor(context, server, PurseCoins.LASTS + AlmonerPattern.SHUT + SETTLE_TICKS * 2, "Coins left lying should spring on their own and go",
                        minecraft -> coins(minecraft, X, Z + AHEAD + APART, PurseCoins.MOST * APART).isEmpty());
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The player slays a creature where it stands. */
    private static void slay(TestServerContext server, EntityType<? extends Mob> type, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, x, FLAT_FEET, z);
            mob.setNoAi(true);
            mob.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 1000);
            expect(mob.isDeadOrDying(), "The blow should slay the " + type);
        });
    }

    /** A creature held still where it stands. */
    private static Mob hardy(MinecraftServer minecraft, EntityType<? extends Mob> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, FLAT_FEET, z);
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        return mob;
    }

    /** The purse's coins within so far flat of a place. */
    private static List<PurseCoin> coins(MinecraftServer minecraft, double x, double z, double within)
    {
        return minecraft.overworld().getEntitiesOfClass(PurseCoin.class, new AABB(x - within, FLAT_FEET - 1, z - within, x + within, FLAT_FEET + 2, z + within),
                coin -> !coin.isRemoved() && Math.hypot(coin.getX() - x, coin.getZ() - z) <= within);
    }

    /** Puts the purse in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.ALMONERS_PURSE) : ItemStack.EMPTY), "The relic slot should take the purse");
            expect(AlmonersPurse.carries(player) == carried, "The purse should be carried only from the relic slot");
        });
    }
}
