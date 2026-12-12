package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCacheTile;
import net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.Automaton;
import net.voxelindustry.voidheart.common.content.underway.security.EmbrasureGun;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.SentinelEye;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayUnitSpawner;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayCache;
import net.voxelindustry.voidheart.common.world.underway.UnderwayCanvas;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayMaterial;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnit;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnitKind;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What an armed fort gives: a section's locker stands sealed until its section is secured, then opens onto its loot, a supply crate opens at once,
 * a wrecked housing is stripped for rubrum once and only once its section is secured, a refitted machine wears its lit band and leaves shards,
 * a volatile one bursts a moment after it falls, and an Epiphany gives its insights.
 */
public class UnderwayLootClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int FEET = UnderwayLevels.ENTRY_FLOOR + 1;
    private static final int SEARCH = 12;
    private static final float KILL = 100_000;
    private static final ResourceKey<LootTable> CRATE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/underway_crate"));
    private static final ResourceKey<LootTable> ENTRY_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/underway_locker/entry"));

    /** A place in the world, with the step toward what it faces. */
    private record Spot(int x, int y, int z, int dx, int dz)
    {
        BlockPos block()
        {
            return new BlockPos(x, y, z);
        }

        Vec3 middle()
        {
            return new Vec3(x + 0.5, y + 0.5, z + 0.5);
        }
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            var fort = server.computeOnServer(minecraft -> findFort(VoidDaedalus.level(minecraft).getSeed()));
            var canvas = server.computeOnServer(minecraft -> paint(VoidDaedalus.level(minecraft).getSeed(), fort));
            var key = new UnderwaySecurity.Key(fort.pos().x(), fort.pos().z(), UnderwaySection.ENTRY);
            var frame = fort.frame();
            int footX = frame.x(fort.footAlong(), fort.footAcross());
            int footZ = frame.z(fort.footAlong(), fort.footAcross());
            aim(context, server, footX + 0.5, FEET, footZ + 0.5, footX + 4, FEET + 1, footZ + 0.5);
            int x0 = fort.pos().originX();
            int z0 = fort.pos().originZ();
            server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, () -> "The fort's units were not all posted: " + server.computeOnServer(minecraft -> missing(minecraft, fort)),
                    minecraft -> missing(minecraft, fort).isEmpty());
            System.out.println("[UnderwayLoot] fort " + fort.pos() + " " + fort.node() + ", caches " + fort.caches().size() + ", refitted units "
                    + fort.units().stream().filter(unit -> unit.refit() != null).count() + " of " + fort.units().size());

            var locker = sealedLocker(context, server, fort, canvas);
            crate(context, server, fort, canvas);
            bands(context, server, fort, canvas);
            volatileWreck(context, server, fort, canvas);
            var eye = guardedSalvage(context, server, fort, canvas, key);
            unsealed(context, server, fort, canvas, key, locker);
            salvage(context, server, fort, canvas, key, eye);
            epiphany(server);

            server.runCommand("execute in voidheart:daedalus run forceload remove all");
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Every cache of the plan stands where it was planned with its table, and the entry level's locker refuses a real click while its section is guarded. */
    private static Spot sealedLocker(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var cache : fort.caches())
            {
                var pos = spot(fort, cache).block();
                var state = level.getBlockState(pos);
                boolean locker = cache.kind() == UnderwayCache.Kind.LOCKER;
                expect(state.is(locker ? VoidHeartBlocks.UNDERWAY_LOCKER : VoidHeartBlocks.UNDERWAY_CRATE), "No " + cache.kind() + " at " + pos + ": " + state);
                expect(!locker || state.getValue(UnderwayLockerBlock.SEALED), "A locker stands open in a guarded section at " + pos);
                expect(level.getBlockEntity(pos) instanceof UnderwayCacheTile tile && tile.getLootTable() != null, "The " + cache.kind() + " at " + pos + " has no loot table");
            }
        });

        var locker = spot(fort, lockerOf(fort, UnderwaySection.ENTRY));
        server.runOnServer(minecraft ->
        {
            var tile = (UnderwayCacheTile) VoidDaedalus.level(minecraft).getBlockEntity(locker.block());
            expect(ENTRY_LOOT.equals(tile.getLootTable()), "The entry level's locker rolls " + tile.getLootTable());
        });
        var stand = before(canvas, locker, 2);
        aim(context, server, stand.x() + 0.5, stand.y(), stand.z() + 0.5, locker.x() + 0.5, locker.y() + 0.5, locker.z() + 0.5);
        context.takeScreenshot(TestScreenshotOptions.of("underway-locker-sealed").withSize(1280, 720));
        rightClick(context);
        String word = overlay(context);
        expect(word.contains("Sealed"), "No word that the locker is sealed, the overlay says: " + word);
        expect(!context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ContainerScreen), "A sealed locker opened");
        server.runOnServer(minecraft ->
        {
            var tile = (UnderwayCacheTile) VoidDaedalus.level(minecraft).getBlockEntity(locker.block());
            expect(tile.getLootTable() != null, "Trying a sealed locker rolled its loot");
        });
        return locker;
    }

    /** A supply crate opens on a real click whatever guards its section, onto what its table rolled. */
    private static void crate(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas)
    {
        Spot crate = null;
        Spot stand = null;
        for (var cache : fort.caches())
        {
            if (cache.kind() != UnderwayCache.Kind.CRATE || crate != null)
                continue;
            var spot = spot(fort, cache);
            var front = beforeOrNull(canvas, spot, 2);
            if (front != null)
            {
                crate = spot;
                stand = front;
            }
        }
        expect(crate != null, "No supply crate with room to stand before it");
        var at = crate;
        server.runOnServer(minecraft ->
        {
            var tile = (UnderwayCacheTile) VoidDaedalus.level(minecraft).getBlockEntity(at.block());
            expect(CRATE_LOOT.equals(tile.getLootTable()), "A supply crate rolls " + tile.getLootTable());
        });
        aim(context, server, stand.x() + 0.5, stand.y(), stand.z() + 0.5, crate.x() + 0.5, crate.y() + 0.5, crate.z() + 0.5);
        context.takeScreenshot(TestScreenshotOptions.of("underway-crate").withSize(1280, 720));
        rightClick(context);
        context.waitTicks(3);
        int held = held(context);
        expect(held > 0, held < 0 ? "A supply crate did not open" : "A supply crate opened empty");
        context.takeScreenshot(TestScreenshotOptions.of("underway-crate-open").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
    }

    /** A refitted machine wears a lit teal band round it, seen from either side. */
    private static void bands(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas)
    {
        var run = openRun(canvas, fort, 5);
        int dx = run.dx();
        int dz = run.dz();
        // Each refitted walker in turn in the middle of a clear straight, facing back along it, seen from before and behind
        var refitted = new Vec3(run.x() + 0.5 + dx * 2, FEET, run.z() + 0.5 + dz * 2);
        float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
        record Walker(String name, EntityType<? extends Mob> type, double eye) {}
        // The Automaton last, kept for the sweep
        for (var walker : List.of(new Walker("mantlet", VoidHeartEntities.MANTLET, 1.0), new Walker("ram-cart", VoidHeartEntities.RAM_CART, 0.5),
                new Walker("automaton", VoidHeartEntities.AUTOMATON, 1.0)))
        {
            server.runOnServer(minecraft -> stage(VoidDaedalus.level(minecraft), walker.type(), refitted, yaw, EliteAffix.OVERDRIVEN));
            context.waitTicks(10);
            expectClient(context, "The client does not know the staged " + walker.name() + " is refitted", minecraft -> minecraft.level.getEntitiesOfClass(Mob.class,
                    new AABB(refitted, refitted).inflate(0.5, 2, 0.5), entity -> true).stream().anyMatch(EliteMobs::isElite));
            aim(context, server, run.x() + 0.5, FEET, run.z() + 0.5, refitted.x, FEET + walker.eye(), refitted.z);
            context.takeScreenshot(TestScreenshotOptions.of("underway-refit-band-" + walker.name() + "-front").withSize(1280, 720));
            aim(context, server, run.x() + 0.5 + dx * 4, FEET, run.z() + 0.5 + dz * 4, refitted.x, FEET + walker.eye(), refitted.z);
            context.takeScreenshot(TestScreenshotOptions.of("underway-refit-band-" + walker.name() + "-back").withSize(1280, 720));
            if (!walker.name().equals("automaton"))
                server.runOnServer(minecraft -> staged(minecraft).forEach(Entity::discard));
        }

        // Close by and frozen, stepping round it, where a band that fights the model or flickers would show
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            double angle = step * 0.12;
            double cx = refitted.x + (dx * Math.cos(angle) - dz * Math.sin(angle)) * -1.9;
            double cz = refitted.z + (dz * Math.cos(angle) + dx * Math.sin(angle)) * -1.9;
            aim(context, server, cx, FEET, cz, refitted.x, FEET + 0.8, refitted.z);
            context.takeScreenshot(TestScreenshotOptions.of("underway-refit-band-sweep-" + step).withSize(1280, 720));
        }
        server.runCommand("tick unfreeze");

        // A refitted gun in its slit, if the fort has one on the entry level
        for (var unit : fort.units())
        {
            if (unit.kind() != UnderwayUnitKind.EMBRASURE_GUN || unit.section() != UnderwaySection.ENTRY || unit.refit() == null)
                continue;
            var gun = spot(fort, unit.along(), unit.y(), unit.across(), unit.faceAlong(), unit.faceAcross());
            var front = beforeOrNull(canvas, new Spot(gun.x(), FEET, gun.z(), gun.dx(), gun.dz()), 3);
            if (front == null)
                continue;
            server.runOnServer(minecraft -> expect(EliteMobs.isElite(at(minecraft, EmbrasureGun.class, gun)), "A gun planned refitted was posted plain"));
            aim(context, server, front.x() + 0.5, FEET, front.z() + 0.5, gun.x() + 0.5, gun.y() + 0.5, gun.z() + 0.5);
            context.takeScreenshot(TestScreenshotOptions.of("underway-refit-band-embrasure").withSize(1280, 720));
            break;
        }

        server.runOnServer(minecraft -> staged(minecraft).forEach(Entity::discard));
    }

    /** A volatile machine leaves its shards as it falls, then bursts, hurting what stands by it. */
    private static void volatileWreck(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas)
    {
        var run = openRun(canvas, fort, 5);
        var at = new Vec3(run.x() + 0.5 + run.dx() * 2, FEET, run.z() + 0.5 + run.dz() * 2);
        var by = at.add(run.dx() * 1.5, 0, run.dz() * 1.5);
        aim(context, server, run.x() + 0.5, FEET, run.z() + 0.5, at.x, FEET + 1, at.z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var machine = stage(level, VoidHeartEntities.AUTOMATON, at, 0, EliteAffix.VOLATILE);
            var victim = stage(level, EntityTypes.ZOMBIE, by, 0, null);
            victim.setPersistenceRequired();
            machine.hurtServer(level, level.damageSources().genericKill(), KILL);
        });
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var shards = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(3), item -> item.getItem().is(VoidHeartItems.RUBRUM_SHARD));
            int count = shards.stream().mapToInt(item -> item.getItem().getCount()).sum();
            expect(count >= UnderwayBalance.REFIT_SHARDS_MIN && count <= UnderwayBalance.REFIT_SHARDS_MAX, "A wrecked refit should leave 1 or 2 rubrum shards, left " + count);
            shards.forEach(Entity::discard);
            var victim = zombie(minecraft, by);
            expect(victim.getHealth() == victim.getMaxHealth(), "The volatile wreck burst at once");
        });
        context.takeScreenshot(TestScreenshotOptions.of("underway-volatile-hiss").withSize(1280, 720));
        context.waitTicks(UnderwayBalance.VOLATILE_FUSE_TICKS + 5);
        server.runOnServer(minecraft ->
        {
            var victim = zombie(minecraft, by);
            expect(victim == null || victim.getHealth() < victim.getMaxHealth(), "The volatile wreck's burst did not hurt the zombie beside it");
            if (victim != null)
                victim.discard();
        });
    }

    /** A wrecked housing gives nothing while its section is guarded. */
    private static Spot guardedSalvage(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas, UnderwaySecurity.Key key)
    {
        var eye = eye(fort, canvas);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var unit = at(minecraft, SentinelEye.class, eye);
            unit.hurtServer(level, level.damageSources().genericKill(), KILL);
        });
        waitFor(context, server, 40, "The eye was not counted a wreck", minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isDestroyed(key, index(fort, eye)));
        var stand = before(canvas, new Spot(eye.x(), FEET, eye.z(), eye.dx(), eye.dz()), 2);
        aim(context, server, stand.x() + 0.5, FEET, stand.z() + 0.5, eye.x() + 0.5, eye.y() + 0.5, eye.z() + 0.5);
        server.runOnServer(minecraft -> clearItems(VoidDaedalus.level(minecraft), eye.block()));
        rightClick(context);
        String word = overlay(context);
        expect(word.contains("guarded"), "No word that the wreck can't be stripped while its section is guarded, the overlay says: " + word);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(shardsNear(level, eye.block()) == 0, "A wreck was stripped in a guarded section");
            expect(!UnderwaySecurity.of(level).isStripped(key, index(fort, eye)), "A wreck counts as stripped in a guarded section");
        });
        return eye;
    }

    /** Once every unit of the section is a wreck its locker's lamp goes out and it opens onto its loot. */
    private static void unsealed(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas, UnderwaySecurity.Key key, Spot locker)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var unit : units(level, fort, MountedUnit.class))
                unit.hurtServer(level, level.damageSources().genericKill(), KILL);
            for (var machine : units(level, fort, SecurityMob.class))
                machine.hurtServer(level, level.damageSources().genericKill(), KILL);
        });
        waitFor(context, server, 100, "The entry level is not secured", minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isSecured(VoidDaedalus.level(minecraft), key));
        waitFor(context, server, 60, "The locker did not unseal once its section was secured",
                minecraft -> !VoidDaedalus.level(minecraft).getBlockState(locker.block()).getValue(UnderwayLockerBlock.SEALED));
        var stand = before(canvas, locker, 2);
        aim(context, server, stand.x() + 0.5, stand.y(), stand.z() + 0.5, locker.x() + 0.5, locker.y() + 0.5, locker.z() + 0.5);
        context.takeScreenshot(TestScreenshotOptions.of("underway-locker-open").withSize(1280, 720));
        rightClick(context);
        context.waitTicks(3);
        int held = held(context);
        expect(held > 0, held < 0 ? "An unsealed locker did not open" : "An unsealed locker opened empty");
        context.takeScreenshot(TestScreenshotOptions.of("underway-locker-loot").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var tile = (UnderwayCacheTile) VoidDaedalus.level(minecraft).getBlockEntity(locker.block());
            expect(tile.getLootTable() == null && !tile.isEmpty(), "The locker's loot was not rolled into it");
        });
    }

    /** Once the section is secured, the wreck gives up its rubrum, and only once. */
    private static void salvage(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas, UnderwaySecurity.Key key, Spot eye)
    {
        var stand = before(canvas, new Spot(eye.x(), FEET, eye.z(), eye.dx(), eye.dz()), 2);
        aim(context, server, stand.x() + 0.5, FEET, stand.z() + 0.5, eye.x() + 0.5, eye.y() + 0.5, eye.z() + 0.5);
        rightClick(context);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            int shards = shardsNear(level, eye.block());
            expect(shards >= UnderwayBalance.SALVAGE_SHARDS_MIN && shards <= UnderwayBalance.SALVAGE_SHARDS_MAX, "Stripping a wreck should give 1 or 2 rubrum shards, gave " + shards);
            expect(UnderwaySecurity.of(level).isStripped(key, index(fort, eye)), "The stripped wreck was not remembered");
            clearItems(level, eye.block());
        });
        rightClick(context);
        context.waitTicks(2);
        String word = overlay(context);
        expect(word.contains("Nothing worth taking"), "No word that the wreck was already stripped, the overlay says: " + word);
        server.runOnServer(minecraft -> expect(shardsNear(VoidDaedalus.level(minecraft), eye.block()) == 0, "A wreck was stripped twice"));
    }

    /** An Epiphany gives between ten and fourteen insights. */
    private static void epiphany(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            int before = Knowledge.of(minecraft, player.getUUID()).getInsights();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.EPIPHANY));
            VoidHeartItems.EPIPHANY.use(player.level(), player, InteractionHand.MAIN_HAND);
            int gained = Knowledge.of(minecraft, player.getUUID()).getInsights() - before;
            expect(gained >= 10 && gained <= 14, "An Epiphany should give 10 to 14 insights, gave " + gained);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
    }

    /** @return the nearest dry station with a locker and a sentinel eye on its entry level and a supply crate, one with a refitted gun on the entry level if any is near */
    private static UnderwayFort findFort(long seed)
    {
        UnderwayFort fallback = null;
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.node() != UnderwayNode.STATION || fort.ruin() != UnderwayRuin.DRY)
                        continue;
                    boolean locker = fort.caches().stream().anyMatch(cache -> cache.kind() == UnderwayCache.Kind.LOCKER && cache.section() == UnderwaySection.ENTRY);
                    boolean crate = fort.caches().stream().anyMatch(cache -> cache.kind() == UnderwayCache.Kind.CRATE);
                    boolean eye = fort.units().stream().anyMatch(unit -> unit.kind() == UnderwayUnitKind.SENTINEL_EYE && unit.section() == UnderwaySection.ENTRY);
                    if (!locker || !crate || !eye)
                        continue;
                    if (fort.units().stream().anyMatch(unit -> unit.kind() == UnderwayUnitKind.EMBRASURE_GUN && unit.section() == UnderwaySection.ENTRY && unit.refit() != null))
                        return fort;
                    if (fallback == null)
                        fallback = fort;
                }
            }
        }
        expect(fallback != null, "No dry station with a locker, an eye and a crate within " + SEARCH + " districts");
        return fallback;
    }

    private static UnderwayCache lockerOf(UnderwayFort fort, UnderwaySection section)
    {
        return fort.caches().stream().filter(cache -> cache.kind() == UnderwayCache.Kind.LOCKER && cache.section() == section).findFirst().orElseThrow();
    }

    /** @return a sentinel eye of the entry level with a place to stand before it */
    private static Spot eye(UnderwayFort fort, UnderwayCanvas canvas)
    {
        for (var unit : fort.units())
        {
            if (unit.kind() != UnderwayUnitKind.SENTINEL_EYE || unit.section() != UnderwaySection.ENTRY)
                continue;
            var spot = spot(fort, unit.along(), unit.y(), unit.across(), unit.faceAlong(), unit.faceAcross());
            if (beforeOrNull(canvas, new Spot(spot.x(), FEET, spot.z(), spot.dx(), spot.dz()), 2) != null)
                return spot;
        }
        throw new AssertionError("No sentinel eye on the entry level with room to stand before it");
    }

    private static int index(UnderwayFort fort, Spot unit)
    {
        var frame = fort.frame();
        var units = fort.units();
        for (int index = 0; index < units.size(); index++)
        {
            var planned = units.get(index);
            if (planned.y() == unit.y() && frame.x(planned.along(), planned.across()) == unit.x() && frame.z(planned.along(), planned.across()) == unit.z())
                return index;
        }
        throw new AssertionError("No unit of the plan at " + unit.block());
    }

    /**
     * @param fort the fort whose hatch foot to look near
     * @return the start of a straight of the entry level clear for a few blocks and a block either side, with the step along it
     */
    private static Spot openRun(UnderwayCanvas canvas, UnderwayFort fort, int length)
    {
        int originX = fort.pos().originX();
        int originZ = fort.pos().originZ();
        Spot best = null;
        double bestReach = Double.MAX_VALUE;
        int footX = fort.frame().x(fort.footAlong(), fort.footAcross());
        int footZ = fort.frame().z(fort.footAlong(), fort.footAcross());
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int x = originX; x < originX + DistrictPos.SIZE; x++)
        {
            for (int z = originZ; z < originZ + DistrictPos.SIZE; z++)
            {
                for (int[] step : steps)
                {
                    boolean clear = true;
                    for (int along = 0; along < length && clear; along++)
                    {
                        int cx = x + step[0] * along;
                        int cz = z + step[1] * along;
                        clear = standable(canvas, cx, FEET, cz) && standable(canvas, cx - step[1], FEET, cz + step[0]) && standable(canvas, cx + step[1], FEET, cz - step[0]);
                    }
                    double reach = Math.hypot(x - footX, z - footZ);
                    // Clear of the hatch foot itself, where the stairs come down
                    if (clear && reach >= 4 && reach < bestReach)
                    {
                        best = new Spot(x, FEET, z, step[0], step[1]);
                        bestReach = reach;
                    }
                }
            }
        }
        expect(best != null, "No clear straight of " + length + " blocks on the entry level");
        return best;
    }

    private static <T extends Mob> T stage(ServerLevel level, EntityType<T> type, Vec3 at, float yaw, EliteAffix refit)
    {
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setNoAi(true);
        mob.addTag("underway_loot_staged");
        if (refit != null)
            EliteMobs.make(mob, refit);
        level.addFreshEntity(mob);
        return mob;
    }

    private static List<Entity> staged(MinecraftServer minecraft)
    {
        var level = VoidDaedalus.level(minecraft);
        var found = new java.util.ArrayList<Entity>();
        level.getAllEntities().forEach(entity ->
        {
            if (entity.entityTags().contains("underway_loot_staged"))
                found.add(entity);
        });
        return found;
    }

    private static net.minecraft.world.entity.monster.zombie.Zombie zombie(MinecraftServer minecraft, Vec3 at)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new AABB(at, at).inflate(3), Entity::isAlive).stream().findFirst().orElse(null);
    }

    /** @return how many items the open container's own slots hold, or -1 when no container is open */
    private static int held(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            if (!(minecraft.gui.screen() instanceof ContainerScreen screen))
                return -1;
            var container = screen.getMenu().getContainer();
            int count = 0;
            for (int slot = 0; slot < container.getContainerSize(); slot++)
                count += container.getItem(slot).getCount();
            return count;
        });
    }

    private static int shardsNear(ServerLevel level, BlockPos pos)
    {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), item -> item.getItem().is(VoidHeartItems.RUBRUM_SHARD)).stream()
                .mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static void clearItems(ServerLevel level, BlockPos pos)
    {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), Entity::isAlive).forEach(Entity::discard);
    }

    private static UnderwayCanvas paint(long seed, UnderwayFort fort)
    {
        var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
        canvas.reset(fort.pos().originX(), fort.pos().originZ());
        UnderwayPlans.paint(seed, canvas);
        return canvas;
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(5);
    }

    private static boolean standable(UnderwayCanvas canvas, int x, int y, int z)
    {
        return canvas.get(x, y, z) == UnderwayMaterial.AIR && canvas.get(x, y + 1, z) == UnderwayMaterial.AIR && canvas.propAt(x, y, z) == null && canvas.propAt(x, y + 1, z) == null
                && !canvas.get(x, y - 1, z).isOpen();
    }

    private static Spot before(UnderwayCanvas canvas, Spot hung, int steps)
    {
        var stand = beforeOrNull(canvas, hung, steps);
        expect(stand != null, "Nowhere to stand before " + hung);
        return stand;
    }

    /** @return a place to stand in front of something against a wall, level with its foot, or null */
    private static Spot beforeOrNull(UnderwayCanvas canvas, Spot hung, int steps)
    {
        for (int step = steps; step >= 1; step--)
        {
            if (standable(canvas, hung.x() + hung.dx() * step, hung.y(), hung.z() + hung.dz() * step))
                return new Spot(hung.x() + hung.dx() * step, hung.y(), hung.z() + hung.dz() * step, 0, 0);
        }
        return null;
    }

    private static Spot spot(UnderwayFort fort, UnderwayCache cache)
    {
        return spot(fort, cache.along(), cache.y(), cache.across(), cache.faceAlong(), cache.faceAcross());
    }

    private static Spot spot(UnderwayFort fort, int along, int y, int across, int faceAlong, int faceAcross)
    {
        var frame = fort.frame();
        int x = frame.x(along, across);
        int z = frame.z(along, across);
        return new Spot(x, y, z, frame.x(along + faceAlong, across + faceAcross) - x, frame.z(along + faceAlong, across + faceAcross) - z);
    }

    /** @return the units of the plan that no entity of the right kind stands for */
    private static List<UnderwayUnit> missing(MinecraftServer minecraft, UnderwayFort fort)
    {
        var level = VoidDaedalus.level(minecraft);
        var frame = fort.frame();
        return fort.units().stream().filter(unit ->
        {
            double x = frame.x(unit.along(), unit.across()) + 0.5;
            double z = frame.z(unit.along(), unit.across()) + 0.5;
            double y = unit.y() + UnderwayUnitSpawner.heightInBlock(unit);
            return level.getEntities(UnderwayUnitSpawner.type(unit.kind()), new AABB(x, y, z, x, y, z).inflate(0.4, 0.3, 0.4), Entity::isAlive).isEmpty();
        }).toList();
    }

    /** @return the living units of a kind posted on the fort's entry level, wherever they have walked to since */
    private static <T extends Entity> List<T> units(ServerLevel level, UnderwayFort fort, Class<T> kind)
    {
        int x = fort.pos().originX();
        int z = fort.pos().originZ();
        return level.getEntitiesOfClass(kind, new AABB(x, UnderwayLevels.MIN_Y, z, x + DistrictPos.SIZE, UnderwayLevels.TOP_Y, z + DistrictPos.SIZE), entity ->
        {
            var link = entity instanceof MountedUnit mounted ? mounted.link() : ((SecurityMob) entity).link();
            return entity.isAlive() && link.isPosted() && link.key().section() == UnderwaySection.ENTRY;
        });
    }

    private static <T extends Entity> T at(MinecraftServer minecraft, Class<T> kind, Spot spot)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(kind, new AABB(spot.block()).inflate(0.2, 0.8, 0.2), Entity::isAlive);
        expect(!found.isEmpty(), "No " + kind.getSimpleName() + " at " + spot.block());
        return found.getFirst();
    }
}
