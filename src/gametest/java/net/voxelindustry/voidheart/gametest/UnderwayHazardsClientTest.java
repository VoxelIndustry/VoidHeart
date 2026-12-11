package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.underway.CookOff;
import net.voxelindustry.voidheart.common.content.underway.UnderwayBlasts;
import net.voxelindustry.voidheart.common.content.underway.SteamClouds;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayCanvas;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRoomKind;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Underway's hazards on real blocks of a real fort. A magazine's cell cases are written armed; an arrow, a blast, TNT or a bolt that misses cooks one, which glows and whines for 1.5 s, then
 * goes up, hurting and setting alight what stands near and cooking the cases around it, so a chain runs along the racks. Broken while cooking it is defused and drops nothing, water keeps it from
 * cooking and quenches it, and a case set down by a player never cooks and is carried off. The steam mains of the living level burst into scalding steam that blinds the fort's lenses, unless
 * their valve is turned.
 */
public class UnderwayHazardsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SEARCH = 12;
    private static final int CHAIN_TIMEOUT_TICKS = 240;
    private static final String TAG = "underway_hazards_staged";
    /** How long after a burst the lenses are checked: past the first of the steam's blinding passes. */
    private static final int BLIND_CHECK_TICKS = 8;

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
            var magazines = magazines(fort, canvas);
            expect(magazines.size() >= 6, "The station under " + fort.pos() + " has only " + magazines.size() + " magazines with cases");
            // Over the largest magazine, so its chunks load first
            var over = Vec3.atBottomCenterOf(magazines.getFirst().getFirst()).add(0, 1, 0);
            aim(context, server, over.x, over.y, over.z, over.x + 2, over.y, over.z);
            int x0 = fort.pos().originX();
            int z0 = fort.pos().originZ();
            server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The magazines were not written", minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                return magazines.stream().allMatch(room -> room.stream().allMatch(pos -> level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof UnderwayCellBlock));
            });
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                for (var room : magazines)
                    for (var pos : room)
                        expect(level.getBlockState(pos).getValue(UnderwayCellBlock.ARMED), "The fort's case at " + pos.toShortString() + " was written unarmed");
            });
            System.out.println("[UnderwayHazards] station " + fort.pos() + ", " + magazines.size() + " magazines holding " + magazines.stream().mapToInt(List::size).sum() + " cases");

            chain(context, server, magazines.get(0), magazines.get(1));
            defuse(context, server, magazines.get(2));
            water(context, server, magazines.get(3));
            causes(context, server, magazines.get(4), magazines.get(5));
            steam(context, server, fort);

            server.runCommand("tick unfreeze");
            server.runCommand("execute in voidheart:daedalus run forceload remove all");
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** An arrow sets a case off; it glows and whines through its tell, goes up, hurts and burns what stands by, and the chain runs through its magazine and no further. */
    private static void chain(ClientGameTestContext context, TestServerContext server, List<BlockPos> room, List<BlockPos> elsewhere)
    {
        var target = mostCrowded(room);
        var stand = server.computeOnServer(minecraft -> standBefore(VoidDaedalus.level(minecraft), target));
        expect(stand != null, "Nowhere to stand before the case at " + target.toShortString());
        var middle = Vec3.atCenterOf(target);
        aim(context, server, stand.x, stand.y, stand.z, middle.x, middle.y - 0.2, middle.z);

        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
            var eye = player.getEyePosition();
            arrow.setPos(eye.x, eye.y, eye.z);
            arrow.setOwner(player);
            var way = middle.add(0, -0.2, 0).subtract(eye);
            arrow.shoot(way.x, way.y, way.z, 2.0F, 0);
            level.addFreshEntity(arrow);
        });
        waitFor(context, server, 40, "No case in the magazine started cooking when the arrow struck", minecraft -> cooking(minecraft, room) != null);
        var lit = server.computeOnServer(minecraft -> cooking(minecraft, room));
        long started = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
        System.out.println("[UnderwayHazards] the arrow aimed at " + target.toShortString() + " cooked " + lit.toShortString());

        // Two zombies stand by: one close enough to die of it, one at the edge of its reach to be hurt and set alight
        var victims = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var near = floorAround(level, lit, 1.0, 1.9);
            var far = floorAround(level, lit, 2.2, 2.9);
            var placed = new ArrayList<Vec3>();
            if (near != null)
                placed.add(stage(level, near).position());
            if (far != null)
                placed.add(stage(level, far).position());
            return placed;
        });
        System.out.println("[UnderwayHazards] victims at " + victims);

        server.runCommand("effect clear @a");
        server.runCommand("tick freeze");
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("underway-cook-tell").withSize(1280, 720));
        server.runCommand("tick unfreeze");
        waitFor(context, server, 40, "The case never reached the last stage of its tell", minecraft ->
        {
            var state = VoidDaedalus.level(minecraft).getBlockState(lit);
            return !(state.getBlock() instanceof UnderwayCellBlock) || state.getValue(UnderwayCellBlock.COOK) == UnderwayBalance.COOK_STAGES;
        });
        server.runCommand("tick freeze");
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("underway-cook-hot").withSize(1280, 720));
        // Back from the rack, to watch the chain run along it
        var back = server.computeOnServer(minecraft -> backFrom(VoidDaedalus.level(minecraft), stand, lit));
        aim(context, server, back.x, back.y, back.z, lit.getX() + 0.5, lit.getY() + 0.3, lit.getZ() + 0.5);
        server.runCommand("tick unfreeze");

        // Every case's burst, by game time, as the chain runs
        var bursts = new HashMap<BlockPos, Long>();
        boolean checkedVictims = false;
        boolean shotChain = false;
        for (int tick = 0; tick < CHAIN_TIMEOUT_TICKS; tick++)
        {
            var gone = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var now = new HashMap<BlockPos, Long>();
                for (var pos : room)
                    if (!(level.getBlockState(pos).getBlock() instanceof UnderwayCellBlock))
                        now.put(pos, level.getGameTime());
                return now;
            });
            gone.forEach(bursts::putIfAbsent);
            if (!checkedVictims && bursts.containsKey(lit))
            {
                checkedVictims = true;
                server.runOnServer(minecraft ->
                {
                    var level = VoidDaedalus.level(minecraft);
                    var staged = level.getEntitiesOfClass(Zombie.class, new AABB(lit).inflate(4), zombie -> zombie.entityTags().contains(TAG));
                    var report = new StringBuilder();
                    for (var at : victims)
                    {
                        var zombie = level.getEntitiesOfClass(Zombie.class, new AABB(at, at).inflate(0.3), body -> body.entityTags().contains(TAG)).stream().findFirst().orElse(null);
                        double away = at.add(0, 0.95, 0).distanceTo(Vec3.atCenterOf(lit));
                        report.append(String.format("%.2f away: %s; ", away, zombie == null ? "killed" : zombie.getHealth() + " health, burning " + zombie.isOnFire()));
                        expect(zombie == null || zombie.getHealth() < zombie.getMaxHealth() && zombie.isOnFire(), "A zombie " + away + " from the burst was neither killed nor hurt and set alight");
                    }
                    System.out.println("[UnderwayHazards] burst: " + report + staged.size() + " still standing");
                });
            }
            if (!shotChain && bursts.size() >= 3)
            {
                shotChain = true;
                context.takeScreenshot(TestScreenshotOptions.of("underway-cook-chain").withSize(1280, 720));
            }
            if (bursts.size() == room.size())
                break;
            context.waitTicks(1);
        }
        expect(bursts.containsKey(lit), "The case the arrow cooked never went up");
        long tell = bursts.get(lit) - started;
        expect(tell >= CookOff.fuse(1) - 4 && tell <= CookOff.fuse(1) + 4, "The case's tell lasted " + tell + " ticks, not about " + CookOff.fuse(1));
        // The cases in reach of the first all go, and the chain is planned to reach the rest of the room
        var plan = CookOff.chain(room.stream().map(pos -> new int[] { pos.getX(), pos.getY(), pos.getZ() }).toList(), room.indexOf(lit));
        var timeline = new StringBuilder();
        for (int index = 0; index < room.size(); index++)
        {
            var pos = room.get(index);
            Long at = bursts.get(pos);
            timeline.append(pos.toShortString()).append(" planned ").append(plan[index] < 0 ? "never" : "+" + plan[index]).append(", went ")
                    .append(at == null ? "never" : "+" + (at - started)).append("; ");
            if (pos.distSqr(lit) <= 1.0)
                expect(at != null, "The case beside the first, at " + pos.toShortString() + ", never went up");
        }
        System.out.println("[UnderwayHazards] chain through " + room.size() + " cases: " + timeline);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : elsewhere)
                expect(level.getBlockState(pos).getValue(UnderwayCellBlock.COOK) == 0, "A case in another magazine, at " + pos.toShortString() + ", cooked");
            clearStaged(level, lit);
        });
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
    }

    /** A cooking case broken by hand is defused: it drops nothing and nothing goes up. */
    private static void defuse(ClientGameTestContext context, TestServerContext server, List<BlockPos> room)
    {
        var target = mostCrowded(room);
        var stand = server.computeOnServer(minecraft -> standBefore(VoidDaedalus.level(minecraft), target));
        expect(stand != null, "Nowhere to stand before the case at " + target.toShortString());
        var middle = Vec3.atCenterOf(target);
        aim(context, server, stand.x, stand.y, stand.z, middle.x, middle.y, middle.z);
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            expect(UnderwayCellBlock.cook(level, target, 1), "The case at " + target.toShortString() + " would not cook");
        });
        context.waitTicks(8);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(target).getValue(UnderwayCellBlock.COOK) > 0, "The case stopped cooking before it was broken");
            player(minecraft).gameMode.destroyBlock(target);
            expect(level.getBlockState(target).isAir(), "Breaking the cooking case did not take it away");
        });
        context.waitTicks(UnderwayBalance.COOK_STAGES * UnderwayBalance.COOK_STAGE_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(3), item -> item.getItem().is(VoidHeartBlocks.underwayProp(UnderwayProp.CELL_CASES).asItem())
                    || item.getItem().is(VoidHeartBlocks.underwayProp(UnderwayProp.CELL_RACK).asItem()));
            expect(dropped.isEmpty(), "A defused case dropped " + (dropped.isEmpty() ? "" : dropped.getFirst().getItem()));
            for (var pos : room)
            {
                if (pos.equals(target))
                    continue;
                var state = level.getBlockState(pos);
                expect(state.getBlock() instanceof UnderwayCellBlock && state.getValue(UnderwayCellBlock.COOK) == 0, "A case beside the defused one, at " + pos.toShortString() + ", cooked or went up");
            }
            player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        server.runCommand("gamemode creative @a");
    }

    /** Water against a case keeps it from cooking, and water poured on a cooking one quenches it. */
    private static void water(ClientGameTestContext context, TestServerContext server, List<BlockPos> room)
    {
        var target = mostCrowded(room);
        var stand = server.computeOnServer(minecraft -> standBefore(VoidDaedalus.level(minecraft), target));
        expect(stand != null, "Nowhere to stand before the case at " + target.toShortString());
        var middle = Vec3.atCenterOf(target);
        aim(context, server, stand.x, stand.y, stand.z, middle.x, middle.y, middle.z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(level.getBlockState(target.above()).isAir(), "Something stands on the case at " + target.toShortString());
            level.setBlockAndUpdate(target.above(), Blocks.WATER.defaultBlockState());
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(!UnderwayCellBlock.cook(level, target, 1), "A case under water started to cook");
            expect(level.getBlockState(target).getValue(UnderwayCellBlock.COOK) == 0, "A case under water is cooking");
        });
        context.waitTicks(6);
        context.takeScreenshot(TestScreenshotOptions.of("underway-cook-drowned").withSize(1280, 720));
        drain(server, target);
        context.waitTicks(4);
        server.runOnServer(minecraft -> expect(UnderwayCellBlock.cook(VoidDaedalus.level(minecraft), target, 1), "The drained case would not cook"));
        context.waitTicks(4);
        server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).setBlockAndUpdate(target.above(), Blocks.WATER.defaultBlockState()));
        waitFor(context, server, UnderwayBalance.COOK_STAGE_TICKS + 2, "Water poured on a cooking case did not quench it by its next stage",
                minecraft -> VoidDaedalus.level(minecraft).getBlockState(target).getValue(UnderwayCellBlock.COOK) == 0);
        drain(server, target);
        context.waitTicks(UnderwayBalance.COOK_STAGES * UnderwayBalance.COOK_STAGE_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            var state = VoidDaedalus.level(minecraft).getBlockState(target);
            expect(state.getBlock() instanceof UnderwayCellBlock && state.getValue(UnderwayCellBlock.COOK) == 0, "The quenched case went on to cook or go up");
        });
    }

    /** A blast, TNT and a bolt that misses each cook a case, from the start of its tell; a case set down by a player answers none of them and is carried off. */
    private static void causes(ClientGameTestContext context, TestServerContext server, List<BlockPos> room, List<BlockPos> other)
    {
        var sorted = new ArrayList<>(room);
        sorted.sort(Comparator.comparingInt((BlockPos pos) -> pos.getX()).thenComparingInt(pos -> pos.getZ()));
        var blasted = sorted.getFirst();
        var shot = sorted.getLast();
        var stand = server.computeOnServer(minecraft -> standBefore(VoidDaedalus.level(minecraft), blasted));
        expect(stand != null, "Nowhere to stand before the case at " + blasted.toShortString());
        aim(context, server, stand.x, stand.y, stand.z, blasted.getX() + 0.5, blasted.getY() + 0.5, blasted.getZ() + 0.5);

        // A blast, as a shell or a Sapper's: the case starts its whole tell
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var at = stand.add(0, 1, 0);
            UnderwayBlasts.blast(level, at, at.distanceTo(Vec3.atCenterOf(blasted)) + 0.5);
            var state = level.getBlockState(blasted);
            expect(state.getValue(UnderwayCellBlock.COOK) == 1, "A blast cooked the case at stage " + state.getValue(UnderwayCellBlock.COOK) + ", not from the start of its tell");
            for (var pos : room)
                level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(UnderwayCellBlock.COOK, 0));
        });

        // A bolt that misses everyone strikes the case it stops against
        var boltFrom = server.computeOnServer(minecraft -> standBefore(VoidDaedalus.level(minecraft), shot));
        expect(boltFrom != null, "Nowhere to stand before the case at " + shot.toShortString());
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var gunner = stage(level, boltFrom);
            var muzzle = boltFrom.add(0, 1.2, 0);
            UnderwayShots.fire(level, gunner, muzzle, Vec3.atCenterOf(shot).add(0, -0.2, 0), 24, 0.1, 4);
            // It may stop against a case in front of the one aimed at
            var struck = cooking(minecraft, room);
            expect(struck != null && level.getBlockState(struck).getValue(UnderwayCellBlock.COOK) == 1, "A missed bolt did not cook the case it struck");
            clearStaged(level, shot);
            for (var pos : room)
                level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(UnderwayCellBlock.COOK, 0));
        });

        // TNT: an armed case cooks rather than being blown apart
        var tntTarget = mostCrowded(other);
        var tntAt = server.computeOnServer(minecraft -> floorAround(VoidDaedalus.level(minecraft), tntTarget, 1.5, 2.9));
        expect(tntAt != null, "No floor beside the case at " + tntTarget.toShortString() + " to set TNT on");
        server.runCommand("execute in voidheart:daedalus run summon minecraft:tnt " + tntAt.x + " " + tntAt.y + " " + tntAt.z + " {fuse:0}");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var state = VoidDaedalus.level(minecraft).getBlockState(tntTarget);
            expect(state.getBlock() instanceof UnderwayCellBlock && state.getValue(UnderwayCellBlock.COOK) > 0, "TNT beside an armed case did not cook it: " + state);
        });

        // A case set down by a player never cooks, and is carried off when broken
        var placed = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var spot = floorAround(level, blasted, 1.0, 3.0);
            var pos = spot == null ? BlockPos.containing(stand) : BlockPos.containing(spot);
            level.setBlockAndUpdate(pos, VoidHeartBlocks.underwayProp(UnderwayProp.CELL_CASES).defaultBlockState());
            UnderwayBlasts.blast(level, Vec3.atCenterOf(pos).add(0, 0.6, 0), 2);
            UnderwayBlasts.shot(level, pos);
            var state = level.getBlockState(pos);
            expect(!state.getValue(UnderwayCellBlock.ARMED) && state.getValue(UnderwayCellBlock.COOK) == 0, "A case set down by a player cooked: " + state);
            return pos;
        });
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            player(minecraft).gameMode.destroyBlock(placed);
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(placed).inflate(2), item -> item.getItem().is(VoidHeartBlocks.underwayProp(UnderwayProp.CELL_CASES).asItem()))
                    .size();
            expect(dropped == 1, "A broken unarmed case dropped " + dropped + " cases");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(placed).inflate(4), Entity::isAlive).forEach(Entity::discard);
            player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        server.runCommand("gamemode creative @a");
        context.waitTicks(UnderwayBalance.COOK_STAGES * UnderwayBalance.COOK_STAGE_TICKS + 40);
    }

    /**
     * The steam mains of the living level: cold while it is dark, under pressure once it has power. An arrow ruptures a run, which shudders with its gauge spinning, then bursts where it was struck:
     * the steam scalds through netherite, blinds the lenses in it and those watching through it, and hides what stands behind it; afterwards the run is spent. A valve wheel turned shuts a run even
     * while it shudders, and opens it again; a blow and a blast rupture one too, and the mains go cold again with the power.
     */
    private static void steam(ClientGameTestContext context, TestServerContext server, UnderwayFort fort)
    {
        var runs = server.computeOnServer(minecraft -> mainRuns(VoidDaedalus.level(minecraft), fort));
        expect(runs.size() >= 4, "Only " + runs.size() + " runs of main far enough apart in the galleries of the station under " + fort.pos());
        var arrowed = runs.get(0);
        var valved = runs.get(1);
        var struck = runs.get(2);
        var blasted = runs.get(3);
        var key = UnderwaySecurity.Key.at(arrowed.getFirst());
        System.out.println("[UnderwayHazards] runs of main at " + runs.stream().map(run -> run.getFirst().toShortString() + " (" + run.size() + ")").toList());

        // Dark, the mains are cold and nothing ruptures them
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            expect(!UnderwaySecurity.of(level).isLive(level, key), "The living level of the station already had power");
            for (var pos : arrowed)
                expect(pressure(level, pos) == UnderwayMainBlock.Pressure.COLD, "A main of a dark section, at " + pos.toShortString() + ", was " + pressure(level, pos));
            expect(!UnderwayMainBlock.rupture(level, arrowed.get(1)), "A cold main ruptured");
            // The fort's own units would wake with the power and fire on the player
            var district = new AABB(fort.pos().originX(), UnderwayLevels.MIN_Y, fort.pos().originZ(), fort.pos().originX() + DistrictPos.SIZE, UnderwayLevels.TOP_Y,
                    fort.pos().originZ() + DistrictPos.SIZE);
            level.getEntitiesOfClass(Mob.class, district, mob -> mob instanceof SecurityMob || mob instanceof MountedUnit).forEach(Entity::discard);
            UnderwaySecurity.of(level).insertCell(level, key, RubrumBalance.CELL_CAPACITY);
        });
        waitFor(context, server, 20, "The mains did not come under pressure with the power", minecraft ->
                runs.stream().allMatch(run -> run.stream().allMatch(pos -> pressure(VoidDaedalus.level(minecraft), pos) == UnderwayMainBlock.Pressure.LIVE)));

        // An arrow at the gauge of a run under pressure
        var target = arrowed.stream().filter(pos -> server.computeOnServer(minecraft -> prop(VoidDaedalus.level(minecraft), pos)) == UnderwayProp.MAIN_GAUGE).findFirst().orElse(arrowed.get(arrowed.size() / 2));
        var facing = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(target).getValue(UnderwayMainBlock.FACING));
        var stand = server.computeOnServer(minecraft -> standUnder(VoidDaedalus.level(minecraft), target, facing));
        expect(stand != null, "Nowhere to stand under the main at " + target.toShortString());
        var middle = Vec3.atCenterOf(target).add(0, 0.25, 0).relative(facing.getOpposite(), 0.3);
        aim(context, server, stand.x, stand.y, stand.z, middle.x, middle.y, middle.z);
        // A zombie in netherite in the slab the burst will fill, a unit in it and two outside, one watching a zombie through it and one away from it
        var along = facing.getClockWise();
        var staged = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var scalded = floorNear(level, target.relative(facing, 2).relative(along, -1), 4);
            var inside = floorNear(level, target.relative(facing, 3).relative(along, 1), 4);
            var watcher = floorNear(level, target.relative(facing, 3).relative(along, 7), 4);
            var beyond = floorNear(level, target.relative(facing, 3).relative(along, -7), 4);
            var aside = floorNear(level, target.relative(facing, 3).relative(along, 12), 4);
            expect(scalded != null && inside != null && watcher != null && beyond != null && aside != null, "No floor to stage the steam's victims around " + target.toShortString());
            var zombie = stage(level, scalded);
            for (var slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET })
                zombie.setItemSlot(slot, new ItemStack(switch (slot)
                {
                    case HEAD -> Items.NETHERITE_HELMET;
                    case CHEST -> Items.NETHERITE_CHESTPLATE;
                    case LEGS -> Items.NETHERITE_LEGGINGS;
                    default -> Items.NETHERITE_BOOTS;
                }));
            // Only watched: the units come up to pressure and go for what they watch, which must stay something they can go for
            var far = stage(level, beyond);
            far.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4));
            var near = stage(level, Vec3.atBottomCenterOf(BlockPos.containing(watcher)).relative(along, 2));
            near.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4));
            var lensIn = unit(level, inside);
            var lensThrough = unit(level, watcher);
            lensThrough.setTarget(far);
            var lensAside = unit(level, aside);
            lensAside.setTarget(near);
            return List.of(zombie.getId(), far.getId(), near.getId(), lensIn.getId(), lensThrough.getId(), lensAside.getId());
        });
        // Seen from along the gallery, the run under pressure
        var view = server.computeOnServer(minecraft -> floorNear(VoidDaedalus.level(minecraft), target.relative(facing, 3).relative(along, 5), 4));
        expect(view != null, "No floor along the gallery from the main at " + target.toShortString());
        aim(context, server, view.x, view.y, view.z, middle.x, middle.y - 0.5, middle.z);
        context.takeScreenshot(TestScreenshotOptions.of("underway-steam-live").withSize(1280, 720));
        aim(context, server, stand.x, stand.y, stand.z, middle.x, middle.y, middle.z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var player = player(minecraft);
            var arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
            var eye = player.getEyePosition();
            arrow.setPos(eye.x, eye.y, eye.z);
            arrow.setOwner(player);
            var way = middle.subtract(eye);
            arrow.shoot(way.x, way.y, way.z, 2.0F, 0);
            level.addFreshEntity(arrow);
        });
        waitFor(context, server, 40, "The arrow did not rupture the main", minecraft -> arrowed.stream().anyMatch(pos -> UnderwayMainBlock.isTelling(VoidDaedalus.level(minecraft).getBlockState(pos))));
        long started = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
        aim(context, server, view.x, view.y, view.z, middle.x, middle.y - 0.5, middle.z);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : arrowed)
                expect(UnderwayMainBlock.isTelling(level.getBlockState(pos)), "A length of the struck run, at " + pos.toShortString() + ", did not shudder with it");
        });
        context.takeScreenshot(TestScreenshotOptions.of("underway-steam-tell").withSize(1280, 720));
        waitFor(context, server, UnderwayBalance.STEAM_TELL_TICKS + 20, "The struck main never burst",
                minecraft -> arrowed.stream().anyMatch(pos -> pressure(VoidDaedalus.level(minecraft), pos) == UnderwayMainBlock.Pressure.BURST));
        long tell = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime()) - started;
        expect(Math.abs(tell - UnderwayBalance.STEAM_TELL_TICKS) <= 4, "The main shuddered " + tell + " ticks, not about " + UnderwayBalance.STEAM_TELL_TICKS);
        var burst = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            BlockPos torn = null;
            for (var pos : arrowed)
            {
                var pressure = pressure(level, pos);
                if (pressure == UnderwayMainBlock.Pressure.BURST)
                    torn = pos;
                else
                    expect(pressure == UnderwayMainBlock.Pressure.SPENT, "A length of the burst run, at " + pos.toShortString() + ", was left " + pressure);
            }
            expect(SteamClouds.count(level) == 1, SteamClouds.count(level) + " clouds of steam, not one");
            return torn;
        });
        System.out.println("[UnderwayHazards] the arrow at " + target.toShortString() + " burst the main at " + burst.toShortString() + " after " + tell + " ticks");
        float before = server.computeOnServer(minecraft -> ((LivingEntity) VoidDaedalus.level(minecraft).getEntity(staged.get(0))).getHealth());
        context.waitTicks(BLIND_CHECK_TICKS);
        context.takeScreenshot(TestScreenshotOptions.of("underway-steam-cloud").withSize(1280, 720));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var lensIn = (Mob) level.getEntity(staged.get(3));
            var lensThrough = (Mob) level.getEntity(staged.get(4));
            var lensAside = (Mob) level.getEntity(staged.get(5));
            System.out.println("[UnderwayHazards] steam " + SteamClouds.bounds(level) + ", unit in it at " + lensIn.position() + " eye " + lensIn.getEyePosition() + ", watching through at "
                    + lensThrough.position() + ", aside at " + lensAside.position());
            expect(SteamClouds.isBlind(lensIn), "A unit in the steam can still see");
            expect(SteamClouds.isBlind(lensThrough) && lensThrough.getTarget() == null, "A unit watching a zombie through the steam can still see it: blind " + SteamClouds.isBlind(lensThrough)
                    + ", watching " + lensThrough.getTarget());
            expect(!SteamClouds.isBlind(lensAside) && lensAside.getTarget() != null, "A unit watching a zombie away from the steam was blinded");
            var near = (LivingEntity) level.getEntity(staged.get(2));
            var far = (LivingEntity) level.getEntity(staged.get(1));
            expect(!UnderwayShots.isClear(level, near, near.getEyePosition(), far), "A lens saw through the steam");
            expect(SteamClouds.hides(level, near.getEyePosition(), far.getEyePosition()), "The steam did not stand between the two zombies");
        });
        context.waitTicks(40 - BLIND_CHECK_TICKS);
        float after = server.computeOnServer(minecraft -> ((LivingEntity) VoidDaedalus.level(minecraft).getEntity(staged.get(0))).getHealth());
        System.out.println("[UnderwayHazards] the zombie in netherite went from " + before + " to " + after + " health in 2 s of steam");
        expect(before - after >= 3 && before - after <= 5, "Two seconds of steam took " + (before - after) + " health through netherite, not about 4");

        // Once it clears the run only hisses, and the lenses see again
        waitFor(context, server, UnderwayBalance.STEAM_TICKS + 10, "The steam never cleared", minecraft -> SteamClouds.count(VoidDaedalus.level(minecraft)) == 0);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("underway-steam-spent").withSize(1280, 720));
        var torn = Vec3.atCenterOf(burst);
        aim(context, server, stand.x, stand.y, stand.z, torn.x, torn.y, torn.z);
        context.takeScreenshot(TestScreenshotOptions.of("underway-steam-torn").withSize(1280, 720));
        context.waitTicks(UnderwayBalance.STEAM_BLIND_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var near = (LivingEntity) level.getEntity(staged.get(2));
            var far = (LivingEntity) level.getEntity(staged.get(1));
            expect(!SteamClouds.hides(level, near.getEyePosition(), far.getEyePosition()), "The way through the cleared steam stayed hidden");
            expect(!SteamClouds.isBlind(level.getEntity(staged.get(4))), "A unit stayed blind long after the steam cleared");
            expect(!UnderwayMainBlock.rupture(level, burst), "A burst main ruptured again");
            for (int id : staged)
                level.getEntity(id).discard();
        });

        // The valve wheel, turned by hand while the run shudders, shuts it before it bursts; turned again, it opens
        var valve = valved.stream().filter(pos -> server.computeOnServer(minecraft -> prop(VoidDaedalus.level(minecraft), pos)) == UnderwayProp.MAIN_VALVE).findFirst().orElseThrow();
        var valveFacing = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(valve).getValue(UnderwayMainBlock.FACING));
        var under = server.computeOnServer(minecraft -> standUnder(VoidDaedalus.level(minecraft), valve, valveFacing));
        expect(under != null, "Nowhere to stand under the valve at " + valve.toShortString());
        var wheel = Vec3.atCenterOf(valve).add(0, -0.32, 0).relative(valveFacing.getOpposite(), 0.15);
        aim(context, server, under.x, under.y, under.z, wheel.x, wheel.y, wheel.z);
        server.runOnServer(minecraft -> expect(UnderwayMainBlock.rupture(VoidDaedalus.level(minecraft), valved.getFirst()), "The run with the valve did not rupture"));
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(UnderwayBalance.STEAM_TELL_TICKS + 10);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : valved)
                expect(pressure(level, pos) == UnderwayMainBlock.Pressure.SHUT, "The valve turned while it shuddered left the run's length at " + pos.toShortString() + " " + pressure(level, pos));
            expect(SteamClouds.count(level) == 0, "A shut run burst anyway");
            expect(!UnderwayMainBlock.rupture(level, valve), "A shut run ruptured");
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var pos : valved)
                expect(pressure(level, pos) == UnderwayMainBlock.Pressure.LIVE, "The valve turned again left the run's length at " + pos.toShortString() + " " + pressure(level, pos));
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        server.runOnServer(minecraft -> expect(pressure(VoidDaedalus.level(minecraft), valve) == UnderwayMainBlock.Pressure.SHUT, "The valve turned a third time did not shut its run"));

        // A blow from a player in survival ruptures a main, whose steam scalds that player too
        var blow = struck.get(struck.size() / 2);
        var blowFacing = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(blow).getValue(UnderwayMainBlock.FACING));
        var beneath = server.computeOnServer(minecraft -> standUnder(VoidDaedalus.level(minecraft), blow, blowFacing));
        expect(beneath != null, "Nowhere to stand under the main at " + blow.toShortString());
        var pipe = Vec3.atCenterOf(blow).add(0, 0.25, 0).relative(blowFacing.getOpposite(), 0.3);
        aim(context, server, beneath.x, beneath.y, beneath.z, pipe.x, pipe.y, pipe.z);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        // Hungry enough not to heal back what the steam takes
        server.runOnServer(minecraft ->
        {
            player(minecraft).getFoodData().setFoodLevel(16);
            player(minecraft).getFoodData().setSaturation(0);
        });
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 10, "A blow did not rupture the main", minecraft -> UnderwayMainBlock.isTelling(VoidDaedalus.level(minecraft).getBlockState(blow)));
        waitFor(context, server, UnderwayBalance.STEAM_TELL_TICKS + 10, "The main struck by a blow never burst", minecraft -> SteamClouds.count(VoidDaedalus.level(minecraft)) == 1);
        float whole = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        var placed = server.computeOnServer(minecraft -> player(minecraft).position());
        server.runOnServer(minecraft -> expect(SteamClouds.isIn(VoidDaedalus.level(minecraft), placed), "The player under the main struck by the blow is not in its steam"));
        context.waitTicks(40);
        // The steam scalds without shoving, so standing still keeps one in it
        server.runOnServer(minecraft -> expect(player(minecraft).position().distanceTo(placed) < 0.1, "The steam moved the player from " + placed + " to " + player(minecraft).position()));
        float scalded = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        System.out.println("[UnderwayHazards] the player went from " + whole + " to " + scalded + " health in 2 s of steam");
        expect(whole - scalded >= 3 && whole - scalded <= 5, "Two seconds of steam took " + (whole - scalded) + " health from the player, not about 4");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect give @a minecraft:instant_health 1 5 true");
        server.runOnServer(minecraft -> player(minecraft).getFoodData().setFoodLevel(20));
        server.runOnServer(minecraft -> SteamClouds.clear(VoidDaedalus.level(minecraft)));

        // A blast ruptures a main as it cooks a case
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var at = blasted.get(blasted.size() / 2);
            var from = Vec3.atCenterOf(at).relative(level.getBlockState(at).getValue(UnderwayMainBlock.FACING), 2).add(0, -1, 0);
            UnderwayBlasts.blast(level, from, 3);
            expect(blasted.stream().anyMatch(pos -> UnderwayMainBlock.isTelling(level.getBlockState(pos))), "A blast beside a main did not rupture it");
        });
        context.waitTicks(UnderwayBalance.STEAM_TELL_TICKS + 4);

        // With the power gone the mains go cold, but for what burst and what was shut
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            SteamClouds.clear(level);
            UnderwaySecurity.of(level).removeCell(level, key);
            for (var run : runs.subList(4, runs.size()))
                for (var pos : run)
                    expect(pressure(level, pos) == UnderwayMainBlock.Pressure.COLD, "A main at " + pos.toShortString() + " stayed " + pressure(level, pos) + " once the power was gone");
            expect(pressure(level, burst) == UnderwayMainBlock.Pressure.BURST, "The burst main healed with the power gone");
            for (var pos : valved)
                expect(pressure(level, pos) == UnderwayMainBlock.Pressure.SHUT, "A shut main changed with the power gone");
        });
    }

    /** @return the runs of main in the station's galleries, each from its west end, none within 16 blocks of another chosen, the longest first */
    private static List<List<BlockPos>> mainRuns(ServerLevel level, UnderwayFort fort)
    {
        var frame = fort.frame();
        var all = new ArrayList<List<BlockPos>>();
        for (var spot : fort.props())
        {
            if (spot.prop() != UnderwayProp.MAIN_VALVE || UnderwaySection.at(spot.y()) != UnderwaySection.LIVING)
                continue;
            var pos = new BlockPos(frame.x(spot.along(), spot.across()), spot.y(), frame.z(spot.along(), spot.across()));
            var run = UnderwayMainBlock.run(level, pos);
            if (run.size() >= UnderwayBalance.MAIN_RUN_MIN)
                all.add(run);
        }
        all.sort(Comparator.comparingInt(List<BlockPos>::size).reversed());
        var chosen = new ArrayList<List<BlockPos>>();
        for (var run : all)
        {
            if (chosen.stream().allMatch(other -> other.getFirst().distSqr(run.getFirst()) >= 16 * 16))
                chosen.add(run);
        }
        // The rest of the level's runs follow, to see them go cold with the power
        for (var run : all)
            if (!chosen.contains(run))
                chosen.add(run);
        return chosen;
    }

    private static UnderwayMainBlock.Pressure pressure(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof UnderwayMainBlock ? state.getValue(UnderwayMainBlock.PRESSURE) : null;
    }

    private static UnderwayProp prop(ServerLevel level, BlockPos pos)
    {
        return level.getBlockState(pos).getBlock() instanceof UnderwayMainBlock main ? main.prop() : null;
    }

    /** @return the feet of free floor two or three blocks out from a main on the wall, that sees it, or null */
    private static Vec3 standUnder(ServerLevel level, BlockPos main, Direction facing)
    {
        for (int out = 2; out <= 3; out++)
        {
            for (int side = 0; side <= 2; side++)
            {
                int along = side == 2 ? -1 : side;
                var column = main.relative(facing, out).relative(facing.getClockWise(), along);
                for (int down = 1; down <= 6; down++)
                {
                    var feet = column.below(down);
                    if (!isFloor(level, feet))
                        continue;
                    var eye = Vec3.atBottomCenterOf(feet).add(0, 1.62, 0);
                    var hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(main).add(0, 0.25, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(main))
                        return Vec3.atBottomCenterOf(feet);
                    break;
                }
            }
        }
        return null;
    }

    /** @return the feet of free floor in the column at a place or below it, or in one beside it, or null */
    private static Vec3 floorNear(ServerLevel level, BlockPos at, int down)
    {
        for (int ring = 0; ring <= 1; ring++)
        {
            for (int dz = -ring; dz <= ring; dz++)
            {
                for (int dx = -ring; dx <= ring; dx++)
                {
                    for (int below = 0; below <= down; below++)
                    {
                        var feet = at.offset(dx, -below, dz);
                        if (isFloor(level, feet))
                            return Vec3.atBottomCenterOf(feet);
                    }
                }
            }
        }
        return null;
    }

    /** A unit no section posted, so it stands awake: a lens to blind. */
    private static Mob unit(ServerLevel level, Vec3 at)
    {
        var automaton = VoidHeartEntities.AUTOMATON.create(level, EntitySpawnReason.COMMAND);
        automaton.snapTo(at.x, at.y, at.z, 0, 0);
        automaton.addTag(TAG);
        level.addFreshEntity(automaton);
        return automaton;
    }

    /** @return each magazine's cases, the most first */
    private static List<List<BlockPos>> magazines(UnderwayFort fort, UnderwayCanvas canvas)
    {
        var rooms = new ArrayList<List<BlockPos>>();
        var frame = fort.frame();
        for (var room : fort.rooms())
        {
            if (room.kind() != UnderwayRoomKind.MAGAZINE)
                continue;
            var cases = new ArrayList<BlockPos>();
            for (int along = room.a0(); along <= room.a1(); along++)
            {
                for (int across = room.c0(); across <= room.c1(); across++)
                {
                    int x = frame.x(along, across);
                    int z = frame.z(along, across);
                    for (int y = room.floorY() + 1; y <= room.floorY() + room.height(); y++)
                    {
                        var prop = canvas.propAt(x, y, z);
                        if (prop == UnderwayProp.CELL_CASES || prop == UnderwayProp.CELL_RACK)
                            cases.add(new BlockPos(x, y, z));
                    }
                }
            }
            if (cases.size() >= 3)
                rooms.add(cases);
        }
        rooms.sort(Comparator.comparingInt(List<BlockPos>::size).reversed());
        return rooms;
    }

    /** @return the case with the most others in a burst's reach */
    private static BlockPos mostCrowded(List<BlockPos> room)
    {
        return room.stream().max(Comparator.comparingLong(pos -> room.stream().filter(other -> other.distSqr(pos) <= UnderwayBalance.COOK_REACH * UnderwayBalance.COOK_REACH).count()))
                .orElseThrow();
    }

    private static BlockPos cooking(MinecraftServer minecraft, List<BlockPos> room)
    {
        var level = VoidDaedalus.level(minecraft);
        for (var pos : room)
        {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof UnderwayCellBlock && state.getValue(UnderwayCellBlock.COOK) > 0)
                return pos;
        }
        return null;
    }

    /** @return the feet of free floor two to four blocks from a case that sees it, or null */
    private static Vec3 standBefore(ServerLevel level, BlockPos target)
    {
        for (int away = 2; away <= 4; away++)
        {
            for (int dz = -away; dz <= away; dz++)
            {
                for (int dx = -away; dx <= away; dx++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != away)
                        continue;
                    var feet = target.offset(dx, 0, dz);
                    if (!isFloor(level, feet))
                        continue;
                    var eye = Vec3.atBottomCenterOf(feet).add(0, 1.6, 0);
                    var hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(target), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target))
                        return Vec3.atBottomCenterOf(feet);
                }
            }
        }
        return null;
    }

    /** @return the free floor furthest back from a case along the way from it to where the player stands, up to six blocks, or that stand */
    private static Vec3 backFrom(ServerLevel level, Vec3 stand, BlockPos target)
    {
        var way = stand.subtract(Vec3.atBottomCenterOf(target)).multiply(1, 0, 1).normalize();
        var best = stand;
        for (int step = 1; step <= 6; step++)
        {
            var feet = BlockPos.containing(stand.add(way.scale(step)));
            if (!isFloor(level, feet))
                break;
            best = Vec3.atBottomCenterOf(feet);
        }
        return best;
    }

    /** @return the feet of free floor between two distances from a case's middle that a burst there would reach, or null */
    private static Vec3 floorAround(ServerLevel level, BlockPos target, double from, double to)
    {
        var middle = Vec3.atCenterOf(target);
        for (int dz = -3; dz <= 3; dz++)
        {
            for (int dx = -3; dx <= 3; dx++)
            {
                var feet = target.offset(dx, 0, dz);
                var body = Vec3.atBottomCenterOf(feet).add(0, 0.95, 0);
                double away = body.distanceTo(middle);
                if (away < from || away > to || !isFloor(level, feet))
                    continue;
                // The case itself is gone when it bursts, so only what stands beyond it counts
                var hit = level.clip(new ClipContext(middle, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target))
                    return Vec3.atBottomCenterOf(feet);
            }
        }
        return null;
    }

    private static boolean isFloor(ServerLevel level, BlockPos feet)
    {
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP) && level.getFluidState(feet).isEmpty();
    }

    private static Zombie stage(ServerLevel level, Vec3 at)
    {
        var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.snapTo(at.x, at.y, at.z, 0, 0);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        zombie.addTag(TAG);
        level.addFreshEntity(zombie);
        return zombie;
    }

    private static void clearStaged(ServerLevel level, BlockPos around)
    {
        level.getEntitiesOfClass(Zombie.class, new AABB(around).inflate(8), zombie -> zombie.entityTags().contains(TAG)).forEach(Entity::discard);
    }

    /** Takes away every water block around a case, still and flowing. */
    private static void drain(TestServerContext server, BlockPos around)
    {
        server.runCommand("execute in voidheart:daedalus run fill " + (around.getX() - 6) + " " + (around.getY() - 1) + " " + (around.getZ() - 6) + " " + (around.getX() + 6) + " "
                + (around.getY() + 2) + " " + (around.getZ() + 6) + " air replace minecraft:water");
    }

    private static UnderwayFort findFort(long seed)
    {
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.node() == UnderwayNode.STATION && fort.ruin() == UnderwayRuin.DRY)
                        return fort;
                }
            }
        }
        throw new AssertionError("No dry station within " + SEARCH + " districts");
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
}
