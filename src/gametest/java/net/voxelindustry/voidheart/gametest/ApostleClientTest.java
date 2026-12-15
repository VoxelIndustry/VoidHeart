package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.keep.HallFoldRender;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlocks;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTearTile;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.Apostle;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.HallUnmaking;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.ClientSettings;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.restoreClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.spawn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.tp;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A keep's Apostle on a flat world. The keep risen to its City stage, its top hall holds the court's screens; a survival player coming into it brings the
 * Apostle. Its false court sets doubles of it and false Fallen round the hall that this client alone sees, each double turning another face and striking
 * at a quarter of its blow, and a blow on one takes it apart, the real one unhurt. Parts of the hall turn about their hinges, drawn turning on the
 * client, a slab leaving a pit, and fold back. Its sermon drives the Fallen near it, and one that fell near it climbs back out of the floor unsaved.
 * Slain, its fighter discovers it and the next waits; a keep closed with its court and hall turned crumbles the court and puts the hall back. Captures
 * the hall, the Apostle's faces, its court, a struck double, the hall turning and turned, a driven Fallen and one rising, half out. Run it alone with
 * -PgameTest=Apostle; the captures are apostle-*.png.
 */
public class ApostleClientTest implements FabricClientGameTest
{
    private static final int        REACH     = 72;
    private static final Identifier DISCOVERY = Identifier.fromNamespaceAndPath(MODID, "apostle");
    // The units HallUnmaking lays, in its order: the floor slabs, then the screens, then the flights
    private static final int        SLAB      = 0;
    private static final int        SCREEN    = 5;
    private static final int        FLIGHT    = 10;
    private static final int        FOLD_ALL  = ApostleBalance.FOLD_DUST + ApostleBalance.FOLD_TURN;
    private static final int        FRAMINGS  = 16;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("voidheart invasion breaking off");
                server.runOnServer(ApostleClientTest::clearTaint);
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var node = nearestNode(server);
                server.runCommand("forceload add " + (node.x() - REACH) + " " + (node.z() - REACH) + " " + (node.x() + REACH) + " " + (node.z() + REACH));
                String at = at(node);
                server.runCommand(at);
                server.runCommand(at + " stage city");
                server.runCommand(at + " rise all");
                server.runCommand("effect give @a minecraft:resistance 100000 4 true");
                server.runCommand("effect give @a minecraft:saturation 100000 0 true");

                var keep = keep(server, node);
                var tear = KeepHolding.tearPos(keep);
                waitFor(context, server, 200, "The keep's tear should hang in its top chamber",
                        minecraft -> minecraft.overworld().getBlockEntity(tear) instanceof KeepTearTile);
                expect(server.computeOnServer(minecraft -> KeepApostles.courtRisen(live(minecraft, node))), "The court's screens should rise with the City");

                server.runCommand("gamemode creative @a");
                server.runCommand("kill @e[type=!player]");
                corner(context, server, keep, 3);
                world.getConnection().waitForChunksRender();
                context.takeScreenshot("apostle-hall");

                var apostle = manifests(context, server, world, node, keep);
                court(context, server, node, keep, apostle);
                unmaking(context, server, world, node, keep);
                fervour(context, server, node, keep);
                falls(context, server, node, keep);
                closes(context, server, node, keep);

                server.runCommand("gamemode creative @a");
                server.runCommand("forceload remove all");
                server.runOnServer(ApostleClientTest::clearTaint);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A survival player in the top hall brings the Apostle, at the spot farthest from them; seen close, its crown of faces. */
    private static Apostle manifests(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach keep)
    {
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        waitFor(context, server, 100, "The Apostle should manifest with a survival player in its hall",
                minecraft -> KeepApostles.apostleOf(minecraft.overworld(), live(minecraft, node)) != null);
        var apostle = server.computeOnServer(minecraft -> KeepApostles.apostleOf(minecraft.overworld(), live(minecraft, node)));
        expect(server.computeOnServer(minecraft -> KeepApostles.inHall(live(minecraft, node), apostle.position())), "The Apostle should stand in its hall");
        waitForClient(context, 40, "The client should see the Apostle", minecraft -> minecraft.level.getEntity(apostle.getId()) instanceof Apostle);

        server.runCommand("gamemode creative @a");
        faceOf(context, server, apostle.getUUID(), 3.2);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("apostle-face");
        context.waitTicks(ApostleBalance.FACE_TURN_MAX + 20);
        faceOf(context, server, apostle.getUUID(), 3.2);
        context.takeScreenshot("apostle-face-turned");
        return apostle;
    }

