package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.content.shores.natives.BackwashSurf;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanTide;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOar;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Ferryman's Oar on real blocks: carried in the relic slot, sprinting, its carrier runs out over still water in the overworld, and slowing sinks into
 * it; on the Shores it strides up onto the high tide and over it, and slowing sinks in, where no tide draws them, though it draws them once the oar is put
 * away, and a Backwash that strikes them can't hold them; and in the Ferryman's flooded hall it strides over that tide too. Takes pictures of the oar
 * slung on the back, and of its carrier striding over water, the coast's tide and the hall's.
 */
public class ShoresOarClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    RAISE_WAIT_TICKS    = 400;
    /** How long the player sprints before they are looked at, and how long they are left once they slow before they should have sunk. */
    private static final int    SPRINT_TICKS        = 24;
    private static final int    SINK_TICKS          = 20;
    /** How long a player is left standing in the tide to see whether it draws them, and how far it draws one without the oar, at least. */
    private static final int    DRAW_TICKS          = 40;
    private static final double UNDRAWN_MOST        = 0.3;
    private static final double DRAWN_AT_LEAST      = 0.4;
    private static final int    BACKWASH_WAIT_TICKS = 200;
    private static final double BACKWASH_NEAR       = 24;
    /** The overworld's pool, its near edge so far ahead of the player and as long again. */
    private static final int    POOL_FROM = 3, POOL_TO = 40;
    private static final int    DOMINION  = 3;
    /** How far inland of the tide zone's edge the player starts on the strand. */
    private static final double ASHORE    = 0.5;
    /** Down the nave from the Ferryman's throne and aside of its axis, between the slabs and clear of where it hovers, where the player starts in its hall. */
    private static final int    HALL_BACK = 24;
    private static final double HALL_ASIDE = 5.5;
    private static final int    GROWN     = FerrymanTide.FULL_AT;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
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

                // Carried, it is slung across the back
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-oar-carried");

                // Sprinting, its carrier runs out over still water, and slowing sinks into it
                server.runCommand("fill -2 " + (FLAT_GROUND - 1) + " " + POOL_FROM + " 2 " + FLAT_GROUND + " " + POOL_TO + " minecraft:water");
                context.waitTicks(SETTLE_TICKS);
                double water = FLAT_GROUND + FerrymansOar.WATER_FLOOR.max(Direction.Axis.Y);
                sprint(context, true);
                context.waitTicks(SPRINT_TICKS);
                expectClient(context, "The carrier should stride over the water, not swim in it", minecraft ->
                        minecraft.player.getZ() > POOL_FROM + 1 && minecraft.player.getY() >= water - 0.05 && !minecraft.player.isInWater());
                context.takeScreenshot("shores-oar-water");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(player.getZ() > POOL_FROM + 1 && player.getY() >= water - 0.05,
                            "The server should have the carrier over the water too, at " + player.position());
                });
                sprint(context, false);
                waitForClient(context, SINK_TICKS, "Slowing, the carrier should sink into the water", minecraft -> minecraft.player.isInWater());

                // On the Shores, sprinting from the strand, it strides up onto the high tide and over it
                server.runCommand("voidheart shores weep calm 600");
                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart shores tide high");
                var landing = VoidShores.landing(DOMINION);
                double x = landing.getX() + 0.5, z = -(ShoresTerrain.TIDE + ASHORE);
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                server.runCommand(in + aimedPose(x, landing.getY() + 4, z, x, landing.getY(), z + 6));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                int ground = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(x),
                        (int) Math.floor(z)));
                server.runCommand(in + aimedPose(x, ground, z, x, ground, z + 6));
                server.runCommand("gamemode survival @a");
                context.waitTicks(SETTLE_TICKS);
                sprint(context, true);
                context.waitTicks(SPRINT_TICKS);
                context.takeScreenshot("shores-oar-tide");
                String seen = context.computeOnClient(minecraft -> "at " + minecraft.player.position() + ", the surface at " + ShoresTide.SURFACE + ", the tide's line at "
                        + ShoresTide.line(ShoresClocks.tideTime(minecraft.level)) + ", sprinting " + minecraft.player.isSprinting() + ", from the ground at " + ground);
                expectClient(context, "The carrier should stride up onto the tide and over it, " + seen, minecraft ->
                        minecraft.player.getY() >= ShoresTide.SURFACE - 0.05 && ShoresTide.inTide(ShoresClocks.tideTime(minecraft.level), ShoresTide.SURFACE - 0.01,
                                minecraft.player.getZ()));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    double time = ShoresClocks.tideTime(VoidShores.level(minecraft));
                    expect(player.getY() >= ShoresTide.SURFACE - 0.05 && !ShoresTide.inTide(time, player.getY(), player.getZ()),
                            "The server should have the carrier over the tide, not in it, at " + player.position());
                });
                sprint(context, false);
                waitFor(context, server, SINK_TICKS, "Slowing, the carrier should sink into the tide", minecraft ->
                {
                    var player = player(minecraft);
                    return ShoresTide.inTide(ShoresClocks.tideTime(VoidShores.level(minecraft)), player.getY(), player.getZ());
                });

                // Standing in it, no tide draws them, and a Backwash that strikes them can't hold them; without the oar the tide draws them seaward. The
                // high tide raises Backwashes of its own near them, whose blows knock them about, so those are put away while they are watched
                waitFor(context, server, SETTLE_TICKS * 2, "The carrier should come to rest in the tide", minecraft ->
                {
                    var player = player(minecraft);
                    strays(minecraft, -1);
                    return player.onGround() && player.getDeltaMovement().horizontalDistanceSqr() < 1.0E-6;
                });
                double[] at = new double[1];
                server.runOnServer(minecraft -> at[0] = player(minecraft).getZ());
                stand(context, server, DRAW_TICKS);
                server.runOnServer(minecraft -> expect(Math.abs(player(minecraft).getZ() - at[0]) < UNDRAWN_MOST,
                        "The tide should not draw the oar's carrier, who moved from " + at[0] + " to " + player(minecraft).getZ()));
                int arm = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    return BackwashSurf.raise(VoidShores.level(minecraft), BlockPos.containing(player.getX(), player.getY(), player.getZ() + 2)).getId();
                });
                boolean[] reared = new boolean[1], held = new boolean[1];
                waitFor(context, server, BACKWASH_WAIT_TICKS, "The Backwash should rear at the carrier, strike and sink without holding them", minecraft ->
                {
                    heal(minecraft);
                    strays(minecraft, arm);
                    var backwash = (Backwash) VoidShores.level(minecraft).getEntity(arm);
                    if (backwash == null)
                        return false;
                    reared[0] |= backwash.state() == Backwash.REARING;
                    held[0] |= backwash.state() == Backwash.HOLDING;
                    return reared[0] && backwash.state() == Backwash.SINKING;
                });
                server.runOnServer(minecraft -> expect(!held[0], "A Backwash should never hold the oar's carrier"));
                carry(server, false);
                server.runOnServer(minecraft -> at[0] = player(minecraft).getZ());
                stand(context, server, DRAW_TICKS);
                server.runOnServer(minecraft -> expect(player(minecraft).getZ() - at[0] >= DRAWN_AT_LEAST,
                        "Without the oar the tide should draw the player seaward, but they moved from " + at[0] + " to " + player(minecraft).getZ()));

                // In the Ferryman's flooded hall it strides over that tide too
                server.runCommand("voidheart shores tide low");
                server.runCommand("gamemode spectator @a");
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(each -> plan.pilgrim(each) == ShoresPilgrim.FERRYMAN).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Ferryman should stand in its hall", minecraft -> ferryman(minecraft, hall) != null);
                server.runCommand("gamemode survival @a");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + GROWN);
                waitFor(context, server, SETTLE_TICKS * 3, "The Ferryman's runes should break", minecraft -> ferryman(minecraft, hall).broken() == GROWN);
                server.runCommand("kill @e[type=voidheart:taken,tag=" + Pilgrim.RISEN_TAG + "]");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim flood high");
                double hx = throne[0] - HALL_ASIDE, hz = throne[2] + HALL_BACK;
                server.runCommand(in + aimedPose(hx, hall[1], hz, hx, hall[1], hz + 6));
                carry(server, true);
                waitFor(context, server, SETTLE_TICKS * 3, "The hall's tide should stand at high water under the player", minecraft ->
                        ferryman(minecraft, hall).tideLevel() >= 1 && ferryman(minecraft, hall).inTide(hx, hall[1], hz));
                sprint(context, true);
                context.waitTicks(SPRINT_TICKS / 2);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var ferryman = ferryman(minecraft, hall);
                    expect(player.getY() >= hall[1] + FerrymanTide.DEPTH - 0.05 && ferryman.inTide(player.getX(), hall[1], player.getZ()),
                            "The carrier should stride over the hall's tide, at " + player.position());
                });
                context.takeScreenshot("shores-oar-hall");
                sprint(context, false);
                waitFor(context, server, SINK_TICKS, "Slowing, the carrier should sink into the hall's tide", minecraft ->
                {
                    var player = player(minecraft);
                    return ferryman(minecraft, hall).inTide(player.getX(), player.getY(), player.getZ());
                });

                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Leaves the player standing so many ticks with no Backwash of the tide's own near them. */
    private static void stand(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        int[] stood = new int[1];
        waitFor(context, server, ticks + SETTLE_TICKS, "The player should be left standing", minecraft ->
        {
            heal(minecraft);
            strays(minecraft, -1);
            return ++stood[0] >= ticks;
        });
    }

    /** Puts away the Backwashes the high tide raised near the player, all but the one raised on purpose. */
    private static void strays(MinecraftServer minecraft, int kept)
    {
        var player = player(minecraft);
        for (var backwash : VoidShores.level(minecraft).getEntitiesOfClass(Backwash.class, player.getBoundingBox().inflate(BACKWASH_NEAR)))
            if (backwash.getId() != kept)
                backwash.discard();
    }

    /** Holds the keys to sprint forward, or lets them go. */
    private static void sprint(ClientGameTestContext context, boolean on)
    {
        if (on)
        {
            context.getInput().holdKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keySprint);
        }
        else
        {
            context.getInput().releaseKey(options -> options.keySprint);
            context.getInput().releaseKey(options -> options.keyUp);
        }
    }

    /** Puts the oar in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.FERRYMANS_OAR) : ItemStack.EMPTY), "The relic slot should take the oar");
            expect(FerrymansOar.carries(player) == carried, "The oar should be carried only from the relic slot");
        });
    }

    private static @Nullable Ferryman ferryman(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Ferryman.class, new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1),
                Ferryman::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }
}
