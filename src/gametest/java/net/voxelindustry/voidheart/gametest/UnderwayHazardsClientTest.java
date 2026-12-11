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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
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
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayCanvas;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRoomKind;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Underway's hazards on real blocks of a real fort. A magazine's cell cases are written armed; an arrow, a blast, TNT or a bolt that misses cooks one, which glows and whines for 1.5 s, then
 * goes up, hurting and setting alight what stands near and cooking the cases around it, so a chain runs along the racks. Broken while cooking it is defused and drops nothing, water keeps it from
 * cooking and quenches it, and a case set down by a player never cooks and is carried off.
 */
public class UnderwayHazardsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SEARCH = 12;
    private static final int CHAIN_TIMEOUT_TICKS = 240;
    private static final String TAG = "underway_hazards_staged";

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
