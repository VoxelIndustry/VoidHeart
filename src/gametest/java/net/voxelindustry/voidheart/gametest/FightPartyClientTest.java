package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.sanctum.SanctumBalance;
import net.voxelindustry.voidheart.common.content.sanctum.VileFleshMass;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A boss stands up to the party fighting it. The player's own blow, through the real damage path, makes them its party of one; a second player joining
 * grows its health by half, keeping the share it had left; and once the fight goes quiet and it has healed, it stands up to one player again.
 */
public class FightPartyClientTest implements FabricClientGameTest
{
    private static final int  GROUND = -60;
    private static final UUID MATE   = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000a1");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            // Creative, so the mass never reaches for the player while the test works on it
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            server.runOnServer(minecraft -> spawn(minecraft, VoidHeartEntities.VILE_FLESH_MASS, 12.5, GROUND, 0.5));
            context.waitTicks(5);

            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                expect(mass.getMaxHealth() == (float) SanctumBalance.MASS_HEALTH, "A mass nobody fought should have its own health, has " + mass.getMaxHealth());
                var player = player(minecraft);
                mass.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 20);
                expect(mass.fightParty().participants().contains(player.getUUID()), "The player's blow should make them part of the fight");
                expect(mass.fightParty().size() == 1, "One player should be a party of one, is " + mass.fightParty().size());
                expect(mass.getMaxHealth() == (float) SanctumBalance.MASS_HEALTH, "A party of one should not change its health, has " + mass.getMaxHealth());
            });

            // A second player joins: half again its health, the same share of it left
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                float share = mass.getHealth() / mass.getMaxHealth();
                joinMate(minecraft, mass);
                double expected = SanctumBalance.MASS_HEALTH * FightParty.healthMultiplier(2, SanctumBalance.HEALTH_PER_MATE);
                expect(Math.abs(mass.getMaxHealth() - expected) < 1e-3, "Two players should give it " + expected + " health, has " + mass.getMaxHealth());
                float after = mass.getHealth() / mass.getMaxHealth();
                expect(Math.abs(after - share) < 1e-4, "It should keep the share of health it had left, had " + share + ", has " + after);
            });

            // The fight goes quiet and it heals: the next fight starts from one player
            server.runOnServer(minecraft -> mass(minecraft).setHealth(mass(minecraft).getMaxHealth()));
            context.waitTicks((int) FightParty.ENGAGE_WINDOW + 20);
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                expect(mass.fightParty().size() == 1 && mass.fightParty().participants().isEmpty(), "A quiet, healed mass should forget its party");
                expect(mass.getMaxHealth() == (float) SanctumBalance.MASS_HEALTH, "It should be back to its own health, has " + mass.getMaxHealth());
                expect(mass.getHealth() == mass.getMaxHealth(), "It should stay whole");
            });
        }
    }

    /** A mate who is never online: their blow is counted straight into the party, then the mass rescaled as a real one's would. */
    private static void joinMate(MinecraftServer minecraft, VileFleshMass mass)
    {
        if (mass.fightParty().engage(MATE, minecraft.overworld().getGameTime()))
            FightParties.rescale(mass);
    }

    private static VileFleshMass mass(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.VILE_FLESH_MASS);
    }
}