    /**
     * Its false court: doubles turning other faces and false Fallen, seen by this client, striking a quarter as hard; a blow on a double takes it apart
     * and leaves the real one whole.
     */
    private static void court(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach keep, Apostle apostle)
    {
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        server.runCommand(at(node) + " apostle court");
        int expected = ApostleBalance.DOUBLES + ApostleBalance.FALSE_FALLEN;
        expect(server.computeOnServer(minecraft -> KeepApostles.illusions(live(minecraft, node))) == expected, "The court should cast " + expected + " illusions");
        server.runOnServer(minecraft ->
        {
            var real = KeepApostles.apostleOf(minecraft.overworld(), live(minecraft, node));
            for (var double_ : doubles(minecraft, keep))
            {
                expect(double_.face() != real.face(), "A double should turn a face other than the real one's");
                expect(double_.getAttributeValue(Attributes.ATTACK_DAMAGE) < real.getAttributeValue(Attributes.ATTACK_DAMAGE) * ApostleBalance.ILLUSION_HURTS + 0.01,
                        "A double should strike at a quarter of the real one's blow");
                expect(player(minecraft).getUUID().equals(double_.seer()), "A double should be seen by the player it was cast for");
            }
        });
        waitForClient(context, 40, "The client should see the real Apostle and its doubles",
                minecraft -> minecraft.level.getEntitiesOfClass(Apostle.class, hallBox(keep)).size() >= 1 + ApostleBalance.DOUBLES);
        server.runCommand("gamemode creative @a");
        corner(context, server, keep, 3);
        context.takeScreenshot("apostle-court");

        var struck = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var real = KeepApostles.apostleOf(level, live(minecraft, node));
            float health = real.getHealth();
            var double_ = doubles(minecraft, keep).getFirst();
            double_.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 6);
            expect(double_.isUnmade(), "A blow on a double should take it apart");
            expect(real.getHealth() == health, "A blow on a double should leave the real one whole");
            return double_.getUUID();
        });
        faceOf(context, server, struck, 4, 1);
        context.waitTicks(3);
        context.takeScreenshot("apostle-double-struck");
        waitFor(context, server, ApostleBalance.ILLUSION_UNMAKING + 20, "A struck double should be gone once it has come apart",
                minecraft -> minecraft.overworld().getEntity(struck) == null);
    }

    /** Parts of the hall turn about their hinges, drawn turning, a slab leaving a pit, a screen and a flight swung round, and all fold back. */
    private static void unmaking(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, KeepBreach keep)
    {
        server.runCommand("gamemode creative @a");
        var hall = HallUnmaking.of(KeepPlan.of(keep.seed()));
        var slab = hall.units().get(SLAB);
        server.runCommand(at(node) + " apostle unmake " + SLAB);
        context.waitTicks(ApostleBalance.FOLD_DUST / 2);
        expectStands(server, keep, slab, false, "The slab should stand while dust sifts over it");
        context.waitTicks(ApostleBalance.FOLD_DUST / 2 + ApostleBalance.FOLD_TURN / 2);
        waitForClient(context, 5, "The client should draw the slab turning", minecraft -> HallFoldRender.foldingCount() > 0);
        aimAt(context, server, keep, slab);
        context.takeScreenshot("apostle-unmaking-turning");
        waitFor(context, server, FOLD_ALL, "The slab should land turned", minecraft -> stands(minecraft, keep, slab, true));
        context.waitTicks(10);
        aimAt(context, server, keep, slab);
        context.takeScreenshot("apostle-unmaking-pit");

        server.runCommand(at(node) + " apostle unmake " + SCREEN);
        server.runCommand(at(node) + " apostle unmake " + FLIGHT);
        var screen = hall.units().get(SCREEN);
        var flight = hall.units().get(FLIGHT);
        waitFor(context, server, FOLD_ALL + 20, "The screen and the flight should land turned",
                minecraft -> stands(minecraft, keep, screen, true) && stands(minecraft, keep, flight, true));
        context.waitTicks(10);
        corner(context, server, keep, 3);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("apostle-unmaking-turned");
        aimAt(context, server, keep, flight);
        context.takeScreenshot("apostle-unmaking-flight");

        server.runCommand(at(node) + " apostle foldback");
        waitFor(context, server, FOLD_ALL + 20, "The hall should fold back", minecraft -> KeepApostles.busy(live(minecraft, node)) == 0);
        expectStands(server, keep, slab, false, "The slab should stand back in the floor");
        expectStands(server, keep, screen, false, "The screen should stand back in place");
        expectStands(server, keep, flight, false, "The flight should stand back in place");
    }

    /** Its sermon drives a Fallen near it, and a Fallen that fell near it is raised out of the floor, unsaved. */
    private static void fervour(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach keep)
    {
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        // At the hall's edge, clear of every unit, held still and facing the corner, so its helm can be seen
        var edge = edgeOf(keep);
        var corner = cornerOf(keep);
        var guard = server.computeOnServer(minecraft ->
        {
            var troop = spawn(minecraft, VoidHeartEntities.FALLEN_GUARD, edge.x, edge.y, edge.z);
            troop.setNoAi(true);
            float yaw = (float) Math.toDegrees(Math.atan2(-(corner.x - edge.x), corner.z - edge.z));
            troop.snapTo(edge.x, edge.y, edge.z, yaw, 0);
            troop.setYHeadRot(yaw);
            troop.setYBodyRot(yaw);
            return troop.getUUID();
        });
        context.waitTicks(5);
        server.runCommand(at(node) + " apostle fervour");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(guard) instanceof KeepTroop troop && troop.isFervent()),
                "The sermon should drive the Fallen near the Apostle");
        waitForClient(context, 20, "The client should see the Fallen driven",
                minecraft -> minecraft.level.getEntitiesOfClass(KeepTroop.class, hallBox(keep), troop -> troop.getUUID().equals(guard) && troop.isFervent()).size() == 1);
        server.runCommand("gamemode creative @a");
        edgeLook(context, server, keep);
        context.takeScreenshot("apostle-fervour");

        server.runOnServer(minecraft -> minecraft.overworld().getEntity(guard).kill(minecraft.overworld()));
        context.waitTicks(5);
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        server.runCommand(at(node) + " apostle fervour");
        var raised = server.computeOnServer(minecraft ->
        {
            var troops = minecraft.overworld().getEntitiesOfClass(KeepTroop.class, hallBox(keep), troop -> troop.isAlive() && troop.isRaised());
            return troops.isEmpty() ? null : troops.getFirst().getUUID();
        });
        expect(raised != null, "The sermon should raise the Fallen that fell near the Apostle");
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().getEntity(raised).shouldBeSaved()), "A raised Fallen should never be saved");
        server.runCommand("gamemode creative @a");
        edgeLook(context, server, keep);
        context.waitTicks(6);
        context.takeScreenshot("apostle-raising");
        context.waitTicks(ApostleBalance.RAISING_TICKS / 2);
        context.takeScreenshot("apostle-raising-out");
    }

    /** Slain, its fighter discovers it, its court comes apart, and the next waits. */
    private static void falls(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach keep)
    {
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        server.runCommand(at(node) + " apostle court");
        server.runCommand("execute as @p at @s run voidheart invasion keep apostle slay");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var live = live(minecraft, node);
            expect(KeepApostles.apostleOf(level, live) == null, "The Apostle should fall");
            expect(KeepApostles.illusions(live) == 0, "Its court should come apart as it falls");
            expect(live.apostle().nextAt() > level.getGameTime(), "The next Apostle should wait after one falls");
            expect(Knowledge.of(minecraft, player(minecraft).getUUID()).hasDiscovered(DISCOVERY), "Its fighter should discover the Apostle");
        });
        waitFor(context, server, ApostleBalance.ILLUSION_UNMAKING + 20, "Its doubles should be gone once their court comes apart",
                minecraft -> doubles(minecraft, keep).isEmpty());
        context.waitTicks(40);
        expect(server.computeOnServer(minecraft -> KeepApostles.apostleOf(minecraft.overworld(), live(minecraft, node)) == null),
                "No Apostle should manifest again before its wait");
    }

    /** Closed with its court cast and its hall turned, the keep's court crumbles and its hall is put back. */
    private static void closes(ClientGameTestContext context, TestServerContext server, LeyNode node, KeepBreach keep)
    {
        server.runCommand(at(node) + " apostle reset");
        server.runCommand("gamemode survival @a");
        stand(server, keep);
        waitFor(context, server, 100, "The next Apostle should manifest once its wait is reset",
                minecraft -> KeepApostles.apostleOf(minecraft.overworld(), live(minecraft, node)) != null);
        server.runCommand(at(node) + " apostle court");
        var slab = HallUnmaking.of(KeepPlan.of(keep.seed())).units().get(SLAB);
        server.runCommand(at(node) + " apostle unmake " + SLAB);
        waitFor(context, server, FOLD_ALL + 20, "The slab should land turned before the keep closes", minecraft -> stands(minecraft, keep, slab, true));
        server.runCommand("gamemode creative @a");
        server.runCommand(at(node) + " suture close");
        waitFor(context, server, KeepBalance.CLOSE_TICKS + 40, "The keep should close", minecraft -> KeepState.get(minecraft.overworld()).get(node.id()) == null);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var court = minecraft.overworld().getEntitiesOfClass(Entity.class, hallBox(keep).inflate(4),
                    entity -> entity.isAlive() && entity.entityTags().stream().anyMatch(tag -> tag.startsWith(KeepHolding.COURT_TAG)));
            expect(court.isEmpty(), "The Apostle and its court should crumble as the keep closes, " + court.size() + " stand");
            expect(stands(minecraft, keep, slab, false), "The hall should be put back as the keep closes");
        });
    }

    // Where things are

    private static String at(LeyNode node)
    {
        return "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
    }

    /** A corner of the top hall clear of every unit, its floor never turning. */
    private static Vec3 cornerOf(KeepBreach keep)
    {
        int[] out = KeepPlan.turned(-4, 4, KeepPlan.of(keep.seed()).turns());
        return new Vec3(keep.x() + out[0] + 0.5, keep.base() + HallUnmaking.FEET, keep.z() + out[1] + 0.5);
    }

    /** A place at the hall's edge along from the corner, clear of every unit, its floor never turning. */
    private static Vec3 edgeOf(KeepBreach keep)
    {
        int[] out = KeepPlan.turned(-4, -1, KeepPlan.of(keep.seed()).turns());
        return new Vec3(keep.x() + out[0] + 0.5, keep.base() + HallUnmaking.FEET, keep.z() + out[1] + 0.5);
    }

    /** From the corner along the hall's edge, at what stands at its far end. */
    private static void edgeLook(ClientGameTestContext context, TestServerContext server, KeepBreach keep)
    {
        var corner = cornerOf(keep);
        var edge = edgeOf(keep);
        var from = corner.add(edge.subtract(corner).scale(0.25));
        aimFrom(context, server, from.x, from.y + 0.2, from.z, edge.x, edge.y + 1.6, edge.z, 2);
    }

    private static void stand(TestServerContext server, KeepBreach keep)
    {
        var corner = cornerOf(keep);
        tp(server, corner.x, corner.y, corner.z);
    }

    /** In the corner, a little up, looking over the hall. */
    private static void corner(ClientGameTestContext context, TestServerContext server, KeepBreach keep, int settle)
    {
        var corner = cornerOf(keep);
        aimFrom(context, server, corner.x, corner.y + 1.2, corner.z, keep.x() + 0.5, keep.base() + HallUnmaking.FEET + 0.5, keep.z() + 0.5, settle);
    }

    /** From the hall's edge beside the slabs, a little up, at a unit's pivot. */
    private static void aimAt(ClientGameTestContext context, TestServerContext server, KeepBreach keep, HallUnmaking.Unit unit)
    {
        int[] edge = KeepPlan.turned(-4, 0, KeepPlan.of(keep.seed()).turns());
        var corner = new Vec3(keep.x() + edge[0] + 0.5, keep.base() + HallUnmaking.FEET, keep.z() + edge[1] + 0.5);
        var pivot = unit.pivot();
        aimFrom(context, server, corner.x, corner.y + 1.2, corner.z, keep.x() + pivot[0], keep.base() + pivot[1], keep.z() + pivot[2], 2);
    }

    /** Before an entity's face, at a distance, looking at its eyes. */
    private static void faceOf(ClientGameTestContext context, TestServerContext server, java.util.UUID id, double distance)
    {
        faceOf(context, server, id, distance, 3);
    }

    /**
     * Before an entity, at a distance, looking at its eyes: from the way it faces if nothing stands between, else from the first way round it with a
     * clear sight of it, past blocks and other mobs, and room for the camera.
     */
    private static void faceOf(ClientGameTestContext context, TestServerContext server, java.util.UUID id, double distance, int settle)
    {
        var pose = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var entity = level.getEntity(id);
            expect(entity != null, "Expected the entity to frame");
            var eye = entity.getEyePosition();
            for (int turn = 0; turn < FRAMINGS; turn++)
            {
                float yaw = entity.getYRot() + (turn % 2 == 0 ? 1 : -1) * ((turn + 1) / 2) * 360F / FRAMINGS;
                var look = Vec3.directionFromRotation(0, yaw);
                var camera = new Vec3(entity.getX() + look.x * distance, eye.y - 0.2, entity.getZ() + look.z * distance);
                var feet = BlockPos.containing(camera.x, camera.y - 1.4, camera.z);
                boolean room = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                        && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
                var hit = level.clip(new ClipContext(camera, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
                var sight = new AABB(camera, eye).inflate(1);
                boolean clear = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sight,
                        other -> other != entity && !(other instanceof net.minecraft.world.entity.player.Player)
                                && other.getBoundingBox().inflate(0.2).clip(camera, eye).isPresent()).isEmpty();
                if (room && clear && hit.getType() == HitResult.Type.MISS)
                    return new double[] { camera.x, camera.y - 1.4, camera.z, eye.x, eye.y - 0.1, eye.z };
            }
            var look = Vec3.directionFromRotation(0, entity.getYRot());
            return new double[] { entity.getX() + look.x * distance, eye.y - 1.6, entity.getZ() + look.z * distance, eye.x, eye.y - 0.1, eye.z };
        });
        aimFrom(context, server, pose[0], pose[1], pose[2], pose[3], pose[4], pose[5], settle);
    }

    private static AABB hallBox(KeepBreach keep)
    {
        return new AABB(keep.x() - KeepPlan.KEEP_HALF, keep.base() + HallUnmaking.BELOW_FEET, keep.z() - KeepPlan.KEEP_HALF,
                keep.x() + KeepPlan.KEEP_HALF + 1, keep.base() + KeepPlan.KEEP_ROOF, keep.z() + KeepPlan.KEEP_HALF + 1);
    }

    private static List<Apostle> doubles(MinecraftServer minecraft, KeepBreach keep)
    {
        return minecraft.overworld().getEntitiesOfClass(Apostle.class, hallBox(keep), apostle -> apostle.isAlive() && apostle.isIllusion());
    }

    /**
     * Whether a unit's built side, the plan's or turned, stands in the world, judged by its body's blocks, each facing as it should, and whether the
     * other side's body has gone from where this one leaves air.
     */
    private static boolean stands(MinecraftServer minecraft, KeepBreach keep, HallUnmaking.Unit unit, boolean turned)
    {
        var level = minecraft.overworld();
        int[] codes = turned ? unit.to() : unit.from();
        for (int at : unit.body(turned))
        {
            if (KeepBlock.of(codes[at]) == KeepBlock.AIR)
                continue;
            var pos = posOf(keep, unit.places()[at]);
            // Shaped by the same neighbours, so only a stair's shape may differ from the code's
            var expected = Block.updateFromNeighbourShapes(KeepBlocks.state(codes[at]), level, pos);
            if (Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos) != expected)
                return false;
        }
        for (int at : unit.body(!turned))
        {
            if (KeepBlock.of(codes[at]) == KeepBlock.AIR && !level.getBlockState(posOf(keep, unit.places()[at])).isAir())
                return false;
        }
        return true;
    }

    private static BlockPos posOf(KeepBreach keep, int place)
    {
        return new BlockPos(keep.x() + KeepPlan.x(place), keep.base() + KeepPlan.y(place), keep.z() + KeepPlan.z(place));
    }

    private static void expectStands(TestServerContext server, KeepBreach keep, HallUnmaking.Unit unit, boolean turned, String message)
    {
        expect(server.computeOnServer(minecraft -> stands(minecraft, keep, unit, turned)), message);
    }

    private static KeepBreach live(MinecraftServer minecraft, LeyNode node)
    {
        return KeepState.get(minecraft.overworld()).get(node.id());
    }

    private static KeepBreach keep(TestServerContext server, LeyNode node)
    {
        var keep = server.computeOnServer(minecraft -> live(minecraft, node));
        expect(keep != null && keep.base() != KeepBreach.NO_BASE, "Expected a risen keep at the node");
        return keep;
    }

    private static LeyNode nearestNode(TestServerContext server)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var topology = LeyTopology.get(minecraft.overworld()).orElseThrow();
            LeyNode best = null;
            for (var region : topology.lattice().regionsAround(0, 0, 1024, true))
            {
                for (var candidate : region.nodes())
                {
                    if (best == null || (long) candidate.x() * candidate.x() + (long) candidate.z() * candidate.z() < (long) best.x() * best.x() + (long) best.z() * best.z())
                        best = candidate;
                }
            }
            return best;
        });
        expect(found != null, "Expected a ley node near the spawn");
        return found;
    }

    private static void clearTaint(MinecraftServer minecraft)
    {
        var state = LeyTaintState.get(minecraft.overworld());
        for (long tainted : new LongArrayList(state.tainted()))
            state.set(tainted, 0);
        LeyTaint.clear();
    }
}
