package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.shores.BatonHud;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BatonBeat;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorsBaton;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Precentor's Baton on real blocks, in the overworld: carried in the relic slot it shows thrust through the belt; the first blow its carrier lands on a
 * husk with a sword starts a beat at the sword's swing, and blows on each beat after chain, striking harder up to the longest chain, while the carrier's
 * client keeps the beat too; a blow off the beat breaks the chain but the beat keeps going, so a blow on a later beat starts a chain again; with no blow
 * for long enough the beat lapses on the client and the next blow starts it over; and without the baton every blow strikes alike. Takes pictures of it
 * carried, of the ring closing on the crosshair before a beat, of its flash on the beat, and of the baton's bands brightening on a beat.
 */
public class ShoresBatonClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    private static final float  BLOW         = 4;
    private static final double X = 0.5, Z = 0.5;
    private static final double AHEAD  = 2.5;
    private static final float  HEALTH = 400;
    /** How long after a beat a blow falls off it, past the husk's guard after the blow on that beat. */
    private static final int    OFF_BEAT = 11;
    /** How long before a beat the ring closing on the crosshair is pictured. */
    private static final int    CLOSING = 4;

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

                // Carried, it is thrust through the belt
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                face(context, server, 180);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-baton-carried");
                face(context, server, 225, 180);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-baton-side");

                // A sword in hand sets the beat's tempo
                face(context, server, 0);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)));
                context.waitTicks(2);
                int period = server.computeOnServer(minecraft -> BatonBeat.period(player(minecraft).getCurrentItemAttackStrengthDelay()));
                expect(period == 16, "A sword's beat should fall every 16 ticks, not " + period);
                expect(OFF_BEAT > BatonBeat.LATE && period - OFF_BEAT - 1 > BatonBeat.EARLY, "The blow meant off the beat should fall clear of it");
                int husk = server.computeOnServer(minecraft -> husk(minecraft).getId());
                hideGui(context, false);

                // The first blow starts the beat, plainly; each on a beat after chains and strikes harder, up to the longest chain
                long start = strike(context, server, husk, 0, BLOW, "The first blow");
                for (int beat = 1; beat <= BatonBeat.LONGEST; beat++)
                {
                    if (beat == 4)
                    {
                        awaitTick(context, server, start + (long) beat * period - CLOSING);
                        context.waitTicks(1);
                        context.takeScreenshot("shores-baton-closing");
                    }
                    // Turned from the husk behind them, the carrier's baton shows from the front
                    if (beat == BatonBeat.LONGEST)
                    {
                        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                        face(context, server, 180);
                    }
                    int chain = Math.min(BatonBeat.LONGEST, beat + 1);
                    strike(context, server, husk, start + (long) beat * period, BLOW * BatonBeat.multiplier(chain), "A blow on beat " + beat);
                    if (beat == 4)
                        context.takeScreenshot("shores-baton-flash");
                    if (beat == BatonBeat.LONGEST)
                    {
                        context.waitTicks(1);
                        context.takeScreenshot("shores-baton-pulse");
                        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                        face(context, server, 0);
                    }
                }
                waitForClient(context, SETTLE_TICKS, "The carrier's client should keep the beat at the longest chain", minecraft ->
                        chainOnClient(minecraft) == BatonBeat.LONGEST);
                expect(context.computeOnClient(minecraft ->
                {
                    var keep = BatonHud.beat(minecraft.player.getId(), minecraft.level.getGameTime());
                    return keep != null && keep.period() == 16;
                }), "The client's beat should keep the sword's tempo");

                // A blow off the beat breaks the chain, but the beat goes on: a blow on a later beat starts a chain again
                int last = BatonBeat.LONGEST;
                strike(context, server, husk, start + (long) last * period + OFF_BEAT, BLOW, "A blow off the beat");
                waitForClient(context, SETTLE_TICKS, "A blow off the beat should break the chain on the client too", minecraft -> chainOnClient(minecraft) == 0);
                strike(context, server, husk, start + (long) (last + 2) * period, BLOW, "The first blow on a beat after one off it");
                strike(context, server, husk, start + (long) (last + 3) * period, BLOW * BatonBeat.multiplier(2), "The next blow on the beat");

                // With no blow for long enough the beat lapses, and the next blow starts it over
                long lapsed = start + (long) (last + 3) * period + (long) BatonBeat.LAPSE * period + SETTLE_TICKS;
                awaitTick(context, server, lapsed);
                waitForClient(context, SETTLE_TICKS, "The beat should lapse on the client with no blow", minecraft -> chainOnClient(minecraft) < 0);
                long again = strike(context, server, husk, lapsed + 1, BLOW, "The first blow after the beat lapsed");
                strike(context, server, husk, again + period, BLOW * BatonBeat.multiplier(2), "A blow on the next beat after it started over");
                hideGui(context, true);

                // Without the baton, every blow strikes alike
                awaitTick(context, server, again + period + (long) BatonBeat.LAPSE * period + SETTLE_TICKS);
                carry(server, false);
                long plain = strike(context, server, husk, 0, BLOW, "A blow without the baton");
                for (int beat = 1; beat <= 3; beat++)
                    strike(context, server, husk, plain + (long) beat * period, BLOW, "A blow on the beat without the baton");
                expect(context.computeOnClient(minecraft -> chainOnClient(minecraft) < 0), "Without the baton, no beat should be kept");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A husk before the player, held still, bare of armour and hardy enough to take every blow. */
    private static Mob husk(MinecraftServer minecraft)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, X, FLAT_FEET, Z + AHEAD);
        husk.setPersistenceRequired();
        husk.setNoAi(true);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        husk.setHealth(HEALTH);
        return husk;
    }

    /** Turns the player to a yaw, their body with their head, so the camera before them sees them square on. */
    private static void face(ClientGameTestContext context, TestServerContext server, float yaw)
    {
        face(context, server, yaw, yaw);
    }

    /** Turns the player's head to a yaw and their body to another, so the camera before them sees them from aside. */
    private static void face(ClientGameTestContext context, TestServerContext server, float yaw, float body)
    {
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " " + yaw + " 10");
        context.waitTicks(2);
        context.runOnClient(minecraft ->
        {
            minecraft.player.yBodyRot = body;
            minecraft.player.yBodyRotO = body;
        });
    }

    /** Waits until the server reaches a tick, or goes on if it is past it. */
    private static void awaitTick(ClientGameTestContext context, TestServerContext server, long tick)
    {
        waitFor(context, server, (int) Math.max(1, tick - gameTime(server)) + SETTLE_TICKS, "The server should reach tick " + tick,
                minecraft -> minecraft.overworld().getGameTime() >= tick);
    }

    private static long gameTime(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
    }

    /**
     * The player strikes the husk by hand at a tick, or at once for 0, and the blow should harm it by as much as expected; gives the tick it fell on.
     */
    private static long strike(ClientGameTestContext context, TestServerContext server, int id, long at, float harm, String what)
    {
        if (at > 0)
            awaitTick(context, server, at);
        long[] struck = new long[1];
        server.runOnServer(minecraft ->
        {
            var husk = living(minecraft, id);
            float before = husk.getHealth();
            struck[0] = minecraft.overworld().getGameTime();
            husk.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), BLOW);
            float dealt = before - husk.getHealth();
            expect(Math.abs(dealt - harm) < 0.01F, what + " at tick " + struck[0] + " (meant for " + at + ") should harm the husk by " + harm + ", not " + dealt);
        });
        context.waitTicks(1);
        return struck[0];
    }

    private static LivingEntity living(MinecraftServer minecraft, int id)
    {
        return (LivingEntity) minecraft.overworld().getEntity(id);
    }

    /** The chain the player's client knows of, or -1 with no beat kept. */
    private static int chainOnClient(Minecraft minecraft)
    {
        var keep = BatonHud.beat(minecraft.player.getId(), minecraft.level.getGameTime());
        return keep == null ? -1 : keep.chain();
    }

    /** Puts the baton in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.PRECENTORS_BATON) : ItemStack.EMPTY), "The relic slot should take the baton");
            expect(PrecentorsBaton.carries(player) == carried, "The baton should be carried only from the relic slot");
        });
    }
}
