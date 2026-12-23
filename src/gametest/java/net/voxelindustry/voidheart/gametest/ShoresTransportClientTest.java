package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTransport;
import net.voxelindustry.voidheart.common.world.shores.ShoresTransportBlocks;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;

import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The transport wrecked in the Shores' sealed dominion: its review commands, every block of it as its plan lays it, a creature of the void that hunts a
 * player at its edge but can't follow them in, one caught inside walking out, and the vault, which tells whoever comes up to it what it held once each
 * time and sickens them unless they are in creative. Takes pictures of it from outside, above and within.
 */
public class ShoresTransportClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    HUNT_TICKS          = 240;
    private static final int    LEAVE_TICKS         = 600;
    private static final int    VIEW_CHUNKS         = 14;
    private static final double EYE                 = 1.6;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores fret stop");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var wreck = ShoresPlan.of(seed).transport(ShoresLanding.SEALED);

                server.runCommand("execute as @a run voidheart shores transport");
                context.waitTicks(20);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runOnServer(minecraft -> expectAt(minecraft, wreck.entrance(), "before the break"));
                checkBlocks(server, wreck);
                outside(context, server, world, wreck);
                inside(context, server, wreck);
                checkWard(context, server, wreck);
                checkVault(context, server, wreck);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void expectAt(MinecraftServer minecraft, int[] at, String where)
    {
        var player = player(minecraft);
        expect(player.level() == VoidShores.level(minecraft) && player.blockPosition().equals(new BlockPos(at[0], at[1], at[2])),
                "The command should stand the player " + where + ", not at " + player.blockPosition());
    }

    /** Every block of its codes is written, bar what joins its neighbours, and its crater is dug. */
    private static void checkBlocks(TestServerContext server, ShoresTransport wreck)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            int checked = 0;
            for (int x = wreck.keel() - 34; x <= wreck.keel() + 34; x++)
            {
                for (int z = -250; z <= -136; z++)
                {
                    for (int y = wreck.level() - 2; y < wreck.level() + 22; y++)
                    {
                        int code = wreck.code(x, y, z);
                        if (code == 0)
                            continue;
                        var pos = new BlockPos(x, y, z);
                        expect(level.getBlockState(pos).is(ShoresTransportBlocks.state(code).getBlock()),
                                "The wreck should have " + ShoresTransportBlocks.state(code) + " at " + pos + ", not " + level.getBlockState(pos));
                        checked++;
                    }
                }
            }
            expect(checked > 5000, "The wreck should be large, not " + checked + " blocks");
            int[] cradle = wreck.cradle();
            expect(level.getBlockState(new BlockPos(cradle[0], cradle[1] - 1, cradle[2])).is(VoidHeartBlocks.ATELIER_PLATE), "The vault should be floored in plate");
            expect(level.getBlockState(new BlockPos(cradle[0], cradle[1], cradle[2])).is(AtelierContent.prop(AtelierProp.WEAPON_CRADLE_EMPTY)), "The cradle should stand in it");
            expect(level.getEntitiesOfClass(VoidMonster.class, new AABB(wreck.keel() - 40, 0, -260, wreck.keel() + 40, 320, -130)).isEmpty(),
                    "No creature of the void should stand round the wreck");
        });
    }

    /** From round and over it, first letting the land all round it be made and drawn. */
    private static void outside(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, ShoresTransport wreck)
    {
        int x = wreck.keel(), y = wreck.level();
        int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
        setView(context, VIEW_CHUNKS);
        stand(context, server, x, y + 30, -195);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        shot(context, server, "shores-transport-sea", x - 34, y + 16, -118, x, y + 5, -185);
        shot(context, server, "shores-transport-west", x - 58, y + 14, -215, x, y + 5, -188);
        shot(context, server, "shores-transport-east", x + 52, y + 18, -160, x, y + 5, -200);
        shot(context, server, "shores-transport-bow", x + 16, y + 13, -272, x, y + 7, -225);
        shot(context, server, "shores-transport-above", x - 1, y + 78, -192, x, y, -193);
        shot(context, server, "shores-transport-rim", x - 50, ShoresTerrain.surface(ShoresPlan.of(seedOf(server)), x - 50, -200) + 1 + EYE, -200, x, y + 9, -190);
        shot(context, server, "shores-transport-break", x - 16, y + EYE + 0.5, -188, x + 2, y + 4, -186);
        shot(context, server, "shores-transport-engine", x + 28, y + 7, -181, x + 20, y + 7, -173);
        shot(context, server, "shores-transport-torn-engine", x - 20, y + 5, -202, x - 29, y + 2, -212);
        shot(context, server, "shores-transport-airscrew-broken", x - 19, y + 8, -184, x - 15, y + 7, -177);
        setView(context, view);
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    private static void inside(ClientGameTestContext context, TestServerContext server, ShoresTransport wreck)
    {
        int x = wreck.keel(), y = wreck.level();
        server.runCommand("effect give @a minecraft:night_vision 1000 0 true");
        shot(context, server, "shores-transport-hold", x + 0.5, y + EYE, -191, x + 0.5, y + 1.5, -215);
        shot(context, server, "shores-transport-hold-back", x + 4, y + EYE, -216, x - 1, y + 1.5, -195);
        shot(context, server, "shores-transport-vault-door", x + 1, y + EYE, -183.5, x + 4, y + 1, -174);
        shot(context, server, "shores-transport-vault", x + 3.5, y + EYE + 0.4, -172.7, x + 3.5, y + 0.8, -168.5);
        shot(context, server, "shores-transport-boiler", x + 7, y + EYE + 1, -162.4, x + 3, y + 1, -158.5);
        shot(context, server, "shores-transport-crew", x + 0.5, y + 7.6, -194, x + 0.5, y + 7, -210);
        shot(context, server, "shores-transport-bridge", x + 0.5, y + 8, -227.5, x + 0.5, y + 7, -235);
        shot(context, server, "shores-transport-engineers", x + 3.5, y + 7.6, -176, x + 3.5, y + 7, -160);
        server.runCommand("effect clear @a minecraft:night_vision");
        shot(context, server, "shores-transport-hold-dark", x + 0.5, y + EYE, -191, x + 0.5, y + 1.5, -215);
        shot(context, server, "shores-transport-vault-dark", x + 2.5, y + EYE, -181.5, x + 3.5, y + 1, -170);
    }

    private static long seedOf(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
    }

    private static void checkWard(ClientGameTestContext context, TestServerContext server, ShoresTransport wreck)
    {
        int[] entrance = wreck.entrance();
        int outside = wreck.keel() - (int) ShoresTransport.WARD_RADIUS - 6;
        int far = outside - 8;
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 1000 4 true");
        stand(context, server, far, ShoresTerrain.surface(ShoresPlan.of(seedOf(server)), far, entrance[2]) + 1, entrance[2]);
        int id = server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var taken = Objects.requireNonNull(VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND));
            taken.snapTo(outside + 0.5, ShoresTerrain.surface(ShoresPlan.of(level.getSeed()), outside, entrance[2]) + 1, entrance[2] + 0.5, 0, 0);
            level.addFreshEntity(taken);
            expect(taken.canAttack(player(minecraft)), "Outside the wreck's reach a Taken should be able to attack a player");
            return taken.getId();
        });
        stand(context, server, entrance[0], entrance[1], entrance[2]);
        for (int tick = 0; tick < HUNT_TICKS; tick += 5)
        {
            server.runOnServer(minecraft ->
            {
                var taken = (Taken) Objects.requireNonNull(VoidShores.level(minecraft).getEntity(id));
                expect(!taken.canAttack(player(minecraft)), "Nothing of the void should strike at a player by the wreck");
                // Sent straight at them all the same, by its path and by its feet
                taken.getNavigation().moveTo(entrance[0] + 0.5, entrance[1], entrance[2] + 0.5, 1.4);
                taken.getMoveControl().setWantedPosition(entrance[0] + 0.5, entrance[1], entrance[2] + 0.5, 1.4);
                expect(!wreck.wards(taken.getX(), taken.getZ()), "A Taken came within the wreck's reach, to " + taken.position());
            });
            context.waitTicks(5);
        }
        double moved = server.computeOnServer(minecraft -> Objects.requireNonNull(VoidShores.level(minecraft).getEntity(id)).getX() - outside);
        expect(moved > 2, "The Taken should have come up to the edge of the wreck's reach, not moved " + moved);

        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var taken = (Taken) Objects.requireNonNull(level.getEntity(id));
            taken.snapTo(entrance[0] - 4.5, ShoresTerrain.surface(ShoresPlan.of(level.getSeed()), entrance[0] - 5, entrance[2]) + 1, entrance[2] + 0.5, 0, 0);
            expect(wreck.wards(taken.getX(), taken.getZ()), "The Taken should be set down within the wreck's reach");
        });
        waitFor(context, server, LEAVE_TICKS, "A Taken caught by the wreck should walk out of its reach", minecraft ->
        {
            var taken = Objects.requireNonNull(VoidShores.level(minecraft).getEntity(id));
            return !wreck.wards(taken.getX(), taken.getZ());
        });
        server.runOnServer(minecraft -> Objects.requireNonNull(VoidShores.level(minecraft).getEntity(id)).discard());
    }

    private static void checkVault(ClientGameTestContext context, TestServerContext server, ShoresTransport wreck)
    {
        String said = Component.translatable("voidheart.shores.transport.vault").getString();
        int[] before = wreck.beforeVault();
        int[] entrance = wreck.entrance();
        server.runCommand("effect clear @a");
        server.runCommand("gamemode creative @a");
        context.waitTicks(20);
        server.runCommand("execute as @a run voidheart shores transport vault");
        context.waitTicks(5);
        server.runOnServer(minecraft -> expectAt(minecraft, before, "before the vault"));
        waitForClient(context, 60, "Whoever comes up to the vault should be told what it held", minecraft -> told(minecraft, said) == 1);
        hideGui(context, false);
        context.waitTicks(10);
        context.takeScreenshot("shores-transport-vault-message");
        hideGui(context, true);
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(!player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS), "The vault should spare a player in creative"));

        // Said once each time they come up to it
        context.waitTicks(100);
        expect(context.computeOnClient(minecraft -> told(minecraft, said)) == 1, "The vault should fall silent for whoever stays by it");
        stand(context, server, entrance[0], entrance[1], entrance[2]);
        context.waitTicks(20);
        server.runCommand("gamemode survival @a");
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(!player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS), "The wreck should sicken nobody away from its vault"));
        stand(context, server, before[0], before[1], before[2]);
        waitForClient(context, 60, "Whoever comes back to the vault should be told again", minecraft -> told(minecraft, said) == 2);
        waitFor(context, server, 60, "The vault should sicken a player near it", minecraft -> player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS));
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        waitFor(context, server, 200, "The sickness should hurt", minecraft -> player(minecraft).getHealth() < health);
        stand(context, server, entrance[0], entrance[1], entrance[2]);
        waitFor(context, server, 200, "The sickness should pass away from the vault", minecraft -> !player(minecraft).hasEffect(VoidHeartEffects.VOID_SICKNESS));
    }

    private static long told(Minecraft minecraft, String said)
    {
        return ((ChatComponentAccessor) minecraft.gui.hud.getChat()).voidheart$allMessages().stream()
                .filter(message -> message.content().getString().equals(said)).count();
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, int x, int y, int z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + (x + 0.5) + " " + y + " " + (z + 0.5));
        context.waitTicks(5);
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, double x, double y, double z, double atX, double atY, double atZ)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(x, y - EYE, z, atX, atY, atZ));
        context.waitTicks(10);
        context.takeScreenshot(name);
    }
}
