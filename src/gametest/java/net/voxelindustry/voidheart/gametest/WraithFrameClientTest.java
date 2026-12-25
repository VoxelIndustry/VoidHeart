package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.abomination.WraithVeilClient;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.wraith.PalatineGlimpse;
import net.voxelindustry.voidheart.common.content.abomination.wraith.WraithPhase;
import net.voxelindustry.voidheart.common.content.abomination.wraith.WraithRules;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Wraith frames. A blow goes through a Wraith body, and an arrow too, but not another until it has rested. It goes after a foe shut in a box through
 * the wall by a stain, never through bedrock nor onto salt, and halfway through is saved with where it was to come out. Ridden, sprinted against a wall it
 * carries its rider through under a veil of ink, unhurt, then rests before the next, and refuses one too thick; its way out shut meanwhile, it goes back, and
 * shut in on both sides it comes out where there is room. Holding one of the palatine halls' creatures in sight teaches its blueprint, but not in two halves.
 */
public class WraithFrameClientTest implements FabricClientGameTest
{
    private static final double SLIP_X  = 40.5;
    private static final double CROSS_X = 80.5;
    private static final double RIDE_X  = 140.5;
    private static final double SHUT_X  = 170.5;
    private static final double LOOKS_X = 200.5;
    private static final int    G       = FLAT_FEET;
    /** Long enough for one check of what is in sight, two at most, and never three. */
    private static final int    GLIMPSE = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                looks(context, server);
                slipping(context, server);
                arrows(context, server);
                crossing(context, server);
                barred(context, server);
                bursting(context, server);
                shutIn(context, server, false);
                shutIn(context, server, true);
                sighting(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                restoreClient(context, server, saved);
            }
        }
    }

    // Looks -----------------------------------------------------------------------------------------------------------

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        var designs = List.of("small wraith", "medium wraith", "medium wraith horns+feeding_mouth+spines", "large wraith saddle_back mount", "large wraith wings+eyes");
        for (int i = 0; i < designs.size(); i++)
        {
            var design = designs.get(i);
            place(context, server, design, size(design), LOOKS_X, G, 0.5);
            double off = size(design) == FrameSize.LARGE ? 3 : size(design) == FrameSize.MEDIUM ? 1.9 : 1.1;
            double high = size(design) == FrameSize.LARGE ? 1.4 : size(design) == FrameSize.MEDIUM ? 0.8 : 0.4;
            aimFrom(context, server, LOOKS_X + off * 0.75, G, 0.5 + off * 0.75, LOOKS_X, G + high, 0.5, 5);
            context.takeScreenshot("wraith-looks-" + i);
        }
        place(context, server, "medium flesh", FrameSize.MEDIUM, LOOKS_X, G, 0.5);
        aimFrom(context, server, LOOKS_X + 1.4, G, 1.9, LOOKS_X, G + 0.8, 0.5, 5);
        context.takeScreenshot("wraith-looks-flesh-beside");
        server.runCommand("time set midnight");
        place(context, server, "medium wraith", FrameSize.MEDIUM, LOOKS_X, G, 0.5);
        aimFrom(context, server, LOOKS_X + 1.4, G, 1.9, LOOKS_X, G + 0.8, 0.5, 5);
        context.takeScreenshot("wraith-looks-night");
        server.runCommand("time set noon");
        // Torn by what it has been through
        server.runOnServer(minecraft -> body(minecraft, FrameSize.MEDIUM).setHealth(body(minecraft, FrameSize.MEDIUM).getMaxHealth() * 0.1F));
        context.waitTicks(5);
        context.takeScreenshot("wraith-looks-wounded");
    }

    private static FrameSize size(String design)
    {
        return FrameSize.valueOf(design.split(" ")[0].toUpperCase(java.util.Locale.ROOT));
    }

    // Slipping --------------------------------------------------------------------------------------------------------

    private static void slipping(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "medium wraith", FrameSize.MEDIUM, SLIP_X, G, 0.5);
        aimFrom(context, server, SLIP_X + 1.6, G, 2.1, SLIP_X, G + 0.8, 0.5, 5);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            float whole = body.getHealth();
            var blow = body.damageSources().mobAttack(spawn(minecraft, EntityTypes.HUSK, SLIP_X, G, 20));
            expect(!body.hurtServer(minecraft.overworld(), blow, 6), "Expected the first blow to go through it");
            expect(body.phase() == WraithPhase.SLIPPING && body.getHealth() == whole, "Expected it out of phase and whole, " + body.phase() + " at " + body.getHealth());
            expect(!body.hurtServer(minecraft.overworld(), blow, 6) && body.getHealth() == whole, "Expected nothing to reach it out of phase");
        });
        context.waitTicks(5);
        expectClient(context, "Expected it faded on the client", minecraft -> clientBody(minecraft, FrameSize.MEDIUM).wraith().presence(1) < 0.5F);
        context.takeScreenshot("wraith-slipping");
        waitFor(context, server, WraithRules.SLIP_TICKS + 5, "Expected it back in phase", minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.SOLID);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            float whole = body.getHealth();
            var blow = body.damageSources().mobAttack(first(minecraft, EntityTypes.HUSK));
            expect(body.hurtServer(minecraft.overworld(), blow, 6) && body.getHealth() < whole, "Expected the next blow to land while it rests");
        });
        context.waitTicks(WraithRules.SLIP_COOLDOWN + 5);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            float left = body.getHealth();
            expect(!body.hurtServer(minecraft.overworld(), body.damageSources().mobAttack(first(minecraft, EntityTypes.HUSK)), 6) && body.getHealth() >= left,
                    "Expected a blow to go through it again once rested");
        });
        server.runCommand("kill @e[type=husk]");
    }

    private static void arrows(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, "medium wraith", FrameSize.MEDIUM, SLIP_X, G, 0.5);
        server.runOnServer(minecraft ->
        {
            var arrow = new Arrow(EntityTypes.ARROW, minecraft.overworld());
            arrow.setPos(SLIP_X + 5, G + 0.8, 0.5);
            arrow.setDeltaMovement(-1.5, 0.1, 0);
            minecraft.overworld().addFreshEntity(arrow);
        });
        waitFor(context, server, 40, () -> "Expected the arrow to go on through it, at "
                                           + server.computeOnServer(minecraft -> String.valueOf(first(minecraft, EntityTypes.ARROW).position())),
                minecraft -> first(minecraft, EntityTypes.ARROW).getX() < SLIP_X - 1.5);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(body.getHealth() == body.getMaxHealth(), "Expected the arrow to leave it whole");
        });
        server.runCommand("kill @e[type=arrow]");
    }

    // Crossing --------------------------------------------------------------------------------------------------------

    /** A closed box with a husk in it that can't move, and a Wraith body a few blocks off set on it. */
    private static void boxed(ClientGameTestContext context, TestServerContext server, String wall, String floor)
    {
        server.runCommand("kill @e[type=husk]");
        int x = (int) CROSS_X;
        server.runCommand("fill " + (x - 3) + " " + (G - 1) + " -3 " + (x + 3) + " " + (G + 4) + " 3 " + wall + " hollow");
        server.runCommand("fill " + (x - 2) + " " + (G - 1) + " -2 " + (x + 2) + " " + (G - 1) + " 2 " + floor);
        server.runCommand("setblock " + x + " " + (G + 3) + " 0 minecraft:lantern[hanging=true]");
        place(context, server, "medium wraith", FrameSize.MEDIUM, CROSS_X - 7, G, 0.5);
        server.runOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, CROSS_X + 1, G, 0.5);
            husk.setNoAi(true);
            var body = body(minecraft, FrameSize.MEDIUM);
            body.setStaying(false);
            body.setTarget(husk);
        });
    }

    private static boolean inBox(Vec3 at)
    {
        return Math.abs(at.x - CROSS_X) < 2.6 && Math.abs(at.z - 0.5) < 2.6 && at.y >= G - 0.1;
    }

    private static void crossing(ClientGameTestContext context, TestServerContext server)
    {
        boxed(context, server, "minecraft:stone_bricks", "minecraft:stone_bricks");
        server.runOnServer(minecraft -> player(minecraft).getAbilities().flying = true);
        aimFrom(context, server, CROSS_X + 1.5, G, 2.2, CROSS_X - 3, G + 1, 0.2, 2);
        waitFor(context, server, 200, () -> "Expected it to go into the wall after a foe out of its sight, at " + where(server),
                minecraft ->
                {
                    var body = body(minecraft, FrameSize.MEDIUM);
                    if (body.getTarget() == null)
                        body.setTarget(first(minecraft, EntityTypes.HUSK));
                    return body.phase() == WraithPhase.CROSSING;
                });
        context.waitTicks(WraithRules.STAIN_TICKS - 8);
        context.takeScreenshot("wraith-crossing-stain");
        // Saved here and read back, it stands where it was to come out
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            var level = minecraft.overworld();
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, body.registryAccess());
            body.saveWithoutId(output);
            var copy = Abomination.typeOf(FrameSize.MEDIUM).create(level, EntitySpawnReason.LOAD);
            copy.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
            // Saved again before it ever ticked, as in a chunk that loads and goes, it still knows the way
            var again = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, body.registryAccess());
            copy.saveWithoutId(again);
            copy = Abomination.typeOf(FrameSize.MEDIUM).create(level, EntitySpawnReason.LOAD);
            copy.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), again.buildResult()));
            expect(!level.noBlockCollision(copy, copy.getBoundingBox().deflate(0.01)), "Expected it saved in the wall, at " + copy.position());
            copy.wraith().tick(level);
            expect(inBox(copy.position()), "Expected it read back beyond the wall, at " + copy.position());
        });
        context.waitTicks(12);
        context.takeScreenshot("wraith-crossing-emerge");
        waitFor(context, server, 40, () -> "Expected it out in the box, at " + where(server), minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.SOLID);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(inBox(body.position()), "Expected it inside the box, at " + body.position());
            expect(body.getHealth() == body.getMaxHealth(), "Expected the stone not to have hurt it, health " + body.getHealth());
        });
        waitFor(context, server, 200, "Expected it to strike the husk it came for", minecraft ->
        {
            var husk = first(minecraft, EntityTypes.HUSK);
            return husk == null || husk.getHealth() < husk.getMaxHealth();
        });
    }

    private static void barred(ClientGameTestContext context, TestServerContext server)
    {
        for (var walls : List.of("minecraft:bedrock", "minecraft:stone_bricks"))
        {
            boxed(context, server, walls, "minecraft:stone_bricks");
            // Bricks it could go through, but salt strewn all over the floor behind them
            if (walls.endsWith("bricks"))
                server.runCommand("fill " + ((int) CROSS_X - 2) + " " + G + " -2 " + ((int) CROSS_X + 2) + " " + G + " 2 voidheart:salt_ward");
            for (int i = 0; i < 16; i++)
            {
                context.waitTicks(10);
                server.runOnServer(minecraft ->
                {
                    var body = body(minecraft, FrameSize.MEDIUM);
                    if (body.getTarget() == null)
                        body.setTarget(first(minecraft, EntityTypes.HUSK));
                    expect(body.phase() != WraithPhase.CROSSING, "Expected " + walls + " to keep it out");
                });
            }
        }
        server.runCommand("kill @e[type=husk]");
    }

    // Bursting --------------------------------------------------------------------------------------------------------

    private static void bursting(ClientGameTestContext context, TestServerContext server)
    {
        int x = (int) RIDE_X;
        server.runCommand("fill " + (x - 6) + " " + G + " 8 " + (x + 6) + " " + (G + 6) + " 14 minecraft:stone_bricks");
        server.runCommand("fill " + (x - 6) + " " + G + " 20 " + (x + 6) + " " + (G + 6) + " 36 minecraft:stone_bricks");
        place(context, server, "medium wraith saddle_back mount", FrameSize.MEDIUM, RIDE_X, G, 2.5);
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            expect(player(minecraft).startRiding(body(minecraft, FrameSize.MEDIUM)), "Expected the player seated on it");
        });
        context.waitTicks(3);
        look(context, 0, 0);
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 80, () -> "Expected a sprint against the wall to take them in, at " + where(server) + ", sprinting "
                                           + server.computeOnServer(minecraft -> player(minecraft).isSprinting()),
                minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.CROSSING);
        waitForClient(context, 10, "Expected ink over the rider's view", minecraft -> WraithVeilClient.behind() != null);
        waitForClient(context, 8, "Expected the ink wholly closed", minecraft -> WraithVeilClient.covered() >= 1);
        context.takeScreenshot("wraith-burst-veil-hidden");
        hideGui(context, false);
        context.takeScreenshot("wraith-burst-veil");
        hideGui(context, true);
        server.runOnServer(minecraft -> expect(player(minecraft).getVehicle() == body(minecraft, FrameSize.MEDIUM), "Expected the rider still seated in the stone"));
        waitFor(context, server, 60, () -> "Expected them out beyond the wall, at " + where(server),
                minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.SOLID && body(minecraft, FrameSize.MEDIUM).getZ() > 15);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(player.getVehicle() == body && body.getZ() > 15 && body.getZ() < 19.5, "Expected the rider carried beyond, at " + body.position());
            expect(player.getHealth() == player.getMaxHealth(), "Expected the rider unhurt, health " + player.getHealth());
        });
        expectClient(context, "Expected the client to have it where the server does", minecraft -> clientBody(minecraft, FrameSize.MEDIUM).getZ() > 14.9);
        context.takeScreenshot("wraith-burst-beyond");

        // The next is too thick, and first it rests
        context.getInput().holdKey(options -> options.keyUp);
        for (int i = 0; i < (WraithRules.BURST_COOLDOWN + 60) / 10; i++)
        {
            context.waitTicks(10);
            server.runOnServer(minecraft -> expect(body(minecraft, FrameSize.MEDIUM).phase() != WraithPhase.CROSSING, "Expected a wall too thick refused"));
        }
        context.getInput().releaseKey(options -> options.keyUp);

        // Back the way they came, leaving it on the way sets its rider down beyond the wall
        look(context, 180, 0);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 200, () -> "Expected it to go back in, at " + where(server), minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.CROSSING);
        // Seen from behind, the camera has no room in the stone but where the rider's eyes are, so the ink closes there too
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        waitForClient(context, 8, "Expected the ink closed again", minecraft -> WraithVeilClient.covered() >= 1);
        context.takeScreenshot("wraith-burst-veil-behind");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.stopRiding();
            expect(player.getZ() < 8 && player.level().noBlockCollision(player, player.getBoundingBox().deflate(0.01)),
                    "Expected the rider set down clear of the wall, at " + player.position());
        });
        context.waitTicks(20);
        server.runCommand("gamemode creative @a");
    }

    /** Blocks set where it was to come out while it is in the wall, and where it went in too when {@code both}. */
    private static void shutIn(ClientGameTestContext context, TestServerContext server, boolean both)
    {
        int x = (int) SHUT_X;
        server.runCommand("fill " + (x - 6) + " " + G + " 0 " + (x + 6) + " " + (G + 6) + " 20 minecraft:air");
        server.runCommand("fill " + (x - 6) + " " + G + " 8 " + (x + 6) + " " + (G + 3) + " 12 minecraft:stone_bricks");
        place(context, server, "medium wraith saddle_back mount", FrameSize.MEDIUM, SHUT_X, G, 5.5);
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            expect(player(minecraft).startRiding(body(minecraft, FrameSize.MEDIUM)), "Expected the player seated on it");
        });
        context.waitTicks(3);
        look(context, 0, 0);
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 80, () -> "Expected them taken into the wall, at " + where(server), minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.CROSSING);
        server.runCommand("fill " + (x - 6) + " " + G + " 13 " + (x + 6) + " " + (G + 3) + " 18 minecraft:stone_bricks");
        if (both)
            server.runCommand("fill " + (x - 6) + " " + G + " 2 " + (x + 6) + " " + (G + 3) + " 7 minecraft:stone_bricks");
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        waitFor(context, server, 80, () -> "Expected it out of the stone, at " + where(server), minecraft -> body(minecraft, FrameSize.MEDIUM).phase() == WraithPhase.SOLID);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = body(minecraft, FrameSize.MEDIUM);
            expect(player.getVehicle() == body, "Expected the rider still seated");
            expect(body.level().noBlockCollision(body, body.getBoundingBox().deflate(0.01)), "Expected it clear of the stone, at " + body.position());
            expect(both || body.getZ() < 8, "Expected it back where it went in, at " + body.position());
        });
        context.waitTicks(15);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.level().noBlockCollision(player, player.getBoundingBox().deflate(0.01)), "Expected its rider clear of the stone, at " + player.position());
            expect(player.getHealth() == player.getMaxHealth(), "Expected the rider unhurt, health " + player.getHealth());
            player.stopRiding();
        });
        server.runCommand("gamemode creative @a");
    }

    // The sighting ----------------------------------------------------------------------------------------------------

    private static void sighting(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart palatine keeper footman");
        waitFor(context, server, 2400, "Expected a company of Footmen near", minecraft -> player(minecraft).level() == VoidPalatine.level(minecraft)
                && !VoidPalatine.level(minecraft).getEntities(FootmanContent.FOOTMAN, footman -> footman.distanceTo(player(minecraft)) < 32).isEmpty());
        // Eyes on the ground, it learns nothing
        look(context, 0, 90);
        context.waitTicks(5);
        server.runOnServer(minecraft -> knowledge(minecraft).forgetBlueprint(Blueprints.WRAITH_FRAME));
        context.waitTicks(PalatineGlimpse.LOOK_TICKS + 15);
        server.runOnServer(minecraft -> expect(!knowledge(minecraft).knowsBlueprint(Blueprints.WRAITH_FRAME), "Expected nothing learned from the floor"));
        // Seen a moment, then a moment again after a while out of the halls, which is no steady look
        lookAtFootman(context, server);
        context.waitTicks(GLIMPSE);
        server.runOnServer(minecraft ->
        {
            expect(PalatineGlimpse.sees(player(minecraft)), "Expected the Footman in sight");
            expect(!knowledge(minecraft).knowsBlueprint(Blueprints.WRAITH_FRAME), "Expected a moment's sight to teach nothing yet");
        });
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var turned = server.computeOnServer(minecraft -> player(minecraft).getRotationVector());
        server.runOnServer(minecraft -> player(minecraft).teleportTo(minecraft.overworld(), 0.5, G, 0.5, java.util.Set.of(), 0, 90, true));
        context.waitTicks(10);
        server.runOnServer(minecraft -> player(minecraft).teleportTo(VoidPalatine.level(minecraft), stood.x, stood.y, stood.z, java.util.Set.of(), turned.y, turned.x, true));
        context.waitTicks(GLIMPSE);
        server.runOnServer(minecraft ->
        {
            expect(PalatineGlimpse.sees(player(minecraft)), "Expected the Footman in sight again");
            expect(!knowledge(minecraft).knowsBlueprint(Blueprints.WRAITH_FRAME), "Expected two short looks not to add up");
        });
        lookAtFootman(context, server);
        waitFor(context, server, PalatineGlimpse.LOOK_TICKS + 20, "Expected sight of a Footman to teach the blueprint",
                minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.WRAITH_FRAME));
        hideGui(context, false);
        context.waitTicks(5);
        expect(!overlay(context).isEmpty(), "Expected the sighting told over the hotbar");
        context.takeScreenshot("wraith-sighting");
        hideGui(context, true);
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }

    private static void lookAtFootman(ClientGameTestContext context, TestServerContext server)
    {
        var eyes = server.computeOnServer(minecraft -> player(minecraft).getEyePosition());
        var mask = server.computeOnServer(minecraft -> VoidPalatine.level(minecraft).getEntities(FootmanContent.FOOTMAN, footman -> player(minecraft).hasLineOfSight(footman)).stream()
                .min(java.util.Comparator.comparingDouble(footman -> footman.distanceToSqr(player(minecraft)))).orElseThrow().getEyePosition());
        var way = mask.subtract(eyes);
        look(context, (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    // Kit -------------------------------------------------------------------------------------------------------------

    private static void place(ClientGameTestContext context, TestServerContext server, String design, FrameSize size, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.stopRiding();
            for (var one : FrameSize.values())
                for (var old : minecraft.overworld().getEntities(Abomination.typeOf(one), Abomination::isAlive))
                    old.discard();
        });
        tp(server, x, y, z + 4);
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + design);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            body.setStaying(true);
            body.teleportTo(x, y, z);
            body.setYRot(0);
            body.setYHeadRot(0);
            body.setYBodyRot(0);
        });
        waitForClient(context, 40, "Expected the client to see the " + size + " body where it was set",
                minecraft -> clientBody(minecraft, size) != null && clientBody(minecraft, size).position().distanceTo(new Vec3(x, y, z)) < 0.6);
    }

    private static String where(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var body = body(minecraft, FrameSize.MEDIUM);
            return body.position() + " " + body.phase() + " after " + body.getTarget();
        });
    }

    private static Abomination body(MinecraftServer minecraft, FrameSize size)
    {
        return minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive).getFirst();
    }

    private static Abomination clientBody(Minecraft minecraft, FrameSize size)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Abomination body && body.design().size() == size && body.isAlive())
                return body;
        return null;
    }

    private static void look(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
            minecraft.player.yRotO = yaw;
            minecraft.player.xRotO = pitch;
        });
    }
}
