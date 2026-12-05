package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.mausoleum.DullahanCrown;
import net.voxelindustry.voidheart.common.content.mausoleum.MausoleumBalance;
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
                expect(mass.fightParty().threat().threatOf(player.getUUID(), minecraft.overworld().getGameTime()) > 0, "The player's blow should count as threat");
            });
            // Survival for a moment, so the mass may go after the one who hurt it
            server.runCommand("gamemode survival @a");
            context.waitTicks(3);
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                expect(mass.getTarget() == player(minecraft), "The mass should go after the player who hurt it, goes after " + mass.getTarget());
                expect(player(minecraft).getUUID().equals(mass.fightParty().threat().current()), "Threat should hold the player as its target");
            });
            server.runCommand("gamemode creative @a");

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

            // Four players lift it past vanilla's 1024 cap on max health
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                long now = minecraft.overworld().getGameTime();
                for (int mate = 0; mate < 4; mate++)
                    mass.fightParty().engage(new UUID(0xA1A1L, mate), now);
                FightParties.rescale(mass);
                double expected = SanctumBalance.MASS_HEALTH * FightParty.healthMultiplier(4, SanctumBalance.HEALTH_PER_MATE);
                expect(expected > 1024 && Math.abs(mass.getMaxHealth() - expected) < 1e-3, "Four players should give it " + expected + " health, has " + mass.getMaxHealth());
            });

            // Awake, it heaves out a shoggoth for each player past the first, once; the one drawn for the earlier fight of two is cleared first
            server.runOnServer(minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).forEach(net.minecraft.world.entity.Entity::discard));
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            server.runCommand("gamemode creative @a");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                int shoggoths = minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).size();
                // The player may have been struck while it was awake, joining the four
                int party = mass(minecraft).fightParty().size();
                expect(party >= 4 && shoggoths == party - 1, "A party of " + party + " should draw " + (party - 1) + " shoggoths out of it, drew " + shoggoths + ": "
                        + minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).stream().map(o -> o.getHealth() + "/" + o.getMaxHealth() + " age " + o.tickCount).toList());
                minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).forEach(net.minecraft.world.entity.Entity::discard);
            });

            // A fight that went quiet while the mass skipped its ticks is closed by the next blow, before that blow counts
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                mass.setHealth(mass.getMaxHealth());
                mass.fightParty().reset();
                long longAgo = minecraft.overworld().getGameTime() - FightParty.ENGAGE_WINDOW - 1;
                mass.fightParty().engage(MATE, longAgo);
                mass.fightParty().engage(new UUID(0xA1A1L, 9), longAgo);
                FightParties.rescale(mass);
                var player = player(minecraft);
                mass.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 1);
                expect(mass.fightParty().size() == 1 && mass.fightParty().participants().equals(java.util.Set.of(player.getUUID())),
                        "A blow after a quiet, healed rest should start a new fight of one, has " + mass.fightParty().participants());
                expect(mass.getMaxHealth() == (float) SanctumBalance.MASS_HEALTH, "The new fight should face its own health, has " + mass.getMaxHealth());
            });

            // Against a party of three, each of the Dullahan's flames splits into two wisps, each twice as hard to put out
            server.runOnServer(minecraft -> spawn(minecraft, VoidHeartEntities.DULLAHAN, -12.5, GROUND, 0.5));
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var rider = first(minecraft, VoidHeartEntities.DULLAHAN);
                long now = minecraft.overworld().getGameTime();
                for (int mate = 0; mate < 3; mate++)
                    rider.fightParty().engage(new UUID(0xD1D1L, mate), now);
                rider.release(minecraft.overworld());
                var wisps = minecraft.overworld().getEntities(VoidHeartEntities.MALEFICENT_WISP, entity -> true);
                int expected = DullahanCrown.wispsPerFlame(3);
                expect(expected == 2 && wisps.size() == expected, "A flame should split into " + expected + " wisps against three, split into " + wisps.size());
                double health = MausoleumBalance.WISP_HEALTH * FightParty.healthMultiplier(3, MausoleumBalance.WISP_HEALTH_PER_MATE);
                for (var wisp : wisps)
                    expect(Math.abs(wisp.getMaxHealth() - health) < 1e-3 && wisp.getHealth() == wisp.getMaxHealth(), "A wisp should have " + health + " health, has " + wisp.getHealth() + "/" + wisp.getMaxHealth());
                expect(rider.wispsBurning(), "The rider should know its wisps burn");
                rider.putOutWisps(minecraft.overworld());
                rider.discard();
            });

            // A fight that ended as a blow landed, and two players joined before its next tick, still draws the new party its shoggoth
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).forEach(net.minecraft.world.entity.Entity::discard);
                // Counted for a fight of two that has gone quiet, the mass whole again
                mass.fightParty().reset();
                long longAgo = minecraft.overworld().getGameTime() - FightParty.ENGAGE_WINDOW - 1;
                mass.fightParty().engage(MATE, longAgo);
                mass.fightParty().engage(new UUID(0xA1A1L, 7), longAgo);
                setIntField(mass, VileFleshMass.class, "partyShoggoths", 1);
                setIntField(mass, VileFleshMass.class, "shoggothsFight", mass.fightParty().fight());
                FightParties.rescale(mass);
                mass.setHealth(mass.getMaxHealth());
                var player = player(minecraft);
                mass.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 1);
                joinMate(minecraft, mass);
                expect(mass.fightParty().size() == 2, "The new fight should be of two, is " + mass.fightParty().size());
            });
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            server.runCommand("gamemode creative @a");
            server.runOnServer(minecraft ->
            {
                int shoggoths = minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).size();
                int party = mass(minecraft).fightParty().size();
                expect(party >= 2 && shoggoths == party - 1, "A new fight of " + party + " should draw " + (party - 1) + " shoggoths, drew " + shoggoths);
                minecraft.overworld().getEntities(VoidHeartEntities.LESSER_SHOGGOTH, entity -> true).forEach(net.minecraft.world.entity.Entity::discard);
            });

            // A player whose only blow kills it still took part
            server.runOnServer(minecraft ->
            {
                var mass = mass(minecraft);
                mass.fightParty().reset();
                var player = player(minecraft);
                mass.setHealth(1);
                mass.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 50);
                expect(!mass.isAlive(), "The blow should kill it");
                expect(mass.fightParty().participants().contains(player.getUUID()), "The killing blow's player should be a participant");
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
