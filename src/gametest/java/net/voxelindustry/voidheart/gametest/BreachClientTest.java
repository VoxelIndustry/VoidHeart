package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.BreachFleshBlock;
import net.voxelindustry.voidheart.common.invasion.BreachPustuleBlock;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.SheetTiling;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LatticeLeyFlow;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * The first invasion's stage on a real node of a flat world: the node breaks into a tear, the ribs its mass pays for rise round it, and the flesh takes
 * the ground and a small homestead built in its reach. Run it alone with -PgameTest=Breach.
 */
public class BreachClientTest implements FabricClientGameTest
{
    // Where the homestead stands from the node, clear of every view of the tear and inside the last rib's reach
    private static final int HOUSE_DX = 22, HOUSE_DZ = -20;
    // And its chest and furnace out in the open, east of it
    private static final int CAMP_DX = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));
            aimFrom(context, server, x + 14.5, FLAT_FEET + 4, z + 14.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 40);
            world.getConnection().waitForChunksRender();
            buildHomestead(server, x, z);

            server.runCommand("execute as @a run voidheart invasion break");
            var breach = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()));
            expect(breach != null && breach.isFormed(), "Breaking the node should open its tear at once, its ground loaded");
            expect(breach.core().equals(new BlockPos(x, FLAT_FEET, z)), "The tear should stand in the first air over the node, got " + breach.core());
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(breach.core()).is(InvasionContent.BREACH_CORE)),
                    "The core should stand at the node");
            expect(server.computeOnServer(minecraft -> LatticeLeyFlow.nodeFlow(minecraft.overworld(), node.id())) == 0, "A broken node should carry nothing");

            hideGui(context, true);
            context.waitTicks(80);
            view(context, server, breach, 9, 0, "breach-open-front");
            view(context, server, breach, 9, 180, "breach-open-back");
            view(context, server, breach, 9, 70, "breach-open-slant");
            view(context, server, breach, 4, 15, "breach-open-close");
            checkGorgers(context, server, node, breach);

            grow(context, server, node, InvasionBalance.RIB_MASS[1], 2);
            view(context, server, breach, 14, 25, "breach-two-ribs");

            grow(context, server, node, InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1], InvasionBalance.RIBS);
            checkFlesh(server, node, x, z);
            view(context, server, breach, 16, 0, "breach-grown-front");
            view(context, server, breach, 16, 110, "breach-grown-side");
            view(context, server, breach, 6, 20, "breach-grown-close");
            aimFrom(context, server, x + 0.5, FLAT_FEET + 40, z + 40.5, x + 0.5, FLAT_FEET, z + 0.5, 30);
            context.takeScreenshot("breach-grown-wide");
            aimFrom(context, server, x + HOUSE_DX + 6.5, FLAT_FEET + 3, z + HOUSE_DZ + 6.5, x + HOUSE_DX + 0.5, FLAT_FEET + 1, z + HOUSE_DZ + 0.5, 20);
            context.takeScreenshot("breach-grown-homestead");
            checkCovered(context, server, x, z);
            checkPools(context, server, node);
            // Before the veins creep and bud ripe pus clusters that would burst on a player standing in survival
            server.runCommand("gamemode survival @a");
            aimFrom(context, server, x + 20.5, FLAT_FEET, z + 0.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 10);
            // A gorger's blow may have them off their feet a moment
            waitFor(context, server, 60, "Standing on the breach's flesh should count as a depth of the void",
                    minecraft -> VoidExposure.depthAt(GameTestKit.player(minecraft)) == CorruptionBalance.BREACH);
            server.runCommand("gamemode creative @a");
            checkCreep(context, server, breach);
            checkPustules(context, server, breach);
            sweep(context, server, breach);

            freezeTime(server, "midnight");
            view(context, server, breach, 12, 0, "breach-grown-night");
            freezeTime(server, "noon");

            server.runCommand("execute as @a run voidheart invasion reset");
            expect(server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).isEmpty()), "Reset should close the breach");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * A cobblestone hut with a plank floor, a glass window and a chest holding something, an oak beside it, flowers before its door, and a chest and a
     * furnace standing outside.
     */
    private static void buildHomestead(TestServerContext server, int x, int z)
    {
        int hx = x + HOUSE_DX, hz = z + HOUSE_DZ;
        server.runCommand("fill " + (hx - 2) + " " + FLAT_FEET + " " + (hz - 2) + " " + (hx + 2) + " " + (FLAT_FEET + 3) + " " + (hz + 2) + " cobblestone hollow");
        server.runCommand("fill " + (hx - 1) + " " + FLAT_GROUND + " " + (hz - 1) + " " + (hx + 1) + " " + FLAT_GROUND + " " + (hz + 1) + " oak_planks");
        server.runCommand("setblock " + (hx + 2) + " " + (FLAT_FEET + 1) + " " + hz + " glass");
        server.runCommand("setblock " + hx + " " + FLAT_FEET + " " + (hz + 2) + " air");
        server.runCommand("setblock " + hx + " " + (FLAT_FEET + 1) + " " + (hz + 2) + " air");
        server.runCommand("setblock " + (hx - 1) + " " + FLAT_FEET + " " + (hz - 1) + " chest");
        server.runCommand("item replace block " + (hx - 1) + " " + FLAT_FEET + " " + (hz - 1) + " container.0 with diamond 3");
        // A chest and a furnace out in the open beside it
        server.runCommand("setblock " + (hx + CAMP_DX) + " " + FLAT_FEET + " " + (hz - 1) + " chest");
        server.runCommand("item replace block " + (hx + CAMP_DX) + " " + FLAT_FEET + " " + (hz - 1) + " container.0 with diamond 2");
        server.runCommand("setblock " + (hx + CAMP_DX) + " " + FLAT_FEET + " " + hz + " furnace");
        server.runCommand("place feature minecraft:oak " + (hx - 6) + " " + FLAT_FEET + " " + hz);
        for (int i = -2; i <= 2; i++)
            server.runCommand("setblock " + (hx + i) + " " + FLAT_FEET + " " + (hz + 4) + " poppy");
    }

    /**
     * A block of the flat ground round the tear left coarse dirt by a gorger's grazing, if any.
     */
    private static BlockPos bare(ServerLevel level, BlockPos core)
    {
        for (var pos : BlockPos.betweenClosed(core.getX() - 40, FLAT_GROUND, core.getZ() - 40, core.getX() + 40, FLAT_GROUND, core.getZ() + 40))
            if (level.getBlockState(pos).is(Blocks.COARSE_DIRT))
                return pos.immutable();
        return null;
    }

    /**
     * One gorger grazes the grass round the tear and hunts a cow there; a full one sent off a way makes back for the tear and bursts beside it, its mass
     * taken in.
     */
    private static void checkGorgers(ClientGameTestContext context, TestServerContext server, LeyNode node, Breach breach)
    {
        server.runCommand("difficulty normal");
        var core = breach.core();
        server.runCommand("summon cow " + (core.getX() + 7) + " " + FLAT_FEET + " " + (core.getZ() + 3));
        server.runCommand("execute as @a run voidheart invasion gorger");
        waitFor(context, server, 1200, "A gorger should graze or hunt something round the tear",
                minecraft -> minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(40), gorger -> gorger.mass() > 0).size() > 0);
        var gorger = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(40), g -> true).getFirst());
        aimFrom(context, server, gorger.getX() + 2.5, FLAT_FEET + 0.5, gorger.getZ() + 2.5, gorger.getX(), gorger.getY() + 0.3, gorger.getZ(), 4);
        context.takeScreenshot("breach-gorger-grazing");
        // Grass it ate is left coarse dirt, which grass never spreads back onto however long the sun shines on it
        waitFor(context, server, 2400, "A grazing gorger should strip the grass it eats to coarse dirt", minecraft -> bare(minecraft.overworld(), core) != null);
        var bare = server.computeOnServer(minecraft -> bare(minecraft.overworld(), core));
        server.runCommand("gamerule random_tick_speed 300");
        context.waitTicks(100);
        server.runCommand("gamerule random_tick_speed 3");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(bare).is(Blocks.COARSE_DIRT)),
                "The grass a gorger ate should stay barren, not grow back, at " + bare.toShortString());
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(60), g -> true).forEach(net.minecraft.world.entity.Entity::discard));

        double before = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        server.runCommand("execute as @a run voidheart invasion gorger full");
        server.runOnServer(minecraft ->
        {
            var full = minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(8), Gorger::isFull).getFirst();
            full.snapTo(core.getX() + 12.5, FLAT_FEET, core.getZ() + 0.5);
        });
        context.waitTicks(10);
        var full = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(20), Gorger::isFull).getFirst());
        aimFrom(context, server, full.getX() + 3, FLAT_FEET + 1, full.getZ() + 3, full.getX(), full.getY() + 0.5, full.getZ(), 2);
        context.takeScreenshot("breach-gorger-full");
        waitFor(context, server, 600, "A full gorger should make back for the tear and start to burst",
                minecraft -> minecraft.overworld().getEntitiesOfClass(Gorger.class, new AABB(core).inflate(20), g -> g.burstAge() > 15).size() > 0);
        aimFrom(context, server, core.getX() + 6.5, FLAT_FEET + 2, core.getZ() + 6.5, core.getX() + 0.5, FLAT_FEET + 1.5, core.getZ() + 0.5, 0);
        context.takeScreenshot("breach-gorger-bursting");
        waitFor(context, server, 100, "The burst gorger's mass should go to the breach",
                minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).mass() >= before + InvasionBalance.GORGER_CAPACITY - 0.01);
        context.takeScreenshot("breach-gorger-burst");
    }

    /**
     * Every rib's tentacle has crawled out to a bowl it dug in the flat ground and filled it with acid; the acid burns a pig and dissolves a dropped item.
     */
    private static void checkPools(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        var pool = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = BreachState.get(level).breach(node.id());
            expect(breach.tentacles().size() == InvasionBalance.RIBS, "Every rib should have sent out a tentacle, got " + breach.tentacles().size());
            expect(breach.isStageDone(), "Every tentacle should be done, the stage over, got " + breach.tentacles().stream()
                    .map(tentacle -> tentacle.rib() + ":" + tentacle.stage() + "@" + tentacle.progress() + "/" + tentacle.current().size()
                            + (tentacle.stage() == net.voxelindustry.voidheart.common.invasion.Tentacle.Stage.DONE ? "" : " at " + tentacle.current().get(tentacle.progress()))
                            + " dig " + tentacle.dig().stream().map(pos -> pos.getY()).toList() + " fill " + tentacle.fill().size() + " body " + tentacle.body().size())
                    .toList());
            BlockPos first = null;
            for (var tentacle : breach.tentacles())
            {
                expect(!tentacle.fill().isEmpty(), "Flat ground should have had a bowl dug for rib " + tentacle.rib());
                for (var pos : tentacle.fill())
                    expect(level.getFluidState(pos).is(InvasionContent.ACID) && level.getFluidState(pos).isSource(), "Pool block " + pos + " should hold still acid");
                for (var pos : tentacle.body())
                {
                    var block = level.getBlockState(pos).getBlock();
                    expect(block == InvasionContent.BREACH_TENTACLE || block == InvasionContent.RIB_BONE || block == InvasionContent.RIB_SINEW,
                            "Tentacle block " + pos + " should be grown, got " + block);
                }
                if (first == null)
                    first = tentacle.fill().getLast();
            }
            return first;
        });

        aimFrom(context, server, pool.getX() + 4.5, pool.getY() + 3, pool.getZ() + 4.5, pool.getX() + 0.5, pool.getY() + 0.5, pool.getZ() + 0.5, 30);
        context.takeScreenshot("breach-pool");

        server.runCommand("summon pig " + (pool.getX() + 0.5) + " " + pool.getY() + " " + (pool.getZ() + 0.5) + " {NoAI:1b}");
        server.runCommand("summon item " + (pool.getX() + 0.5) + " " + (pool.getY() + 0.5) + " " + (pool.getZ() + 0.5) + " {Item:{id:\"minecraft:bone\",count:1}}");
        context.waitTicks(30);
        context.takeScreenshot("breach-pool-pig");
        var box = new AABB(pool).inflate(3);
        waitFor(context, server, 200, "Acid should burn a pig standing in it",
                minecraft -> minecraft.overworld().getEntitiesOfClass(LivingEntity.class, box, living -> !(living instanceof Player) && living.getHealth() < living.getMaxHealth()).size() > 0);
        waitFor(context, server, 200, "Acid should dissolve an item dropped in it",
                minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, box, item -> item.getItem().is(net.minecraft.world.item.Items.BONE)).isEmpty());
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(LivingEntity.class, box.inflate(2), living -> !(living instanceof Player))
                .forEach(net.minecraft.world.entity.Entity::discard));
    }

    private static void grow(ClientGameTestContext context, TestServerContext server, LeyNode node, int mass, int ribs)
    {
        double held = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        server.runCommand("execute as @a run voidheart invasion mass " + (mass - held + 0.01));
        server.runCommand("execute as @a run voidheart invasion grow");
        waitFor(context, server, 200, () -> "The breach should raise " + ribs + " ribs and take its reach",
                minecraft -> {
                    var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                    return breach.ribs() >= ribs && breach.front() >= BreachShapes.front(breach).within(BreachGrowth.reach(breach.ribs()));
                });
        context.waitTicks(10);
    }

    /**
     * What the flesh made of the homestead and the ground it stood on.
     */
    private static void checkFlesh(TestServerContext server, LeyNode node, int x, int z)
    {
        int hx = x + HOUSE_DX, hz = z + HOUSE_DZ;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expectBlock(level.getBlockState(new BlockPos(x + 20, FLAT_GROUND, z)).getBlock(), InvasionContent.BREACH_FLESH, "Grass in reach");
            expectBlock(level.getBlockState(new BlockPos(x + 20, FLAT_GROUND - 1, z)).getBlock(), InvasionContent.BREACH_FLESH, "Dirt under it");
            expectBlock(level.getBlockState(new BlockPos(x + 20, level.getMinY(), z)).getBlock(), Blocks.BEDROCK, "Bedrock");
            expectBlock(level.getBlockState(new BlockPos(hx - 2, FLAT_FEET + 1, hz)).getBlock(), InvasionContent.BREACH_GRISTLE, "The hut's cobblestone wall");
            expectBlock(level.getBlockState(new BlockPos(hx + 2, FLAT_FEET + 1, hz)).getBlock(), InvasionContent.BREACH_MEMBRANE, "The hut's window");
            expectOpen(level, new BlockPos(hx, FLAT_FEET + 4, hz), "Above the hut's roof");
            expectBlock(level.getBlockState(new BlockPos(hx, FLAT_FEET + 4 - 1, hz)).getBlock(), InvasionContent.BREACH_GRISTLE, "The hut's roof");
            expectOpen(level, new BlockPos(hx, FLAT_FEET, hz + 4), "A poppy, eaten");
            expectBlock(level.getBlockState(new BlockPos(hx - 6, FLAT_FEET, hz)).getBlock(), InvasionContent.BREACH_BONE, "The oak's trunk");
            // Chests and furnaces are left whole, their open faces grown over with veins
            var chest = new BlockPos(hx - 1, FLAT_FEET, hz - 1);
            expectBlock(level.getBlockState(chest).getBlock(), Blocks.CHEST, "The hut's chest, left whole");
            expect(level.getBlockEntity(chest) instanceof ChestBlockEntity box && box.getItem(0).is(Items.DIAMOND) && box.getItem(0).getCount() == 3,
                    "The hut's chest should still hold its diamonds");
            expectBlock(level.getBlockState(chest.below()).getBlock(), InvasionContent.BREACH_BONE, "The plank floor under the chest");
            // It stands sunk in the hut's floor, so only its top is open
            expectVein(level, chest.above(), Direction.DOWN, "over the hut's chest");
            var camp = new BlockPos(hx + CAMP_DX, FLAT_FEET, hz - 1);
            expectBlock(level.getBlockState(camp).getBlock(), Blocks.CHEST, "The chest outside");
            expectVein(level, camp.above(), Direction.DOWN, "over the chest outside");
            expectVein(level, camp.north(), Direction.SOUTH, "north of the chest outside");
            expectVein(level, camp.east(), Direction.WEST, "east of the chest outside");
            expectBlock(level.getBlockState(camp.south()).getBlock(), Blocks.FURNACE, "The furnace outside");
            expectVein(level, camp.south().above(), Direction.DOWN, "over the furnace");
            expectVein(level, camp.south().south(), Direction.NORTH, "before the furnace");
            expect(level.getEntitiesOfClass(ItemEntity.class, new AABB(chest).inflate(8), item -> item.getItem().is(Items.DIAMOND)).isEmpty(),
                    "No chest should have spilled anything");
            var breach = BreachState.get(level).breach(node.id());
            expect(breach.ribs() == InvasionBalance.RIBS, "Every rib should stand, got " + breach.ribs());
            for (var block : BreachShapes.rib(breach, InvasionBalance.RIBS - 1))
            {
                var pos = breach.core().offset(block.dx(), block.dy(), block.dz());
                expect(InvasionContent.isFlesh(level.getBlockState(pos).getBlock()), "The last rib should stand whole, missing " + pos);
            }
        });
    }

    private static void expectVein(ServerLevel level, BlockPos pos, Direction face, String where)
    {
        var state = level.getBlockState(pos);
        expect(state.is(InvasionContent.BREACH_VEIN) && MultifaceBlock.hasFace(state, face), "Veins should lie " + where + " facing " + face + ", got " + state);
    }

    /**
     * Air, or a vein sprouted there.
     */
    private static void expectOpen(ServerLevel level, BlockPos pos, String what)
    {
        var state = level.getBlockState(pos);
        expect(state.isAir() || state.is(InvasionContent.BREACH_VEIN), what + " should be open, got " + state);
    }

    /**
     * A chest grown over still opens: the crosshair rests on the veins over it, and a real right click there opens the chest under them.
     */
    private static void checkCovered(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        var camp = new BlockPos(x + HOUSE_DX + CAMP_DX, FLAT_FEET, z + HOUSE_DZ - 1);
        aimFrom(context, server, camp.getX() + 3.5, FLAT_FEET + 1.5, camp.getZ() + 2.5, camp.getX() + 0.5, FLAT_FEET + 0.5, camp.getZ() + 0.5, 20);
        context.takeScreenshot("breach-vein-chest");
        aimFrom(context, server, camp.getX() + 2.5, FLAT_FEET + 1.2, camp.getZ() + 0.5, camp.getX() + 0.5, FLAT_FEET + 0.95, camp.getZ() + 0.5, 10);
        var aimed = context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null);
        expect(camp.above().equals(aimed), "The crosshair should rest on the veins over the chest, got " + aimed);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ContainerScreen), "Clicking the veins should open the chest under them");
        expect(server.computeOnServer(minecraft -> GameTestKit.player(minecraft).containerMenu instanceof ChestMenu), "The server should have opened the chest");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    /**
     * Veins sprouted by the front creep on over the flesh as random ticks come, each showing its place's part of the network, so a swath runs on
     * unbroken.
     */
    private static void checkCreep(ClientGameTestContext context, TestServerContext server, Breach breach)
    {
        double before = server.computeOnServer(minecraft -> veinCover(minecraft.overworld(), breach));
        expect(before > 0, "The front should have sprouted veins on the flesh");
        server.runCommand("gamerule random_tick_speed 300");
        context.waitTicks(200);
        server.runCommand("gamerule random_tick_speed 3");
        double after = server.computeOnServer(minecraft -> veinCover(minecraft.overworld(), breach));
        expect(after > before * 2, "The veins should have crept on, from " + before + " of the ground to " + after);
        String misplaced = server.computeOnServer(minecraft -> misplacedPiece(minecraft.overworld(), breach));
        expect(misplaced == null, "Every vein and block of flesh should show its own place's part of its sheet, but " + misplaced);
        var core = breach.core();
        aimFrom(context, server, core.getX() + 30.5, FLAT_FEET + 5, core.getZ() + 18.5, core.getX() + 14.5, FLAT_FEET, core.getZ() + 6.5, 20);
        context.takeScreenshot("breach-veins-crept");
        aimFrom(context, server, core.getX() + 26.5, FLAT_FEET + 2.2, core.getZ() + 0.5, core.getX() + 18.5, FLAT_FEET, core.getZ() + 0.5, 10);
        context.takeScreenshot("breach-veins-close");
    }

    /**
     * Pus clusters laid on a clear stretch of flesh: a gorger beside a ripe one leaves it be, a pig sets it off, and it swells, bursts, hurts and
     * poisons the pig, sets off its ripe neighbour and spares the gorger, leaving its vein behind.
     */
    private static void checkPustules(ClientGameTestContext context, TestServerContext server, Breach breach)
    {
        BlockPos pad = server.computeOnServer(minecraft -> pustulePad(minecraft.overworld(), breach));
        expect(pad != null, "There should be a clear stretch of flesh to lay pus clusters on");
        var ripe = pad;
        var neighbour = pad.offset(2, 0, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : BlockPos.betweenClosed(pad.offset(-PAD, 0, -PAD), pad.offset(PAD, 3, PAD)))
                if (!level.getBlockState(pos).isAir())
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (int stage = 0; stage < InvasionBalance.PUSTULE_RIPE; stage++)
                cluster(level, pad.offset(stage - 3, 0, -3), stage);
            cluster(level, ripe, InvasionBalance.PUSTULE_RIPE);
            cluster(level, neighbour, InvasionBalance.PUSTULE_RIPE);
        });
        // Close, though out of the ripe clusters' feel
        aimFrom(context, server, pad.getX() + 1.5, FLAT_FEET + 1.6, pad.getZ() + 3.5, pad.getX(), FLAT_FEET + 0.2, pad.getZ() - 1, 20);
        context.takeScreenshot("breach-pustules");

        server.runCommand("summon voidheart:gorger " + (ripe.getX() + 0.5) + " " + FLAT_FEET + " " + (ripe.getZ() + 2) + " {NoAI:1b,PersistenceRequired:1b}");
        context.waitTicks(60);
        expect(server.computeOnServer(minecraft -> armed(minecraft.overworld(), ripe) && armed(minecraft.overworld(), neighbour)),
                "A gorger beside a ripe cluster shouldn't set it off");

        // Hardy enough to live through both bursts, so it can be found hurt and poisoned after
        server.runCommand("summon pig " + (ripe.getX() - 0.5) + " " + FLAT_FEET + " " + (ripe.getZ() + 0.5)
                + " {NoAI:1b,PersistenceRequired:1b,Tags:[\"" + PUSTULE_PIG + "\"],Health:" + PUSTULE_PIG_HEALTH + "f,attributes:[{id:\"minecraft:max_health\",base:"
                + PUSTULE_PIG_HEALTH + "d}]}");
        waitFor(context, server, 60, "A pig beside a ripe cluster should make it swell to burst", minecraft ->
        {
            var state = minecraft.overworld().getBlockState(ripe);
            return !state.is(InvasionContent.BREACH_PUSTULE) || state.getValue(BreachPustuleBlock.PRIMED);
        });
        context.takeScreenshot("breach-pustule-primed");
        waitFor(context, server, 40, "A swollen cluster should burst",
                minecraft -> !minecraft.overworld().getBlockState(ripe).is(InvasionContent.BREACH_PUSTULE));
        context.takeScreenshot("breach-pustule-burst");
        waitFor(context, server, 40, "A burst should set off the ripe cluster beside it",
                minecraft -> !minecraft.overworld().getBlockState(neighbour).is(InvasionContent.BREACH_PUSTULE));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var around = new AABB(ripe).inflate(6);
            var pig = level.getEntitiesOfClass(LivingEntity.class, around,
                    living -> living.getType() == EntityTypes.PIG && living.isAlive() && living.entityTags().contains(PUSTULE_PIG)).stream().findFirst();
            expect(pig.isPresent(), "The pig should have lived through the bursts");
            expect(pig.get().getHealth() < pig.get().getMaxHealth(), "The burst should have hurt the pig");
            expect(pig.get().hasEffect(net.minecraft.world.effect.MobEffects.POISON), "The burst should have poisoned the pig");
            var gorger = level.getEntitiesOfClass(Gorger.class, around).stream().findFirst();
            expect(gorger.isPresent() && gorger.get().getHealth() >= gorger.get().getMaxHealth(), "The burst should spare the gorger");
            var left = level.getBlockState(ripe);
            expect(left.is(InvasionContent.BREACH_VEIN) && MultifaceBlock.hasFace(left, Direction.DOWN), "The burst cluster should leave its vein, got " + left);
            for (int stage = 0; stage < InvasionBalance.PUSTULE_RIPE; stage++)
                expect(level.getBlockState(pad.offset(stage - 3, 0, -3)).is(InvasionContent.BREACH_PUSTULE), "Unripe clusters out of reach should stand");
        });
        server.runCommand("kill @e[type=pig]");
        server.runCommand("kill @e[type=voidheart:gorger]");
    }

    private static final int PAD = 4;
    private static final String PUSTULE_PIG        = "voidheart_pustule_pig";
    private static final int    PUSTULE_PIG_HEALTH = 40;

    private static boolean armed(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return BreachPustuleBlock.isRipe(state) && !state.getValue(BreachPustuleBlock.PRIMED);
    }

    private static void cluster(ServerLevel level, BlockPos pos, int stage)
    {
        var state = InvasionContent.BREACH_PUSTULE.defaultBlockState().setValue(BreachPustuleBlock.FACING, Direction.UP).setValue(BreachPustuleBlock.STAGE, stage);
        level.setBlock(pos, BreachFleshBlock.at(state, pos), Block.UPDATE_ALL);
    }

    /**
     * A spot on the plain round the breach whose ground is flesh all round, with no acid near, to lay clusters on.
     */
    private static BlockPos pustulePad(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        for (int step = 0; step < 24; step++)
        {
            double angle = step * Math.PI * 2 / 24;
            var spot = new BlockPos(core.getX() + (int) Math.round(Math.cos(angle) * 26), FLAT_FEET, core.getZ() + (int) Math.round(Math.sin(angle) * 26));
            boolean clear = true;
            for (int dx = -PAD - 3; dx <= PAD + 3 && clear; dx++)
                for (int dz = -PAD - 3; dz <= PAD + 3 && clear; dz++)
                {
                    var ground = spot.offset(dx, -1, dz);
                    if (!level.getBlockState(ground).is(InvasionContent.BREACH_FLESH))
                        clear = false;
                    for (int dy = 0; dy <= 3 && clear; dy++)
                    {
                        var above = level.getBlockState(spot.offset(dx, dy, dz));
                        if (!above.isAir() && !above.is(InvasionContent.BREACH_VEIN) && !above.is(InvasionContent.BREACH_PUSTULE))
                            clear = false;
                    }
                }
            if (clear)
                return spot;
        }
        return null;
    }

    /**
     * The first vein or block of flesh round the breach whose piece isn't its place's, or null. Counts the flesh too, so it fails if none was laid.
     */
    private static String misplacedPiece(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        int flesh = 0;
        for (var pos : BlockPos.betweenClosed(core.offset(-40, -6, -40), core.offset(40, 20, 40)))
        {
            var state = level.getBlockState(pos);
            if (!state.hasProperty(BreachFleshBlock.PIECE))
                continue;
            if (state.is(InvasionContent.BREACH_FLESH))
                flesh++;
            if (state.getValue(BreachFleshBlock.PIECE) != SheetTiling.piece(pos.getX(), pos.getY(), pos.getZ()))
                return pos.toShortString() + " (" + state.getBlock() + ") shows " + state.getValue(BreachFleshBlock.PIECE);
        }
        return flesh > 0 ? null : "no flesh was found";
    }

    /**
     * How much of the flat flesh between the ribcage and the edge of the reach has veins lying on it.
     */
    private static double veinCover(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        int flesh = 0, veined = 0;
        for (int dx = -40; dx <= 40; dx++)
            for (int dz = -40; dz <= 40; dz++)
            {
                double distance = Math.hypot(dx, dz);
                if (distance < 14 || distance > 36)
                    continue;
                var ground = new BlockPos(core.getX() + dx, FLAT_GROUND, core.getZ() + dz);
                if (!level.getBlockState(ground).is(InvasionContent.BREACH_FLESH))
                    continue;
                flesh++;
                var over = level.getBlockState(ground.above());
                if (over.is(InvasionContent.BREACH_VEIN) && MultifaceBlock.hasFace(over, Direction.DOWN))
                    veined++;
            }
        return flesh == 0 ? 0 : veined / (double) flesh;
    }

    private static void expectBlock(net.minecraft.world.level.block.Block actual, net.minecraft.world.level.block.Block expected, String what)
    {
        expect(actual == expected, what + " should be " + expected + ", got " + actual);
    }

    /**
     * From this far off the tear, this many degrees round from its face, at the height of its middle.
     */
    private static void view(ClientGameTestContext context, TestServerContext server, Breach breach, double distance, float around, String name)
    {
        var core = breach.core();
        float height = BreachGrowth.tearHeight(breach.ribs());
        double angle = Math.toRadians(breach.yaw() + around);
        double fx = -Math.sin(angle), fz = Math.cos(angle);
        double midY = core.getY() + InvasionBalance.TEAR_LIFT + height * 0.5;
        aimFrom(context, server, core.getX() + 0.5 + fx * distance, Math.max(FLAT_FEET, midY - 1.6), core.getZ() + 0.5 + fz * distance,
                core.getX() + 0.5, midY, core.getZ() + 0.5, 20);
        context.takeScreenshot(name);
    }

    /**
     * Small steps across the tear's face, frozen, so any flicker in its pixels shows between frames.
     */
    private static void sweep(ClientGameTestContext context, TestServerContext server, Breach breach)
    {
        server.runCommand("tick freeze");
        var core = breach.core();
        double angle = Math.toRadians(breach.yaw());
        double fx = -Math.sin(angle), fz = Math.cos(angle);
        double midY = core.getY() + InvasionBalance.TEAR_LIFT + InvasionBalance.TEAR_HEIGHT_LAST * 0.5;
        for (int step = 0; step < 6; step++)
        {
            double side = step * 0.08;
            aimFrom(context, server, core.getX() + 0.5 + fx * 8 + fz * side, midY - 1.6, core.getZ() + 0.5 + fz * 8 - fx * side,
                    core.getX() + 0.5, midY, core.getZ() + 0.5, 4);
            context.takeScreenshot("breach-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }
}
