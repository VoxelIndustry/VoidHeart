package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LedgerCount;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymansLedger;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Tallyman's Ledger on real blocks, in the overworld: carried in the relic slot it shows slung at the small of the back; each blow its carrier lands
 * on a husk lays a stroke over the husk's head, and the fifth draws the line across and strikes again a moment later as hard; a blow on another husk
 * starts the count over, and so does a pause past its lapse; a second husk struck in the same tick, as a sweep would, doesn't take the count; and without
 * the ledger the fifth blow is only one. Takes pictures of it carried, of a count of four over a husk, of the count closed and of its second blow.
 */
public class ShoresLedgerClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    /** Long enough between blows for the husk's guard after one to pass. */
    private static final int    BETWEEN      = 12;
    private static final float  BLOW         = 4;
    private static final double X = 0.5, Z = 0.5;
    /** How far before the player each husk stands, the second aside of the first. */
    private static final double AHEAD = 3;
    private static final double ASIDE = 3;
    /** How far aside the first stands, so it shows past the player from behind. */
    private static final double INSIDE = 1.5;
    private static final float  HEALTH = 200;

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

                // Carried, it hangs at the small of the back
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-ledger-carried");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 60 0");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-ledger-side");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 10");

                // Four blows on a husk lay four strokes over its head
                int first = server.computeOnServer(minecraft -> husk(minecraft, -INSIDE).getId());
                int second = server.computeOnServer(minecraft -> husk(minecraft, ASIDE).getId());
                for (int blow = 1; blow <= 4; blow++)
                {
                    strike(context, server, first);
                    int expected = blow;
                    server.runOnServer(minecraft -> expect(strokesOn(minecraft, first) == expected,
                            "Blow " + expected + " should lay a stroke over the husk, not " + strokesOn(minecraft, first)));
                }
                context.takeScreenshot("shores-ledger-count");

                // The fifth closes the count and strikes again as hard a moment later
                float[] health = new float[3];
                server.runOnServer(minecraft -> health[0] = living(minecraft, first).getHealth());
                strike(context, server, first, 0);
                server.runOnServer(minecraft -> health[1] = living(minecraft, first).getHealth());
                context.waitTicks(2);
                context.takeScreenshot("shores-ledger-closed");
                waitFor(context, server, LedgerCount.AGAIN_AFTER + SETTLE_TICKS, "The fifth blow should strike again", minecraft ->
                        living(minecraft, first).getHealth() < health[1]);
                context.takeScreenshot("shores-ledger-again");
                server.runOnServer(minecraft ->
                {
                    health[2] = living(minecraft, first).getHealth();
                    float firstHarm = health[0] - health[1], againHarm = health[1] - health[2];
                    expect(firstHarm > 0 && Math.abs(againHarm - firstHarm) < 0.01F,
                            "The second blow should strike as hard as the fifth, " + againHarm + " after " + firstHarm);
                });
                waitFor(context, server, LedgerCount.AGAIN_AFTER + LedgerCount.CLOSES + SETTLE_TICKS, "The closed count should fade from the husk",
                        minecraft -> mark(minecraft, first) == null);
                context.waitTicks(BETWEEN);

                // A blow on another husk starts the count over there
                for (int blow = 1; blow <= 3; blow++)
                    strike(context, server, first);
                strike(context, server, second);
                server.runOnServer(minecraft ->
                {
                    expect(mark(minecraft, first) == null, "Striking another husk should end the first's count");
                    expect(strokesOn(minecraft, second) == 1, "Striking another husk should start the count over at one there");
                });

                // A pause past its lapse starts it over too
                strike(context, server, second);
                waitFor(context, server, LedgerCount.LAPSE + SETTLE_TICKS, "The count should lapse with no blow", minecraft -> mark(minecraft, second) == null);
                strike(context, server, second);
                server.runOnServer(minecraft -> expect(strokesOn(minecraft, second) == 1, "A blow after the lapse should start the count over"));

                // A blow on another husk in the same tick, as a sweep's, doesn't take the count
                context.waitTicks(BETWEEN);
                server.runOnServer(minecraft ->
                {
                    hit(minecraft, second);
                    hit(minecraft, first);
                    expect(strokesOn(minecraft, second) == 2, "The struck husk should keep the count, not " + strokesOn(minecraft, second));
                    expect(mark(minecraft, first) == null, "A husk struck in the same tick should not take the count");
                });
                waitFor(context, server, LedgerCount.LAPSE + SETTLE_TICKS, "The count should lapse", minecraft -> mark(minecraft, second) == null);

                // Without the ledger, the fifth blow is only one
                carry(server, false);
                for (int blow = 1; blow <= 4; blow++)
                    strike(context, server, first);
                server.runOnServer(minecraft -> health[0] = living(minecraft, first).getHealth());
                strike(context, server, first, 0);
                server.runOnServer(minecraft -> health[1] = living(minecraft, first).getHealth());
                context.waitTicks(LedgerCount.AGAIN_AFTER + SETTLE_TICKS);
                server.runOnServer(minecraft ->
                {
                    expect(living(minecraft, first).getHealth() == health[1], "Without the ledger, the fifth blow should not strike again");
                    expect(mark(minecraft, first) == null, "Without the ledger, no count should be kept");
                });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A husk before the player, held still and hardy enough to take every blow. */
    private static Mob husk(MinecraftServer minecraft, double aside)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, X + aside, FLAT_FEET, Z + AHEAD);
        husk.setPersistenceRequired();
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        husk.setHealth(HEALTH);
        return husk;
    }

    /** The player strikes a husk by hand, then waits out its guard. */
    private static void strike(ClientGameTestContext context, TestServerContext server, int id)
    {
        strike(context, server, id, BETWEEN);
    }

    private static void strike(ClientGameTestContext context, TestServerContext server, int id, int after)
    {
        server.runOnServer(minecraft -> hit(minecraft, id));
        context.waitTicks(Math.max(1, after));
    }

    private static void hit(MinecraftServer minecraft, int id)
    {
        var husk = living(minecraft, id);
        husk.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), BLOW);
    }

    private static LivingEntity living(MinecraftServer minecraft, int id)
    {
        return (LivingEntity) minecraft.overworld().getEntity(id);
    }

    /** The ledger's count over a husk, if one is kept. */
    private static @Nullable TallyMark mark(MinecraftServer minecraft, int id)
    {
        var husk = living(minecraft, id);
        var found = minecraft.overworld().getEntitiesOfClass(TallyMark.class, husk.getBoundingBox().inflate(1),
                mark -> mark.isLedger() && mark.counts(player(minecraft), husk));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static int strokesOn(MinecraftServer minecraft, int id)
    {
        var mark = mark(minecraft, id);
        return mark == null ? 0 : mark.strokes();
    }

    /** Puts the ledger in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.TALLYMANS_LEDGER) : ItemStack.EMPTY), "The relic slot should take the ledger");
            expect(TallymansLedger.carries(player) == carried, "The ledger should be carried only from the relic slot");
        });
    }
}
