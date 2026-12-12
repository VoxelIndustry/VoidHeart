package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Almoner;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Almoner on real blocks: it hangs dormant before its throne, its purse hanging from its right hand; struck it wakes, raises its left hand and flings
 * a handful of coins out over the floor round the player, one where they stand, the rest with room between; a coin lies, opens and snaps shut on the
 * player standing on it, hurting and holding them; stepping off the coins in time spares them; its handful grows as its pattern does; and slain it falls,
 * its coins gone, and re-forms when reset. At its runes drifts of gold heap over its floor, more at more runes, and a coin landing in one sinks out of
 * sight until it opens; slain, its drifts are gone and its purse is given. Takes pictures of it dormant, the coins in flight, lying round the player, one opening and one
 * chewing, the drifts at four runes and at ten, and a sunk coin opening.
 */
public class ShoresAlmonerClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to rest, raise its hand and fling. */
    private static final int MOVE_WAIT_TICKS     = 400;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** How far down the nave from the throne the player stands, and how far back from it the dormant picture is taken. */
    private static final int    NAVE_DOWN = 17;
    private static final int    NAVE_BACK = 16;
    /** How much of a bite's damage the player's resistance lets through is enough to tell a hit. */
    private static final float  HURT      = 2;
    /** How near the player's feet the first coin of a handful lands, and how far clear of every coin they step. */
    private static final double UNDER     = 0.3;
    private static final double CLEAR     = 1.4;
    /** Long enough for a whole handful to land, lie and snap. */
    private static final int    SNAP_WAIT = AlmonerPattern.snapsAt(AlmonerPattern.flight(AlmonerPattern.coins(2))) + SETTLE_TICKS;
    /** Long enough for its drifts to spread over its whole floor. */
    private static final int    DRIFT_WAIT = 1200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.ALMONER).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                double naveX = throne[0] + 0.5, naveZ = throne[2] + NAVE_DOWN + 0.5;
                var atThrone = new Vec3(throne[0], throne[1] + 2.5, throne[2]);
                var upNave = new Vec3(throne[0] + 0.5, hall[1], throne[2] + NAVE_DOWN / 2.0);

                // Dormant before its throne, its purse in hand
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Almoner should stand in its hall", minecraft -> almoner(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-almoner-dormant");
                server.runOnServer(minecraft -> expect(!almoner(minecraft, hall).isAwake(), "The Almoner should sleep until struck"));

                // Struck, it wakes and the veil falls over the way in; the player's resistance lets a bite's harm through, a little
                server.runCommand("effect give @a minecraft:resistance 1000 1 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var almoner = almoner(minecraft, hall);
                    almoner.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(almoner.isAwake(), "A player's blow should wake the Almoner");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));

                // Down the nave, seen from behind the player, it flings a handful round them, one at their feet
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, MOVE_WAIT_TICKS, "The Almoner should fling its coins", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    var coins = coins(minecraft, hall);
                    return !coins.isEmpty() && coins.stream().anyMatch(coin -> coin.tickCount >= 4);
                });
                context.takeScreenshot("shores-almoner-flung");
                waitFor(context, server, AlmonerPattern.flight(AlmonerPattern.coins(0)) + SETTLE_TICKS, "Every coin should land", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return coins(minecraft, hall).stream().allMatch(BitingCoin::lying);
                });
                server.runOnServer(minecraft ->
                {
                    var coins = coins(minecraft, hall);
                    expect(coins.size() >= AlmonerPattern.coins(0) - 1, "A handful should hold its coins, not " + coins.size());
                    var player = player(minecraft);
                    expect(nearest(coins, player.position()).position().distanceTo(new Vec3(naveX, nearest(coins, player.position()).getY(), naveZ)) < UNDER,
                            "The first coin should land where the player stood");
                    for (int a = 0; a < coins.size(); a++)
                        for (int b = a + 1; b < coins.size(); b++)
                            expect(flat(coins.get(a).position(), coins.get(b).position()) >= AlmonerPattern.SPACING - 0.01, "Coins should land apart");
                });
                context.waitTicks(4);
                context.takeScreenshot("shores-almoner-coins");

                // Standing still on it, the player watches it open, then it snaps shut on them, hurting and holding them
                float[] health = new float[1];
                BitingCoin[] underfoot = new BitingCoin[1];
                server.runOnServer(minecraft ->
                {
                    underfoot[0] = nearest(coins(minecraft, hall), player(minecraft).position());
                    health[0] = player(minecraft).getHealth();
                });
                int snaps = server.computeOnServer(minecraft -> AlmonerPattern.snapsAt(underfoot[0].flight()));
                waitFor(context, server, snaps, "The coin underfoot should open", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    return underfoot[0].tickCount >= snaps - AlmonerPattern.OPENS / 3;
                });
                context.takeScreenshot("shores-almoner-opening");
                waitFor(context, server, AlmonerPattern.OPENS + SETTLE_TICKS, "The coin underfoot should snap shut on the player", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    return underfoot[0].bit();
                });
                context.waitTicks(4);
                context.takeScreenshot("shores-almoner-bitten");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(player.getHealth() <= health[0] - HURT, "The bite should hurt a player who stood on it, from " + health[0] + " to " + player.getHealth());
                    expect(player.hasEffect(MobEffects.SLOWNESS), "The bite should hold the player");
                });
                waitFor(context, server, SNAP_WAIT, "The bitten coin should be gone", minecraft -> underfoot[0].isRemoved());

                // At the next handful, the player steps clear of every coin before they snap, and none takes them
                server.runCommand("effect give @a minecraft:instant_health 1 4 true");
                waitFor(context, server, MOVE_WAIT_TICKS, "The Almoner should fling again", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    var coins = coins(minecraft, hall);
                    return !coins.isEmpty() && coins.stream().allMatch(BitingCoin::lying);
                });
                Vec3[] clear = new Vec3[1];
                server.runOnServer(minecraft ->
                {
                    clear[0] = clearOf(coins(minecraft, hall), naveX, hall[1], naveZ);
                    expect(clear[0] != null, "Some floor near the player should lie clear of every coin");
                    holdAt(minecraft, clear[0].x, clear[0].y, clear[0].z, atThrone);
                    health[0] = player(minecraft).getHealth();
                });
                List<BitingCoin> handful = server.computeOnServer(minecraft -> coins(minecraft, hall));
                waitFor(context, server, SNAP_WAIT, "The handful should snap", minecraft ->
                {
                    holdAt(minecraft, clear[0].x, clear[0].y, clear[0].z, null);
                    return handful.stream().allMatch(coin -> coin.isRemoved() || coin.tickCount > AlmonerPattern.snapsAt(coin.flight()));
                });
                server.runOnServer(minecraft ->
                {
                    expect(handful.stream().noneMatch(BitingCoin::bit), "No coin should bite a player who stepped clear");
                    expect(player(minecraft).getHealth() >= health[0], "A player clear of the coins should be spared, from " + health[0] + " to "
                                                                        + player(minecraft).getHealth());
                });

                // From here the player only watches, unharmed: if the Almoner's own handfuls or its risen muster killed them, the hall would empty and the
                // fight lay itself out, its drifts gone
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");

                // Its runes breaking, drifts of gold heap over its floor, seen from the nave looking up it
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + PilgrimRunes.STEP_EVERY);
                waitFor(context, server, DRIFT_WAIT, "Drifts of gold should heap over the hall's floor", minecraft ->
                {
                    holdOn(minecraft, hall, clear[0].x, clear[0].z, upNave);
                    var almoner = almoner(minecraft, hall);
                    return almoner != null && !almoner.driftsSpreading() && drifts(minecraft, citadel, hall) > 0;
                });
                int risen = server.computeOnServer(minecraft -> drifts(minecraft, citadel, hall));
                context.waitTicks(4);
                context.takeScreenshot("shores-almoner-drifts");

                // Its pattern grown, it flings a larger handful round a player wading in a drift, and the coin under them sinks out of sight
                waitFor(context, server, SNAP_WAIT, "The old coins should be gone", minecraft -> handful.stream().allMatch(BitingCoin::isRemoved));
                BlockPos wade = server.computeOnServer(minecraft -> driftNear(minecraft, citadel, hall, naveX, naveZ));
                expect(wade != null, "Some drift should lie on the hall's floor");
                double wadeX = wade.getX() + 0.5, wadeZ = wade.getZ() + 0.5;
                server.runOnServer(minecraft -> holdOn(minecraft, hall, wadeX, wadeZ, atThrone));
                context.waitTicks(2);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim fling");
                server.runOnServer(minecraft -> expect(coins(minecraft, hall).size() > AlmonerPattern.coins(0),
                        "A grown pattern should fling a larger handful, not " + coins(minecraft, hall).size()));
                context.waitTicks(AlmonerPattern.flight(AlmonerPattern.coins(1)) / 2);
                context.takeScreenshot("shores-almoner-grown");
                BitingCoin[] sunk = new BitingCoin[1];
                waitFor(context, server, AlmonerPattern.flight(AlmonerPattern.coins(1)) + SETTLE_TICKS, "The coin under the player should land", minecraft ->
                {
                    holdOn(minecraft, hall, wadeX, wadeZ, null);
                    sunk[0] = nearest(coins(minecraft, hall), new Vec3(wadeX, 0, wadeZ));
                    return sunk[0].lying();
                });
                server.runOnServer(minecraft -> expect(sunk[0].hidden(), "A coin landing in a drift should sink out of sight"));
                int sinks = server.computeOnServer(minecraft -> AlmonerPattern.snapsAt(sunk[0].flight()));
                waitFor(context, server, sinks, "The sunk coin should open", minecraft ->
                {
                    holdOn(minecraft, hall, wadeX, wadeZ, null);
                    return sunk[0].tickCount >= sinks - AlmonerPattern.OPENS / 3;
                });
                context.takeScreenshot("shores-almoner-drift-opening");
                waitFor(context, server, AlmonerPattern.OPENS + SETTLE_TICKS, "The sunk coin should snap shut on the player", minecraft ->
                {
                    holdOn(minecraft, hall, wadeX, wadeZ, null);
                    return sunk[0].bit();
                });
                server.runCommand("effect give @a minecraft:instant_health 1 4 true");

                // Nearly all its runes broken, its drifts have spread and deepened
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + (PilgrimRunes.RUNES - 1));
                waitFor(context, server, DRIFT_WAIT, "The drifts should spread further", minecraft ->
                {
                    holdOn(minecraft, hall, clear[0].x, clear[0].z, upNave);
                    var almoner = almoner(minecraft, hall);
                    return almoner != null && !almoner.driftsSpreading() && drifts(minecraft, citadel, hall) > risen;
                });
                context.waitTicks(4);
                context.takeScreenshot("shores-almoner-drifts-deep");

                // Slain, it falls: the veil lifts, its coins are gone and its fall is kept, and reset it re-forms
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runOnServer(minecraft ->
                {
                    var almoner = almoner(minecraft, hall);
                    almoner.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(almoner.isDeadOrDying(), "A great enough blow should slay the Almoner");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Almoner should be gone, its veil lifted and its coins gone", minecraft ->
                        almoner(minecraft, hall) == null
                        && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL))
                        && coins(minecraft, hall).isEmpty()
                        && drifts(minecraft, citadel, hall) == 0);
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Almoner's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Almoner should be given its purse once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.ALMONERS_PURSE))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Almoner should re-form before its throne", minecraft ->
                {
                    var almoner = almoner(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && almoner != null && !almoner.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Keeps the player standing at a place, looking at a point, or as they look. */
    private static void holdAt(MinecraftServer minecraft, double x, double y, double z, @Nullable Vec3 lookAt)
    {
        var player = player(minecraft);
        if (player.distanceToSqr(x, y, z) > 0.04)
            player.teleportTo(x, y, z);
        if (lookAt != null)
            player.lookAt(EntityAnchorArgument.Anchor.EYES, lookAt);
    }

    /**
     * Keeps the player standing at a place on the hall's floor, on whatever drift lies there, looking at a point, or as they look, the muster risen at its
     * runes sunk again before its blows can knock them off a coin.
     */
    private static void holdOn(MinecraftServer minecraft, int[] hall, double x, double z, @Nullable Vec3 lookAt)
    {
        var level = VoidShores.level(minecraft);
        level.getEntitiesOfClass(Taken.class, box(hall), taken -> taken.entityTags().contains(Pilgrim.RISEN_TAG)).forEach(Taken::discard);
        var cell = BlockPos.containing(x, player(minecraft).getY(), z);
        var floor = level.getBlockState(cell);
        int over = floor.is(ShoresContent.COIN_DRIFT) ? CoinDriftBlock.height(floor.getValue(CoinDriftBlock.DEPTH)) : 0;
        holdAt(minecraft, x, Math.floor(player(minecraft).getY()) + over / 16.0, z, lookAt);
    }

    /** How many cells of its hall's floor lie under drifts. */
    private static int drifts(MinecraftServer minecraft, ShoresCitadel citadel, int[] hall)
    {
        var level = VoidShores.level(minecraft);
        return (int) citadel.hallFloor().stream().filter(cell -> level.getBlockState(new BlockPos(cell[0], hall[1], cell[1])).is(ShoresContent.COIN_DRIFT))
                .count();
    }

    /** The drift nearest a place on its hall's floor, or null. */
    private static @Nullable BlockPos driftNear(MinecraftServer minecraft, ShoresCitadel citadel, int[] hall, double x, double z)
    {
        var level = VoidShores.level(minecraft);
        return citadel.hallFloor().stream().map(cell -> new BlockPos(cell[0], hall[1], cell[1]))
                .filter(pos -> level.getBlockState(pos).is(ShoresContent.COIN_DRIFT))
                .min(Comparator.comparingDouble(pos -> Math.hypot(pos.getX() + 0.5 - x, pos.getZ() + 0.5 - z))).orElse(null);
    }

    /** A place on the aisle near the player's that lies clear of every coin, or null. */
    private static @Nullable Vec3 clearOf(List<BitingCoin> coins, double x, double y, double z)
    {
        for (double reach = 1.5; reach <= 4.5; reach += 0.5)
        {
            for (int sign : new int[] { 1, -1 })
            {
                var place = new Vec3(x, y, z + sign * reach);
                if (coins.stream().allMatch(coin -> flat(coin.position(), place) >= CLEAR))
                    return place;
            }
        }
        return null;
    }

    private static double flat(Vec3 a, Vec3 b)
    {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static BitingCoin nearest(List<BitingCoin> coins, Vec3 to)
    {
        return coins.stream().min(Comparator.comparingDouble(coin -> flat(coin.position(), to))).orElseThrow();
    }

    /** The Almoner alive in its hall. */
    private static @Nullable Almoner almoner(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Almoner.class, box(hall), Almoner::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** The coins flying or lying in its hall. */
    private static List<BitingCoin> coins(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(BitingCoin.class, box(hall), coin -> !coin.isRemoved());
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
