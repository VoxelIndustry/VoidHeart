package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplightersSnuffer;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.SnufferShade;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Lamplighter's Snuffer on real blocks, in the overworld: carried in the relic slot it shows tucked through the belt at the back; at midnight its carrier
 * is shaded, and a husk out on the open ground ten blocks off never takes them for its target, while one a couple of blocks off does; drawn back out of the
 * shade's reach the husk loses them and doesn't find them again; without the snuffer the husk at ten blocks sees them at once; and at noon, the snuffer
 * carried, it sees them as usual. Takes pictures of the snuffer carried, from behind and from the side.
 */
public class ShoresSnufferClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    /** How long a husk is given to take the player for its target, well past how often it looks, and how long it is watched to see that it doesn't. */
    private static final int    SEEN_WAIT_TICKS   = 200;
    private static final int    UNSEEN_TICKS      = 120;
    private static final int    LOSE_WAIT_TICKS   = SnufferShade.LOOK_EVERY * 4;
    private static final double X = 0.5, Z = 0.5;
    /** How far off the husk stands when it should not see a shaded carrier, and when it should. */
    private static final double FAR  = 10;
    private static final double NEAR = 2.5;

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

                // Carried, it is tucked through the belt at the back
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-snuffer-carried");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 60 0");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-snuffer-side");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 180 0");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // In light, the carrier isn't shaded
                server.runOnServer(minecraft -> expect(!LamplightersSnuffer.shaded(player(minecraft)), "The carrier should not be shaded at noon, in light "
                        + light(minecraft)));

                // At midnight, out on the open ground, they are
                freezeTime(server, "midnight");
                waitFor(context, server, SETTLE_TICKS * 2, () -> "The carrier should be shaded at midnight", minecraft ->
                        LamplightersSnuffer.shaded(player(minecraft)));

                // A husk ten blocks off never takes the shaded carrier for its target
                int husk = server.computeOnServer(minecraft -> husk(minecraft, FAR).getId());
                unseen(context, server, husk, "A husk " + FAR + " blocks off should not see the shaded carrier");

                // Brought a couple of blocks off, it sees them
                server.runOnServer(minecraft -> place(minecraft, husk, NEAR));
                waitFor(context, server, SEEN_WAIT_TICKS, "A husk " + NEAR + " blocks off should see the shaded carrier", minecraft -> hunts(minecraft, husk));

                // Drawn back out of the shade's reach, it loses them, and doesn't find them again
                server.runOnServer(minecraft -> place(minecraft, husk, FAR));
                waitFor(context, server, LOSE_WAIT_TICKS, "A husk hunting the shaded carrier from " + FAR + " blocks off should lose them",
                        minecraft -> !hunts(minecraft, husk));
                unseen(context, server, husk, "A husk that lost the shaded carrier should not find them again from " + FAR + " blocks off");

                // Without the snuffer, the husk ten blocks off sees them at once
                carry(server, false);
                waitFor(context, server, SEEN_WAIT_TICKS, "Without the snuffer, a husk " + FAR + " blocks off should see the player at midnight",
                        minecraft -> hunts(minecraft, husk));

                // At noon, the snuffer carried, a fresh husk ten blocks off sees them as usual
                server.runOnServer(minecraft -> minecraft.overworld().getEntity(husk).discard());
                carry(server, true);
                freezeTime(server, "noon");
                waitFor(context, server, SETTLE_TICKS * 2, () -> "The carrier should not be shaded at noon", minecraft ->
                        !LamplightersSnuffer.shaded(player(minecraft)));
                int lit = server.computeOnServer(minecraft -> husk(minecraft, FAR).getId());
                waitFor(context, server, SEEN_WAIT_TICKS, "In light, a husk " + FAR + " blocks off should see the snuffer's carrier as usual",
                        minecraft -> hunts(minecraft, lit));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A husk so many blocks before the player, held where it stands so only its sight decides whether it hunts them. */
    private static Mob husk(MinecraftServer minecraft, double off)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, X, FLAT_FEET, Z + off);
        husk.setPersistenceRequired();
        husk.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100000, 10, false, false));
        return husk;
    }

    private static void place(MinecraftServer minecraft, int id, double off)
    {
        minecraft.overworld().getEntity(id).teleportTo(X, FLAT_FEET, Z + off);
    }

    private static boolean hunts(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Mob mob && mob.getTarget() == player(minecraft);
    }

    /** Watches a husk long enough that it would have taken the player for its target, if it saw them. */
    private static void unseen(ClientGameTestContext context, TestServerContext server, int id, String message)
    {
        int[] watched = new int[1];
        waitFor(context, server, UNSEEN_TICKS + SETTLE_TICKS, "The husk should be watched", minecraft ->
        {
            expect(!hunts(minecraft, id), message + ", in light " + light(minecraft));
            return ++watched[0] >= UNSEEN_TICKS;
        });
    }

    private static String light(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().getMaxLocalRawBrightness(player.blockPosition()) + " at the feet and "
               + player.level().getMaxLocalRawBrightness(player.blockPosition().above()) + " at the head";
    }

    /** Puts the snuffer in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.LAMPLIGHTERS_SNUFFER) : ItemStack.EMPTY), "The relic slot should take the snuffer");
            expect(LamplightersSnuffer.carries(player) == carried, "The snuffer should be carried only from the relic slot");
        });
    }
}
