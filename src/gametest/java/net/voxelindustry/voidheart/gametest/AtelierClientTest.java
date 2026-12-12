package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierDrawnPropTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierOrreryTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.world.atelier.AtelierRoomKind;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWaking;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import net.voxelindustry.voidheart.common.content.atelier.TubeLattice;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierMaterial;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWriter;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBiomeSource;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Generates a Kernacian Atelier and its gallery from the hub, checks the world holds the plan block for block, and looks round it.
 */
public class AtelierClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int MAX_MISMATCHES_SHOWN = 8;
    /** How far into the wave a lamp lit early must wake, so a sweep comes round before it does. */
    private static final int LATE_LAMP = 70;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            server.runCommand("execute as @a run voidheart atelier enter");
            // The name shows for a few seconds only, so it is looked for before waiting on the chunks
            var name = Component.translatable("voidheart.atelier.name").getString();
            context.waitFor(minecraft -> subtitle(minecraft) != null && subtitle(minecraft).getString().equals(name), 60);
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(player.level().dimension() == VoidDaedalus.WORLD_KEY, "The command did not lead into the Daedalus' dimension");
                var found = Ateliers.at(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
                expect(found != null, "The player did not arrive in an atelier's district");
                expect(player.getBlockY() == UnderwayLevels.MIN_Y + ENTRY_Y, "The player stands at " + player.getBlockY() + ", not in the forecourt");
                return found;
            });
            context.getInput().pressKey(InputConstants.KEY_F1);
            context.takeScreenshot("atelier-entered-title");
            context.getInput().pressKey(InputConstants.KEY_F1);
            server.runOnServer(minecraft -> checkWorldMatchesPlan(minecraft, site));
            server.runOnServer(minecraft -> checkGallery(minecraft, site));
            server.runOnServer(minecraft -> checkNoHatch(minecraft, site));
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                expect(level.getBiome(world(site, CENTRE_X, GALLERY_FLOOR, CENTRE_Z)).is(DaedalusBiomeSource.ATELIER), "The hall is not in the atelier's biome");
                expect(level.getBiome(world(site, CENTRE_X, GALLERY_FLOOR, LENGTH + 4)).is(DaedalusBiomeSource.UNDERWAY), "The gallery outside took the atelier's biome");
            });

            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            long setAt = openTheDoor(context, world, site);
            watchTheLightsCome(context, world, site, setAt);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            shot(context, world, site, "hall-of-instruments", CENTRE_X, GALLERY_FLOOR + 1, 107, CENTRE_X, GALLERY_FLOOR + 4, 80);
            shot(context, world, site, "balcony-over-the-hall", CENTRE_X, GALLERY_FLOOR + 1, 85, MESS_X, MESS_Y, MESS_Z);
            shot(context, world, site, "balcony-round", CENTRE_X + 18, GALLERY_FLOOR + 1, CENTRE_Z + 19, CENTRE_X - 20, GALLERY_FLOOR + 3, CENTRE_Z - 10);
            shot(context, world, site, "star-floor", CENTRE_X, FOUNDRY_FLOOR + 1, CENTRE_Z + 20, CENTRE_X, FOUNDRY_FLOOR + 12, CENTRE_Z - 22);
            shot(context, world, site, "dome", CENTRE_X - 12, FOUNDRY_FLOOR + 1, CENTRE_Z + 12, CENTRE_X, CROWN_Y, CENTRE_Z);
            shot(context, world, site, "grand-stair", CENTRE_X, FOUNDRY_FLOOR + 1, 83, 44, GALLERY_FLOOR, 83);
            shot(context, world, site, "foundry", 20, FOUNDRY_FLOOR + 2, 84, 6, FOUNDRY_FLOOR + 3, 40);
            shot(context, world, site, "assembly-bay", 36, FOUNDRY_FLOOR + 1, 26, 6, FOUNDRY_FLOOR + 6, 6);
            shot(context, world, site, "vault", 48, FOUNDRY_FLOOR + 1, 22, 64, FOUNDRY_FLOOR + 6, 8);
            shot(context, world, site, "study", 48, OBSERVATORY_FLOOR + 1, 20, 64, OBSERVATORY_FLOOR + 3, 8);
            shot(context, world, site, "calculating-engine", 18, OBSERVATORY_FLOOR + 1, 102, 46, OBSERVATORY_FLOOR + 2, 96);
            shot(context, world, site, "drafting-hall", 108, GALLERY_FLOOR + 1, 25, 74, GALLERY_FLOOR + 4, 4);
            shot(context, world, site, "optics-grindery", 44, GALLERY_FLOOR + 1, 98, 10, GALLERY_FLOOR + 3, 96);
            shot(context, world, site, "archive", 68, GALLERY_FLOOR + 1, 98, 100, GALLERY_FLOOR + 3, 92);
            shot(context, world, site, "boiler-hall", 88, FOUNDRY_FLOOR + 2, 58, 108, FOUNDRY_FLOOR + 4, 46);
            shot(context, world, site, "flywheel", 91, FOUNDRY_FLOOR + 2, 61, 96, FOUNDRY_FLOOR + 2, 64);
            shot(context, world, site, "cradles", 22, FOUNDRY_FLOOR + 2, 10, 14, FOUNDRY_FLOOR + 3, 3);
            shot(context, world, site, "stores", 99, FOUNDRY_FLOOR + 1, 26, 99, FOUNDRY_FLOOR + 3, 4);
            shot(context, world, site, "star-chart-room", 85, OBSERVATORY_FLOOR + 1, 98, 96, OBSERVATORY_FLOOR + 2, 96);
            shot(context, world, site, "study-desk", 56, OBSERVATORY_FLOOR + 2, 15, 52, OBSERVATORY_FLOOR + 1, 11);
            shot(context, world, site, "garden", 44, OBSERVATORY_FLOOR + 1, 8, 35, OBSERVATORY_FLOOR + 1, 17);
            shot(context, world, site, "garden-beds", 33, OBSERVATORY_FLOOR + 2, 18, 41, OBSERVATORY_FLOOR, 9);
            server.runOnServer(minecraft -> pickAnAsphodel(minecraft, site));
            shot(context, world, site, "orrery", CENTRE_X + 4, GALLERY_FLOOR + 1, CENTRE_Z + 25, CENTRE_X, CROWN_Y - 12, CENTRE_Z);
            workTheGates(context, world, site);

            server.runCommand("execute as @a run voidheart atelier gallery");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-gallery-from-hub").withSize(1280, 720));
            var legs = AtelierGallery.legs(site);
            var middle = legs.get(legs.size() - 2);
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(middle.x0() + 0.5, UnderwayLevels.PLATFORM_FLOOR + 1, middle.z0() + 0.5,
                    middle.x1() + 0.5, UnderwayLevels.PLATFORM_FLOOR + 3, middle.z1() + 0.5));
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-gallery-chasm").withSize(1280, 720));

            server.runCommand("effect clear @a");
            context.waitTicks(5);
            shot(context, world, site, "lamplight-hall-of-instruments", CENTRE_X, GALLERY_FLOOR + 1, 107, CENTRE_X, GALLERY_FLOOR + 4, 80);
            shot(context, world, site, "lamplight-archive", 68, GALLERY_FLOOR + 1, 98, 100, GALLERY_FLOOR + 3, 92);
            shot(context, world, site, "lamplight-foundry", 20, FOUNDRY_FLOOR + 2, 84, 6, FOUNDRY_FLOOR + 3, 40);
            shot(context, world, site, "lamplight-orrery", CENTRE_X + 4, GALLERY_FLOOR + 1, CENTRE_Z + 25, CENTRE_X, CROWN_Y - 12, CENTRE_Z);
            // Lit as after the fall, then long enough for the asphodels to have let motes go
            server.runCommand("execute as @a run voidheart atelier lights on");
            shot(context, world, site, "lamplight-garden", 34, OBSERVATORY_FLOOR + 1, 17, 38, OBSERVATORY_FLOOR + 1, 13);
            context.waitTicks(80);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-lamplight-garden-motes").withSize(1280, 720));
            darkUntilItsMoment(context, world, site);
            reloadedBeforeItsMoment(context, world, site);
            keepsTheWaveLit(context, world, site);
            // Last, as a reset darkens the atelier
            resetTheDoor(context, world, site);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            if (context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden()) != hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /**
     * Sets a Core in the lock by hand, as a player would, and watches the door open from the forecourt: the rings coming into line, the
     * collars unlocking, the rows and then the upright tubes drawing back, and the boss parting last. Then the doorway must be clear.
     */
    private static long openTheDoor(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var lock = world(site, LOCK_X, LOCK_Y, LOCK_Z);
        var master = world(site, DOOR_MASTER_X, DOOR_Y0, DOOR_Z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockEntity(master) instanceof TubeLatticeTile door && door.getMotion() == TubeLatticeTile.Motion.STILL, "The Atelier Door is not standing shut");
            expect(level.getBlockEntity(lock) instanceof AtelierLockTile tile && !tile.hasCore(), "The lock does not stand empty");
        });
        shot(context, world, site, "door-shut", CENTRE_X, ENTRY_Y, ENTRY_Z + 2, CENTRE_X, DOOR_Y0 + 4, DOOR_Z);
        shot(context, world, site, "lock-empty", LOCK_X - 1, LOCK_Y - 1, LOCK_Z + 2, LOCK_X, LOCK_Y, LOCK_Z);
        shot(context, world, site, "lock-side", LOCK_X - 2, LOCK_Y - 1, LOCK_Z + 1, LOCK_X, LOCK_Y, LOCK_Z);

        server.runCommand("gamemode survival @a");
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:kernacian_core");
        // Set by a real click from the forecourt, so aiming and the use key are tested too
        var from = Vec3.atBottomCenterOf(world(site, LOCK_X - 1, ENTRY_Y, LOCK_Z + 2));
        var at = Vec3.atCenterOf(lock);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(from.x, from.y, from.z, at.x, at.y, at.z));
        context.waitTicks(2);
        context.runOnClient(minecraft ->
        {
            var eyes = minecraft.player.getEyePosition();
            double dx = at.x - eyes.x, dy = at.y - eyes.y, dz = at.z - eyes.z;
            minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            minecraft.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        });
        context.waitTicks(1);
        String aimedAt = context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos().toShortString() : "nothing");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        long setAt = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockEntity(lock) instanceof AtelierLockTile tile && tile.hasCore(),
                    "The lock at " + lock.toShortString() + " did not take the Core; the crosshair was on " + aimedAt + " from " + player.position());
            expect(!player.getMainHandItem().is(VoidHeartItems.KERNACIAN_CORE), "The Core stayed in hand");
            expect(level.getBlockEntity(master) instanceof TubeLatticeTile door && door.getMotion() == TubeLatticeTile.Motion.OPENING, "The door did not start to open");
            return level.getGameTime();
        });
        server.runCommand("gamemode spectator @a");
        moment(context, world, site, setAt, 18, "lock-aligning", LOCK_X - 1, LOCK_Y - 1, LOCK_Z + 2, LOCK_X, LOCK_Y, LOCK_Z);
        int[] moments = { 42, 75, 125, 162, 178 };
        String[] names = { "door-unlocking", "door-rows", "door-uprights", "door-boss-parting", "door-boss-withdrawing" };
        for (int i = 0; i < moments.length; i++)
            moment(context, world, site, setAt, moments[i], names[i], CENTRE_X, ENTRY_Y, ENTRY_Z + 2, CENTRE_X, DOOR_Y0 + 4, DOOR_Z);
        shot(context, world, site, "lock-set", LOCK_X - 1, LOCK_Y - 1, LOCK_Z + 2, LOCK_X, LOCK_Y, LOCK_Z);
        waitFor(context, server, 120, "The door never cleared its doorway", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (int x = DOOR_X0; x <= DOOR_X1; x++)
                for (int y = DOOR_Y0; y <= DOOR_Y1; y++)
                    if (!level.getBlockState(world(site, x, y, DOOR_Z)).isAir())
                        return false;
            return true;
        });
        moment(context, world, site, setAt, 0, "door-open", CENTRE_X, ENTRY_Y, ENTRY_Z + 2, CENTRE_X, DOOR_Y0 + 4, DOOR_Z);
        return setAt;
    }

    /**
     * Watches the atelier wake by lamplight alone once the door is open: dark before the wave, the Hall of Instruments catching first, then
     * everything inside the door lit but the vault and the study, the star chart glowing and the orrery turning.
     */
    private static void watchTheLightsCome(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site, long setAt)
    {
        var server = world.getServer();
        var waking = AtelierWaking.get();
        long start = setAt + TubeLattice.DOOR.duration() + AtelierLockTile.WAKE_DELAY;
        var hallLamp = waking.settled().stream().filter(event -> event.kind() == AtelierWaking.Kind.LAMP && plan().room(AtelierRoomKind.HALL_OF_INSTRUMENTS)
                .contains(event.x(), event.y(), event.z())).findFirst().orElseThrow();
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getGameTime() < start, "The wave started before it could be watched");
            expect(!lit(level.getBlockState(world(site, hallLamp.x(), hallLamp.y(), hallLamp.z()))), "A lamp of the Hall of Instruments was lit before the wave");
            expect(!level.getBlockState(world(site, MESS_X, FOUNDRY_FLOOR, MESS_Z)).getValue(AtelierStarFloorBlock.LIT), "The star chart glowed before the wave");
            expect(level.getBlockEntity(world(site, CENTRE_X, ORRERY_Y, CENTRE_Z)) instanceof AtelierOrreryTile orrery && !orrery.isAwake(), "The orrery woke before the wave");
        });
        int[] moments = { 0, 18, 40, 70 };
        String[] names = { "waking-dark", "waking-catching", "waking-hall-lit", "waking-beyond" };
        for (int i = 0; i < moments.length; i++)
            moment(context, world, site, start, moments[i], names[i], CENTRE_X, ENTRY_Y, DOOR_Z - 1, CENTRE_X, GALLERY_FLOOR + 4, 86);
        waitFor(context, server, waking.duration() + 200, "The atelier never finished waking", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            return level.getGameTime() > start + waking.duration() + 80;
        });
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            int dark = 0, seen = 0;
            for (var event : waking.settled())
            {
                var pos = world(site, event.x(), event.y(), event.z());
                if (event.kind() != AtelierWaking.Kind.LAMP || !level.isLoaded(pos))
                    continue;
                seen++;
                if (!lit(level.getBlockState(pos)))
                    dark++;
            }
            expect(seen > 300 && dark == 0, dark + " of " + seen + " lamps stayed dark after the wave");
            for (var event : waking.afterTheFight())
            {
                var pos = world(site, event.x(), event.y(), event.z());
                expect(!level.isLoaded(pos) || !lit(level.getBlockState(pos)), "A lamp over the vault was lit before the fight");
            }
            expect(level.getBlockState(world(site, MESS_X, FOUNDRY_FLOOR, MESS_Z)).getValue(AtelierStarFloorBlock.LIT), "The star chart does not glow");
            expect(level.getBlockEntity(world(site, CENTRE_X, ORRERY_Y, CENTRE_Z)) instanceof AtelierOrreryTile orrery && orrery.isAwake(), "The orrery never woke");
            int light = level.getBrightness(LightLayer.BLOCK, world(site, MESS_X, MESS_Y, MESS_Z));
            expect(light >= 3, "The middle of the star chart is lit only to " + light);
            int hall = level.getBrightness(LightLayer.BLOCK, world(site, CENTRE_X, GALLERY_FLOOR + 1, 98));
            expect(hall >= 4, "The Hall of Instruments' floor is lit only to " + hall);
        });
        shot(context, world, site, "woken-star-chart", CENTRE_X + 3, GALLERY_FLOOR + 3, CENTRE_Z + 25, CENTRE_X, FOUNDRY_FLOOR, CENTRE_Z);
        shot(context, world, site, "woken-arena-floor", CENTRE_X, FOUNDRY_FLOOR + 1, CENTRE_Z + 18, CENTRE_X, FOUNDRY_FLOOR + 3, CENTRE_Z - 10);
        shot(context, world, site, "woken-orrery", CENTRE_X + 4, GALLERY_FLOOR + 1, CENTRE_Z + 25, CENTRE_X, CROWN_Y - 21, CENTRE_Z);
        shot(context, world, site, "woken-hall-of-instruments", CENTRE_X, GALLERY_FLOOR + 1, 107, CENTRE_X, GALLERY_FLOOR + 4, 80);
        shot(context, world, site, "woken-dome-cornice", CENTRE_X - 4, FOUNDRY_FLOOR + 1, CENTRE_Z + 8, CENTRE_X + 3, GALLERY_FLOOR + 14, CENTRE_Z - 27);
        shot(context, world, site, "woken-grand-stair-down", CENTRE_X - 9, GALLERY_FLOOR + 2, 85, CENTRE_X - 2, FOUNDRY_FLOOR + 2, 83);
        shot(context, world, site, "woken-grand-stair-up", CENTRE_X - 1, FOUNDRY_FLOOR + 1, 83, 43, GALLERY_FLOOR + 1, 83);
        shot(context, world, site, "woken-star-chart-room", 68, OBSERVATORY_FLOOR + 2, 97, 96, OBSERVATORY_FLOOR + 3, 96);
        shot(context, world, site, "woken-optics-grindery", 45, GALLERY_FLOOR + 2, 98, 8, GALLERY_FLOOR + 2, 97);

        // The far floor from the balcony, held still and swept a little, for any shimmer of the stars or tiles at a distance
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            double x = site.worldX(CENTRE_X, CENTRE_Z + 26) + 0.5 + step * 0.07, z = site.worldZ(CENTRE_X, CENTRE_Z + 26) + 0.5 + step * 0.05;
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(x, UnderwayLevels.MIN_Y + GALLERY_FLOOR + 2.6, z,
                    site.worldX(CENTRE_X, CENTRE_Z - 14) + 0.5, UnderwayLevels.MIN_Y + FOUNDRY_FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z - 14) + 0.5));
            context.waitTicks(2);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-far-floor-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("tick unfreeze");

        // The glowing layer lies a hair over each tile: sweep low across the floor, held still, for any flicker between them
        server.runCommand("tick freeze");
        for (int step = 0; step < 8; step++)
        {
            double x = site.worldX(CENTRE_X - 8, CENTRE_Z + 14) + 0.5 + step * 0.06, z = site.worldZ(CENTRE_X - 8, CENTRE_Z + 14) + 0.5 + step * 0.04;
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(x, UnderwayLevels.MIN_Y + FOUNDRY_FLOOR + 1.6, z,
                    site.worldX(CENTRE_X + 6, CENTRE_Z - 12) + 0.5, UnderwayLevels.MIN_Y + FOUNDRY_FLOOR + 1, site.worldZ(CENTRE_X + 6, CENTRE_Z - 12) + 0.5));
            context.waitTicks(2);
            context.takeScreenshot(TestScreenshotOptions.of("atelier-woken-floor-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("tick unfreeze");
    }

    private static boolean lit(net.minecraft.world.level.block.state.BlockState state)
    {
        return state.hasProperty(AtelierPropBlock.LIT) && state.getValue(AtelierPropBlock.LIT);
    }

    private static AtelierPlan plan()
    {
        return AtelierPlan.get();
    }

    /**
     * Shuts the hall's gates and opens them again from its floor, and checks the vault's gate stands shut until it is opened.
     */
    /**
     * A lamp a darkening couldn't reach, found lit again before the replayed wave comes to it, as when its chunk loads early, is put out on a
     * sweep until its moment in the wave.
     */
    private static void darkUntilItsMoment(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var waking = AtelierWaking.get();
        var seen = new java.util.HashSet<Long>();
        AtelierWaking.Event late = null;
        for (int tick = 0; tick < waking.duration() && late == null; tick++)
            for (var event : waking.at(tick))
                if (event.kind() == AtelierWaking.Kind.LAMP && event.on() && seen.add(BlockPos.asLong(event.x(), event.y(), event.z())) && tick >= LATE_LAMP)
                {
                    late = event;
                    break;
                }
        expect(late != null, "No lamp of the wave lights " + LATE_LAMP + " ticks or more into it");
        var lamp = late;
        var lampAt = world(site, lamp.x(), lamp.y(), lamp.z());
        var lock = world(site, LOCK_X, LOCK_Y, LOCK_Z);
        server.runCommand("execute as @a run voidheart atelier lights wake");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlock(lampAt, level.getBlockState(lampAt).setValue(AtelierPropBlock.LIT, true), Block.UPDATE_CLIENTS);
            setDarkPending(level.getBlockEntity(lock));
        });
        context.waitTicks(LATE_LAMP - 20);
        server.runOnServer(minecraft -> expect(!VoidDaedalus.level(minecraft).getBlockState(lampAt).getValue(AtelierPropBlock.LIT),
                "The lamp at " + lamp + ", found lit before the wave reached it, was not put out"));
    }

    /**
     * The same with a real chunk: a far lamp is lit, its chunk unloads while the lock's is held, the wave is replayed, and the chunk is loaded
     * again with the game frozen, so it comes back lit before the wave reaches it. A sweep must put it out before its moment.
     */
    private static void reloadedBeforeItsMoment(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var waking = AtelierWaking.get();
        var seen = new java.util.HashSet<Long>();
        AtelierWaking.Event farthest = null;
        for (int tick = 0; tick < waking.duration(); tick++)
            for (var event : waking.at(tick))
                if (event.kind() == AtelierWaking.Kind.LAMP && event.on() && seen.add(BlockPos.asLong(event.x(), event.y(), event.z())) && tick >= LATE_LAMP
                    && (farthest == null || fromLock(event) > fromLock(farthest)))
                    farthest = event;
        expect(farthest != null, "No lamp of the wave lights " + LATE_LAMP + " ticks or more into it");
        var lamp = farthest;
        var lampAt = world(site, lamp.x(), lamp.y(), lamp.z());
        var lock = world(site, LOCK_X, LOCK_Y, LOCK_Z);
        String daedalus = "execute in voidheart:daedalus run ";
        server.runCommand(daedalus + "forceload add " + lock.getX() + " " + lock.getZ());
        try
        {
            server.runCommand(daedalus + "tp @a " + lampAt.getX() + " " + lampAt.getY() + " " + lampAt.getZ());
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The far lamp's chunk never loaded", minecraft -> VoidDaedalus.level(minecraft).isLoaded(lampAt));
            server.runCommand("execute as @a run voidheart atelier lights on");
            waitFor(context, server, 120, "The far lamp at " + lamp + " never lit", minecraft -> VoidDaedalus.level(minecraft).getBlockState(lampAt).getValue(AtelierPropBlock.LIT));

            // Off at the hub's end of the gallery, far enough for the lamp's chunk to go
            var hub = AtelierGallery.legs(site).getFirst();
            server.runCommand(daedalus + "tp @a " + (hub.x0() + 0.5) + " " + (UnderwayLevels.PLATFORM_FLOOR + 1) + " " + (hub.z0() + 0.5));
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The far lamp's chunk never unloaded", minecraft -> !VoidDaedalus.level(minecraft).isLoaded(lampAt));
            // The command finds the atelier from where the player stands, so the lock is told directly from out here
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                if (level.getBlockEntity(lock) instanceof AtelierLockTile tile)
                    tile.replay(level.getGameTime());
            });
            server.runCommand("tick freeze");
            server.runCommand(daedalus + "forceload add " + lampAt.getX() + " " + lampAt.getZ());
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The far lamp's chunk never loaded again", minecraft -> VoidDaedalus.level(minecraft).isLoaded(lampAt));
            server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(lampAt).getValue(AtelierPropBlock.LIT),
                    "The far lamp came back dark, so the case isn't set up"));
            server.runCommand("tick unfreeze");
            context.waitTicks(LATE_LAMP - 20);
            server.runOnServer(minecraft -> expect(!VoidDaedalus.level(minecraft).getBlockState(lampAt).getValue(AtelierPropBlock.LIT),
                    "The far lamp at " + lamp + ", its chunk loaded again before the wave reached it, was not put out"));
        }
        finally
        {
            server.runCommand("tick unfreeze");
            server.runCommand(daedalus + "forceload remove all");
            var balcony = world(site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 25);
            server.runCommand(daedalus + "tp @a " + (balcony.getX() + 0.5) + " " + balcony.getY() + " " + (balcony.getZ() + 0.5));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        }
    }

    private static double fromLock(AtelierWaking.Event event)
    {
        return Math.hypot(event.x() - LOCK_X, event.z() - LOCK_Z);
    }

    private static void setDarkPending(Object lock)
    {
        try
        {
            var pending = AtelierLockTile.class.getDeclaredField("darkPending");
            pending.setAccessible(true);
            pending.setBoolean(lock, true);
        } catch (ReflectiveOperationException e)
        {
            throw new AssertionError(e);
        }
    }

    /**
     * Lamps a darkening couldn't reach are put out on later sweeps, but never those a new wave has lit since: a replayed wave stays lit with
     * such a sweep still pending, as when a lamp's chunk stays unloaded until after the wave.
     */
    private static void keepsTheWaveLit(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var lock = world(site, LOCK_X, LOCK_Y, LOCK_Z);
        var lamp = AtelierWaking.get().settled().stream().filter(event -> event.kind() == AtelierWaking.Kind.LAMP && event.on()).findFirst().orElseThrow();
        var lampAt = world(site, lamp.x(), lamp.y(), lamp.z());
        server.runCommand("execute as @a run voidheart atelier lights wake");
        context.waitTicks(AtelierWaking.get().duration() + 90);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(lampAt).getValue(AtelierPropBlock.LIT), "The replayed wave did not light the lamp at " + lamp);
            setDarkPending(level.getBlockEntity(lock));
        });
        context.waitTicks(100);
        server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getBlockState(lampAt).getValue(AtelierPropBlock.LIT),
                "A pending darkening put out the lamp at " + lamp + " that the replayed wave had lit"));
    }

    /** A reset stands the door shut with its lock empty, and cut short partway through an opening it stops the opening. */
    private static void resetTheDoor(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var master = world(site, DOOR_MASTER_X, DOOR_Y0, DOOR_Z);
        server.runCommand("execute as @a run voidheart atelier door reset");
        expectDoorShut(server, site, master, "after a reset of the open door");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockEntity(master) instanceof TubeLatticeTile door && door.open(level.getGameTime()), "The shut door would not start to open");
        });
        context.waitTicks(TubeLattice.DOOR.duration() / 3);
        server.runCommand("execute as @a run voidheart atelier door reset");
        context.waitTicks(TubeLattice.DOOR.duration());
        expectDoorShut(server, site, master, "past the end of an opening a reset cut short");
        server.runCommand("execute as @a run voidheart atelier door reset");
        expectDoorShut(server, site, master, "after a reset of the shut door");
    }

    private static void expectDoorShut(TestServerContext server, AtelierSite site, BlockPos master, String when)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockEntity(master) instanceof TubeLatticeTile door && door.getMotion() == TubeLatticeTile.Motion.STILL, "The Atelier Door is moving " + when);
            for (int y = DOOR_Y0; y <= DOOR_Y1; y++)
                for (int x = DOOR_X0; x <= DOOR_X1; x++)
                    expect(level.getBlockState(world(site, x, y, DOOR_Z)).is(AtelierContent.ATELIER_DOOR), "The doorway is open at " + x + " " + y + " " + when);
            expect(level.getBlockEntity(world(site, LOCK_X, LOCK_Y, LOCK_Z)) instanceof AtelierLockTile lock && !lock.hasCore(), "The lock holds a Core " + when);
        });
    }

    private static void workTheGates(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site)
    {
        var server = world.getServer();
        var stair = AtelierPlan.get().gates().stream().filter(gate -> gate.lockdown() && gate.alongX()).findFirst().orElseThrow();
        var vault = AtelierPlan.get().gates().stream().filter(gate -> !gate.lockdown()).findFirst().orElseThrow();
        var stairMaster = world(site, stair.masterX(), stair.y0(), stair.masterZ());
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(stairMaster).isAir(), "The gate at the foot of the stair stands shut before any fight");
            expect(level.getBlockState(world(site, vault.masterX(), vault.y0(), vault.masterZ())).is(AtelierContent.ATELIER_TUBE_GATE), "The vault gate stands open");
        });
        shot(context, world, site, "vault-gate", CENTRE_X, FOUNDRY_FLOOR + 1, vault.z0() + 6, CENTRE_X, FOUNDRY_FLOOR + 2, vault.z0());

        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(CENTRE_X, stair.z0() - 6) + 0.5, UnderwayLevels.MIN_Y + FOUNDRY_FLOOR + 1,
                site.worldZ(CENTRE_X, stair.z0() - 6) + 0.5, site.worldX(CENTRE_X, stair.z0()) + 0.5, UnderwayLevels.MIN_Y + FOUNDRY_FLOOR + 2.5, site.worldZ(CENTRE_X, stair.z0()) + 0.5));
        context.waitTicks(10);
        server.runCommand("execute as @a run voidheart atelier gate close");
        long closedAt = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
        context.waitTicks(TubeLattice.GATE.duration() / 2);
        context.takeScreenshot(TestScreenshotOptions.of("atelier-gate-closing").withSize(1280, 720));
        waitFor(context, server, 80, "The gates never finished closing", minecraft ->
                VoidDaedalus.level(minecraft).getBlockEntity(stairMaster) instanceof TubeLatticeTile gate && gate.getMotion() == TubeLatticeTile.Motion.STILL);
        context.takeScreenshot(TestScreenshotOptions.of("atelier-gate-shut").withSize(1280, 720));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var gate : AtelierPlan.get().gates())
                for (int y = gate.y0(); y <= gate.y1(); y++)
                    for (int z = gate.z0(); z <= gate.z1(); z++)
                        for (int x = gate.x0(); x <= gate.x1(); x++)
                            expect(level.getBlockState(world(site, x, y, z)).is(AtelierContent.ATELIER_TUBE_GATE), "A gate is open at " + x + " " + y + " " + z);
            expect(level.getGameTime() - closedAt <= TubeLattice.GATE.duration() + 2, "The gates took too long to close");
        });
        server.runCommand("execute as @a run voidheart atelier gate open");
        waitFor(context, server, 80, "The gates never opened again", minecraft -> VoidDaedalus.level(minecraft).getBlockState(stairMaster).isAir());
    }

    /** Waits until a moment after something began, then looks from one place of the plan at another. A moment already past is taken now. */
    private static void moment(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site, long since, int ticks, String name, int x, int y, int z, int toX, int toY,
                               int toZ)
    {
        var server = world.getServer();
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(x, z) + 0.5, UnderwayLevels.MIN_Y + y, site.worldZ(x, z) + 0.5,
                site.worldX(toX, toZ) + 0.5, UnderwayLevels.MIN_Y + toY + 0.5, site.worldZ(toX, toZ) + 0.5));
        long now = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
        if (since + ticks > now)
            context.waitTicks((int) (since + ticks - now));
        context.takeScreenshot(TestScreenshotOptions.of("atelier-" + name).withSize(1280, 720));
    }

    /** An asphodel grows where the plan says the garden blooms, and broken it drops itself. */
    private static void pickAnAsphodel(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        var garden = AtelierPlan.get().room(AtelierRoomKind.GARDEN);
        for (int z = garden.z0(); z <= garden.z1(); z++)
        {
            for (int x = garden.x0(); x <= garden.x1(); x++)
            {
                if (AtelierPlan.get().material(x, garden.floorY(), z) != AtelierMaterial.SOIL || !AtelierPlan.blooms(x, z))
                    continue;
                var pos = world(site, x, garden.floorY() + 1, z);
                expect(level.getBlockState(pos).is(AtelierContent.ASPHODEL), "No asphodel grows at " + pos.toShortString() + " but " + level.getBlockState(pos));
                level.destroyBlock(pos, true);
                var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5), item -> item.getItem().is(AtelierContent.ASPHODEL.asItem()));
                expect(!dropped.isEmpty(), "The asphodel at " + pos.toShortString() + " dropped nothing");
                dropped.forEach(ItemEntity::discard);
                return;
            }
        }
        throw new AssertionError("Nothing blooms in the garden");
    }

    /** Every block of the plan's volume is the one the plan asks for, rails and stairs counted by their block alone. */
    private static void checkWorldMatchesPlan(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        var wrong = new ArrayList<String>();
        int mismatches = 0;
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    var expectedState = AtelierWriter.stateAt(site, x, y, z);
                    var actualState = level.getBlockState(world(site, x, y, z));
                    var expected = expectedState.getBlock();
                    var actual = actualState.getBlock();
                    // A prop must stand turned the way the plan turns it, and be the right piece of a larger one
                    if (expected == actual && (!(expected instanceof AtelierPropBlock) || expectedState == actualState))
                        continue;
                    mismatches++;
                    if (wrong.size() < MAX_MISMATCHES_SHOWN)
                        wrong.add(x + " " + y + " " + z + " " + AtelierPlan.get().material(x, y, z) + " is " + actual);
                }
            }
        }
        expect(mismatches == 0, mismatches + " blocks differ from the plan, among them " + wrong);

        int drawn = 0;
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (level.getBlockEntity(world(site, x, y, z)) instanceof AtelierDrawnPropTile)
                        drawn++;
        expect(drawn == 11, "Expected the nine Dragoon cradles, the flywheel and the Mess's gantry to be drawn from their corners, found " + drawn);
        expect(level.getBlockEntity(world(site, CENTRE_X, ORRERY_Y, CENTRE_Z)) instanceof AtelierOrreryTile, "The Great Orrery has nothing to hang from");
        int light = level.getBrightness(LightLayer.BLOCK, world(site, CENTRE_X, GALLERY_FLOOR + 1, 98));
        expect(light < 4, "The Hall of Instruments' floor is lit to " + light + " before the Core powers it");
    }

    /** The gallery from the hub is open air over a floor all along its middle, from the hub's platform to the door's mouth. */
    private static void checkGallery(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        for (var leg : AtelierGallery.legs(site))
        {
            int length = Math.abs(leg.x1() - leg.x0()) + Math.abs(leg.z1() - leg.z0());
            for (int at = 0; at <= length; at++)
            {
                int x = leg.x0() + Integer.signum(leg.x1() - leg.x0()) * at;
                int z = leg.z0() + Integer.signum(leg.z1() - leg.z0()) * at;
                var floor = new BlockPos(x, UnderwayLevels.PLATFORM_FLOOR, z);
                expect(!level.getBlockState(floor).isAir(), "The gallery has no floor at " + floor);
                for (int y = 1; y <= 2; y++)
                    expect(level.getBlockState(floor.above(y)).isAir(), "The gallery is blocked at " + floor.above(y) + " by " + level.getBlockState(floor.above(y)));
            }
        }
    }

    /** The district over the atelier has no hatch, so nobody comes straight down into it. */
    private static void checkNoHatch(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        int y = DistrictPos.floorY(0);
        for (int z = 0; z < DistrictPos.SIZE; z += 2)
            for (int x = 0; x < DistrictPos.SIZE; x += 2)
            {
                var pos = new BlockPos(site.district().originX() + x, y, site.district().originZ() + z);
                expect(!level.getBlockState(pos).is(VoidHeartBlocks.UNDERWAY_HATCH), "A hatch lies over the atelier at " + pos);
            }
    }

    private static BlockPos world(AtelierSite site, int x, int y, int z)
    {
        return new BlockPos(site.worldX(x, z), UnderwayLevels.MIN_Y + y, site.worldZ(x, z));
    }

    /** Stands at a place of the plan and looks at another, both given as plan places with feet heights. */
    private static void shot(ClientGameTestContext context, TestSingleplayerContext world, AtelierSite site, String name, int x, int y, int z, int toX, int toY, int toZ)
    {
        world.getServer().runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(x, z) + 0.5, UnderwayLevels.MIN_Y + y, site.worldZ(x, z) + 0.5,
                site.worldX(toX, toZ) + 0.5, UnderwayLevels.MIN_Y + toY + 0.5, site.worldZ(toX, toZ) + 0.5));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot(TestScreenshotOptions.of("atelier-" + name).withSize(1280, 720));
    }

    /** The subtitle the HUD shows, which it keeps to itself. */
    private static Component subtitle(net.minecraft.client.Minecraft minecraft)
    {
        try
        {
            var field = net.minecraft.client.gui.Hud.class.getDeclaredField("subtitle");
            field.setAccessible(true);
            return (Component) field.get(minecraft.gui.hud);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("The HUD has no subtitle field", e);
        }
    }
}
