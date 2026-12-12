package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AcidGob;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.Indwelling;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingRules;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Indwelling: the Indwelling Ganglion takes its player into a horned, spitting creature of theirs only once they studied it. The view moves into the
 * creature, the movement keys drive it while their body stands still, the attack key bites, the hotbar's slots ram and spit, and sneaking lets go. A blow to
 * the body pulls them back, as does the creature straying past reach, and its death throws them back.
 */
public class IndwellingClientTest implements FabricClientGameTest
{
    private static final double X = 0.5, Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.INDWELLING_GANGLION)));

            server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh horns+spit");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var body = bodies(minecraft).getLast();
                body.setStaying(true);
                body.snapTo(X + 3, FLAT_FEET, Z, -90, 0);
            });
            context.waitTicks(10);

            untaughtIsRefused(context, server);
            server.runOnServer(minecraft -> knowledge(minecraft).grant(Indwelling.RESEARCH));
            drivesTheCreature(context, server);
            bitesRamsAndSpits(context, server);
            sneakingLetsGo(context, server);
            blowToTheBodyPullsBack(context, server);
            strayingPastReachPullsBack(context, server);
            deathThrowsBack(context, server);
        }
    }

    private static List<Abomination> bodies(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(80), Abomination::isAlive);
    }

    private static void take(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.interactOn(bodies(minecraft).getLast(), InteractionHand.MAIN_HAND, Vec3.ZERO);
        });
        waitForClient(context, 40, "Expected the view to move into the creature", minecraft -> minecraft.getCameraEntity() instanceof Abomination);
    }

    private static void untaughtIsRefused(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).interactOn(bodies(minecraft).getLast(), InteractionHand.MAIN_HAND, Vec3.ZERO));
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(!Indwelling.holding(player(minecraft)), "Expected the ganglion to refuse a player who never studied it"));
        expectClient(context, "Expected the view to stay in the body", minecraft -> minecraft.getCameraEntity() == minecraft.player);
    }

    private static void drivesTheCreature(ClientGameTestContext context, TestServerContext server)
    {
        take(context, server);
        Vec3 start = server.computeOnServer(minecraft -> bodies(minecraft).getLast().position());
        Vec3 feet = server.computeOnServer(minecraft -> player(minecraft).position());
        context.getInput().holdKeyFor(options -> options.keyUp, 30);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var moved = bodies(minecraft).getLast().position().subtract(start);
            expect(moved.x > 2, "Expected the forward key to drive the creature on, it moved " + moved);
            expect(player(minecraft).position().distanceTo(feet) < 0.1, "Expected the player's body to stand still, it moved to " + player(minecraft).position());
        });
        context.takeScreenshot("indwelling-view");
    }

    private static void bitesRamsAndSpits(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft).getLast();
            var pig = spawn(minecraft, EntityTypes.PIG, body.getX() + 1.6, FLAT_FEET, body.getZ());
            pig.setNoAi(true);
        });
        context.waitTicks(5);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var pig = first(minecraft, EntityTypes.PIG);
            expect(pig == null || pig.getHealth() < pig.getMaxHealth(), "Expected the attack key to bite the pig in front");
        });

        // The second slot rams, the third spits
        server.runCommand("kill @e[type=minecraft:pig]");
        context.waitTicks(5);
        Vec3 before = server.computeOnServer(minecraft -> bodies(minecraft).getLast().position());
        context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
        rightClick(context);
        server.runOnServer(minecraft -> expect(bodies(minecraft).getLast().isRamming(), "Expected the ram slot to set the creature running"));
        context.waitTicks(IndwellingRules.RAM_RUN + 5);
        server.runOnServer(minecraft ->
        {
            double run = bodies(minecraft).getLast().position().distanceTo(before);
            expect(run > 3, "Expected the ram to carry the creature on, it ran " + run);
        });
        context.getInput().pressKey(options -> options.keyHotbarSlots[2]);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        server.runOnServer(minecraft -> expect(!player(minecraft).level().getEntitiesOfClass(AcidGob.class, player(minecraft).getBoundingBox().inflate(64)).isEmpty(),
                "Expected the spit slot to spit a gob"));
        context.takeScreenshot("indwelling-hotbar");
        context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
    }

    private static void sneakingLetsGo(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().holdKeyFor(options -> options.keyShift, 3);
        waitForClient(context, 40, "Expected sneaking to bring the view back to the body", minecraft -> minecraft.getCameraEntity() == minecraft.player);
        server.runOnServer(minecraft ->
        {
            expect(!Indwelling.holding(player(minecraft)), "Expected sneaking to let go");
            expect(bodies(minecraft).getLast().indweller() == null, "Expected the creature free again");
        });
        context.waitTicks(10);
    }

    private static void blowToTheBodyPullsBack(ClientGameTestContext context, TestServerContext server)
    {
        take(context, server);
        server.runOnServer(minecraft -> player(minecraft).hurtServer(player(minecraft).level(), player(minecraft).damageSources().generic(), 1));
        waitForClient(context, 40, "Expected a blow to the body to pull the view back", minecraft -> minecraft.getCameraEntity() == minecraft.player);
        server.runOnServer(minecraft -> heal(minecraft));
        context.waitTicks(10);
    }

    private static void strayingPastReachPullsBack(ClientGameTestContext context, TestServerContext server)
    {
        take(context, server);
        server.runOnServer(minecraft -> bodies(minecraft).getLast().snapTo(X + IndwellingRules.REACH + 6, FLAT_FEET, Z, -90, 0));
        waitForClient(context, 40, "Expected straying past reach to pull the view back", minecraft -> minecraft.getCameraEntity() == minecraft.player);
        server.runOnServer(minecraft -> bodies(minecraft).getLast().snapTo(X + 3, FLAT_FEET, Z, -90, 0));
        context.waitTicks(20);
    }

    private static void deathThrowsBack(ClientGameTestContext context, TestServerContext server)
    {
        take(context, server);
        server.runOnServer(minecraft -> bodies(minecraft).getLast().kill(player(minecraft).level()));
        waitForClient(context, 40, "Expected the creature's death to throw the view back", minecraft -> minecraft.getCameraEntity() == minecraft.player);
        server.runOnServer(minecraft ->
        {
            expect(!Indwelling.holding(player(minecraft)), "Expected the hold ended with the creature");
            expect(player(minecraft).isAlive(), "Expected the player unharmed by the creature's death");
        });
        context.takeScreenshot("indwelling-thrown-back");
    }
}
