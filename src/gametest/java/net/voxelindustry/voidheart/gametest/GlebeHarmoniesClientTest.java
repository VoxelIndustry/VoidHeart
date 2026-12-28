package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeGathering;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.Arrays;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What two genes of a strain do together in the level. A Glow and Hungry carpet's light brings an idle husk to it from across a field; a Glow and Soporific
 * one's dulls a husk standing in it well past its edge. A Windborne Snaring strain slows a husk a few blocks off, and not one behind a wall. A canopy's fruit
 * gathers in its trunk, swells it, comes out by hand and through a hopper dug in under it, and spills with it; its sap comes out into bottles a hopper put
 * in. A Rhizome's sap fills a bottle held where it was planted. A Sessile Essence clump raises one bloom that pours for all of it.
 */
public class GlebeHarmoniesClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos LANTERN = new BlockPos(0, CELL, 0);
    private static final BlockPos VESPER  = new BlockPos(30, CELL, 0);
    private static final BlockPos WIND    = new BlockPos(50, CELL, 0);
    private static final BlockPos ORCHARD = new BlockPos(70, CELL + 2, 0);
    private static final BlockPos STILL   = new BlockPos(85, CELL + 2, 0);
    private static final BlockPos TAP     = new BlockPos(100, CELL, 0);
    private static final BlockPos BLOOM   = new BlockPos(115, CELL, 0);
    private static final BlockPos BURIED  = new BlockPos(135, GROUND, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                tpFlying(server, 60.5, CELL + 14, -12.5);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender();
                server.runCommand("fill -24 " + GROUND + " -12 125 " + GROUND + " 12 oak_planks");
                context.waitTicks(5);
                trunkGathers(context, server);
                rootsBringSapHome(context, server);
                clumpBlooms(context, server);
                freezeTime(server, "midnight");
                lanternLures(context, server);
                vesperLulls(context, server);
                windCarries(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static Genome strain(Allele habit, Allele spread, Allele yield, Allele temper)
    {
        return Genome.pure(habit, spread, Allele.LIGHT, yield, temper, Allele.YIELDS, Allele.FIXED);
    }

    /** Lays soil for a strain and grows it there until it is ripe, the player looking on from over it. */
    private static void raise(ClientGameTestContext context, TestServerContext server, Genome genome, BlockPos at, int half, int steps)
    {
        tpFlying(server, at.getX() + 0.5, CELL + 14, -12.5);
        waitFor(context, server, 200, "the ground at " + at + " never loaded", minecraft ->
                BlockPos.betweenClosedStream(at.offset(-20, 0, -12), at.offset(20, 0, 12)).allMatch(pos -> minecraft.overworld().isLoaded(pos)
                        && minecraft.overworld().shouldTickBlocksAt(ChunkPos.pack(pos))));
        server.runCommand("fill " + (at.getX() - half) + " " + GROUND + " " + (at.getZ() - half) + " " + (at.getX() + half) + " " + GROUND + " " + (at.getZ() + half) + " grass_block");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            expect(state.holds(level, at, genome.expressed(Locus.HABIT), player(minecraft).getUUID()), "nothing holds " + genome + " at " + at + ", " + level.getBlockState(at) + " over " + level.getBlockState(at.below()));
            int id = state.plant(level, genome, at, player(minecraft).getUUID()).id();
            state.grow(level, steps);
            expect(state.glebe().ripe(id).length > 0, genome + " never ripened");
        });
        context.waitTicks(5);
    }

    private static void grow(TestServerContext server, int steps)
    {
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).grow(minecraft.overworld(), steps));
    }

    private static void lanternLures(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        raise(context, server, strain(Allele.CARPET, Allele.RUNNER, Allele.GLOW, Allele.HUNGRY), LANTERN, 2, 240);
        freezeTime(server, "midnight");
        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.HUSK, -16.5, CELL, 0.5));
        waitFor(context, server, 400, () -> "the husk never came to the light, " + at(server), minecraft ->
                first(minecraft, EntityTypes.HUSK).position().distanceTo(Vec3.atBottomCenterOf(LANTERN)) < 5);
        hideGui(context, true);
        aimFrom(context, server, 5.5, CELL + 2.5, -5.5, -1, CELL + 0.5, 0.5);
        context.takeScreenshot("glebe-harmony-lantern");
        server.runCommand("kill @e[type=husk]");
    }

    private static String at(TestServerContext server)
    {
        return "stopping at " + server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).position());
    }

    private static void vesperLulls(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        raise(context, server, strain(Allele.CARPET, Allele.RUNNER, Allele.GLOW, Allele.SOPORIFIC), VESPER, 1, 240);
        freezeTime(server, "midnight");
        server.runOnServer(minecraft -> still(minecraft, VESPER.getX() + 6.5, VESPER.getZ() + 0.5));
        waitFor(context, server, 100, "a husk six blocks from the lamp in its light never grew drowsy", minecraft ->
                first(minecraft, EntityTypes.HUSK).hasEffect(VoidHeartEffects.DROWSY));
        server.runCommand("kill @e[type=husk]");
        context.waitTicks(30);
        server.runOnServer(minecraft -> still(minecraft, VESPER.getX() + 12.5, VESPER.getZ() + 0.5));
        context.waitTicks(60);
        expect(!server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).hasEffect(VoidHeartEffects.DROWSY)), "a husk out of the lamp's light grew drowsy");
        server.runCommand("kill @e[type=husk]");
        context.waitTicks(30);

        // As near as the first, but walled off from the lamp and lit by a torch of its own
        int wall = VESPER.getX() + 4;
        server.runCommand("fill " + wall + " " + CELL + " " + (VESPER.getZ() - 6) + " " + wall + " " + (CELL + 5) + " " + (VESPER.getZ() + 6) + " stone");
        server.runCommand("setblock " + (VESPER.getX() + 7) + " " + CELL + " " + VESPER.getZ() + " torch");
        context.waitTicks(5);
        server.runOnServer(minecraft -> still(minecraft, VESPER.getX() + 6.5, VESPER.getZ() + 0.5));
        context.waitTicks(100);
        expect(!server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).hasEffect(VoidHeartEffects.DROWSY)), "the lamp lulled a husk behind a wall, lit by a torch");
        server.runCommand("fill " + wall + " " + CELL + " " + (VESPER.getZ() - 6) + " " + wall + " " + (CELL + 5) + " " + (VESPER.getZ() + 6) + " air");
        waitFor(context, server, 100, "the husk never grew drowsy with the wall gone", minecraft -> first(minecraft, EntityTypes.HUSK).hasEffect(VoidHeartEffects.DROWSY));
        server.runCommand("setblock " + (VESPER.getX() + 7) + " " + CELL + " " + VESPER.getZ() + " air");
        server.runCommand("kill @e[type=husk]");
        context.waitTicks(30);
    }

    private static Husk still(MinecraftServer minecraft, double x, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, CELL, z);
        husk.setNoAi(true);
        return husk;
    }

    private static void windCarries(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        raise(context, server, strain(Allele.CARPET, Allele.SPORE, Allele.NOTHING, Allele.SNARING), WIND, 1, 360);
        // One in the open three blocks past the edge, one as far on the other side behind a wall, one out of its reach
        server.runCommand("fill 47 " + CELL + " -3 47 " + (CELL + 3) + " 3 stone");
        server.runOnServer(minecraft ->
        {
            still(minecraft, 54.5, 0.5).addTag("near");
            still(minecraft, 45.5, 0.5).addTag("walled");
            still(minecraft, 58.5, 0.5).addTag("far");
        });
        waitFor(context, server, 100, "the wind never slowed a husk three blocks off", minecraft -> slowed(minecraft, "near"));
        context.waitTicks(60);
        expect(!server.computeOnServer(minecraft -> slowed(minecraft, "walled")), "the wind went through a wall");
        expect(!server.computeOnServer(minecraft -> slowed(minecraft, "far")), "the wind reached a husk eight blocks off");
        hideGui(context, true);
        aimFrom(context, server, 53.5, CELL + 2.5, -6.5, 52, CELL + 0.5, 0.5);
        context.takeScreenshot("glebe-harmony-wind");
        server.runCommand("kill @e[type=husk]");

        // A root's comes up through the ground over it
        raise(context, server, strain(Allele.ROOT, Allele.SPORE, Allele.NOTHING, Allele.SNARING), BURIED, 1, 360);
        server.runOnServer(minecraft -> still(minecraft, BURIED.getX() + 4.5, 0.5).addTag("buried"));
        waitFor(context, server, 100, "a root's wind never slowed a husk three blocks off", minecraft -> slowed(minecraft, "buried"));
        server.runCommand("kill @e[type=husk]");
    }

    private static boolean slowed(MinecraftServer minecraft, String tag)
    {
        return minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> husk.entityTags().contains(tag)).stream().anyMatch(husk -> husk.hasEffect(MobEffects.SLOWNESS));
    }

    private static void trunkGathers(ClientGameTestContext context, TestServerContext server)
    {
        raise(context, server, strain(Allele.CANOPY, Allele.RUNNER, Allele.FRUIT, Allele.INERT), ORCHARD, 3, 600);
        var trunk = ORCHARD.below(2);
        grow(server, 40);
        int early = held(server, trunk);
        expect(early > 0, "nothing gathered in the canopy's trunk");
        grow(server, 3000);
        context.waitTicks(3);
        expect(held(server, trunk) == GlebeBalance.LARDER_HOLDS, "the trunk filled to " + held(server, trunk));
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(ORCHARD.below()).getValue(GlebeTrunkBlock.SWOLLEN)), "a full trunk isn't swollen");
        int ripe = ripe(server, ORCHARD);
        System.out.println("[Glebe harmonies] " + ripe + " ripe canopy cells, trunk held " + early + " early on");

        jade(context, server, trunk.above(), 70.5, CELL + 0.2, -2.2, "holds", "glebe-harmony-jade-trunk");
        // By hand, a stack of it
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, trunk);
            int picked = player.getInventory().countItem(GlebeContent.GLEBE_FRUIT);
            var level = minecraft.overworld();
            var left = GlebeState.get(level).larderAt(level, trunk);
            expect(picked == GlebeBalance.LARDER_HOLDS && (left == null || left.held() == 0), "a hand took " + picked + " fruit and left " + (left == null ? 0 : left.held()));
        });
        context.waitTicks(2);
        expect(ripe(server, ORCHARD) == ripe, "taking from the trunk set the canopy back");
        server.runCommand("clear @a");

        hideGui(context, true);
        aimFrom(context, server, 70.5, CELL + 0.6, -6.5, 70.5, CELL + 1, 0.5);
        context.takeScreenshot("glebe-harmony-trunk-thin");

        // A hopper dug in under it
        server.runCommand("setblock 70 " + GROUND + " 0 hopper");
        grow(server, 300);
        waitFor(context, server, 200, "the hopper took nothing out of the trunk", minecraft -> count(minecraft, trunk.below(), GlebeContent.GLEBE_FRUIT) >= 3);
        // Taken by the hopper within one tick, or the canopy may drop more in meanwhile
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int inHopper = count(minecraft, trunk.below(), GlebeContent.GLEBE_FRUIT);
            int inTrunk = GlebeState.get(level).larderAt(level, trunk).held();
            expect(HopperBlockEntity.suckInItems(level, (HopperBlockEntity) level.getBlockEntity(trunk.below())), "the hopper took nothing more from a trunk of " + inTrunk);
            int taken = count(minecraft, trunk.below(), GlebeContent.GLEBE_FRUIT) - inHopper;
            int left = GlebeState.get(level).larderAt(level, trunk).held();
            expect(taken > 0 && inTrunk - left == taken, "the hopper took " + taken + " fruit out of the trunk, which went from " + inTrunk + " to " + left);
        });
        server.runCommand("setblock 70 " + GROUND + " 0 grass_block");

        grow(server, 3000);
        context.waitTicks(5);
        context.takeScreenshot("glebe-harmony-trunk-swollen");

        // Cut down, it spills what it held
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(ORCHARD.below(), true));
        context.waitTicks(3);
        int spilled = dropped(server, ORCHARD, GlebeContent.GLEBE_FRUIT);
        expect(spilled == GlebeBalance.LARDER_HOLDS, "a full trunk cut down spilled " + spilled);
        server.runCommand("kill @e[type=item]");

        // Sap comes out into bottles alone
        raise(context, server, strain(Allele.CANOPY, Allele.RUNNER, Allele.SAP, Allele.THORNED), STILL, 3, 600);
        var still = STILL.below(2);
        grow(server, 3000);
        server.runCommand("setblock 85 " + GROUND + " 0 hopper");
        server.runCommand("setblock 84 " + CELL + " 0 hopper[facing=east]{Items:[{Slot:0b,id:\"minecraft:glass_bottle\",count:5}]}");
        waitFor(context, server, 400, "the hoppers never drew five bottles of sap", minecraft -> count(minecraft, still.below(), GlebeContent.GLEBE_SAP) == 5);
        expect(server.computeOnServer(minecraft -> count(minecraft, still.west(), Items.GLASS_BOTTLE)) == 0, "bottles were left in the hopper");
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            useOn(player(minecraft), still);
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(GlebeContent.GLEBE_SAP)) == 1, "a bottle drew no sap from the trunk");
        server.runCommand("clear @a");
    }

    private static void rootsBringSapHome(ClientGameTestContext context, TestServerContext server)
    {
        raise(context, server, strain(Allele.CARPET, Allele.RHIZOME, Allele.SAP, Allele.INERT), TAP, 3, 600);
        int ripe = ripe(server, TAP);
        expect(ripe > 8, "only " + ripe + " cells ripened round the tap");
        jade(context, server, TAP, TAP.getX() + 0.5, CELL + 0.2, -1.4, "tap", "glebe-harmony-jade-tap");
        // In creative a filled bottle is only added to a pack with none like it
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 8)));
        for (int taken = 1; taken <= 4; taken++)
        {
            server.runOnServer(minecraft -> useOn(player(minecraft), TAP));
            context.waitTicks(2);
            int bottles = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(GlebeContent.GLEBE_SAP));
            expect(bottles == taken, "bottle " + taken + " held to the tap drew " + bottles + " sap in all");
        }
        server.runCommand("gamemode creative @a");
        expect(ripe(server, TAP) == ripe - 4, "four bottles set back " + (ripe - ripe(server, TAP)) + " cells");
        server.runCommand("clear @a");
        // An Officiant right over the spent tap still finds its sap there
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            var trellis = TAP.above(3);
            GlebeState.get(level).setTrellis(trellis, owner);
            var sap = GlebeGathering.gatherings(minecraft, null).stream().filter(gathered -> gathered.id().equals("voidheart:glebe/sap")).findFirst().orElseThrow();
            var found = GlebeGathering.ripeFor(level, trellis, trellis.above(), owner, sap);
            expect(TAP.equals(found), "an Officiant looks for the sap at " + found);
            expect(GlebeGathering.take(level, found, sap).is(GlebeContent.GLEBE_SAP), "an Officiant drew no sap from the tap");
            GlebeState.get(level).removeTrellis(trellis);
        });
        expect(ripe(server, TAP) == ripe - 5, "an Officiant's bottle set back " + (ripe - 4 - ripe(server, TAP)) + " cells");
        hideGui(context, true);
        aimFrom(context, server, 100.5, CELL + 1.8, -4, 100.5, CELL, 0.5);
        context.takeScreenshot("glebe-harmony-taproot");
    }

    private static void clumpBlooms(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock 117 " + CELL + " 0 voidheart:ravenous_storage");
        raise(context, server, strain(Allele.CARPET, Allele.SESSILE, Allele.ESSENCE, Allele.INERT), BLOOM, 1, 360);
        // Now and then a cell of the clump is still a sprout by then, which pours nothing
        server.runOnServer(minecraft ->
        {
            var state = GlebeState.get(minecraft.overworld());
            int id = state.glebe().cell(BLOOM.asLong()).planting();
            for (int step = 0; step < 1000 && state.glebe().bloomOf(id).length < GlebeBalance.SESSILE_CELLS; step++)
                state.grow(minecraft.overworld(), 1);
            expect(state.glebe().bloomOf(id).length == GlebeBalance.SESSILE_CELLS, "the clump never grew whole");
        });
        context.waitTicks(5);
        var cells = server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return glebe.planting(glebe.cell(BLOOM.asLong()).planting()).cells();
        });
        long open = server.computeOnServer(minecraft -> Arrays.stream(cells)
                .filter(cell -> minecraft.overworld().getBlockState(BlockPos.of(cell)).getValue(GlebeCellBlock.YIELD) == GlebeCellBlock.BLOOM).count());
        expect(cells.length == GlebeBalance.SESSILE_CELLS && open == 1 && ripe(server, BLOOM) == 1,
                "a clump of " + cells.length + " raised " + open + " blooms on " + ripe(server, BLOOM) + " ripe cells");
        expect(server.computeOnServer(minecraft -> Arrays.stream(cells).anyMatch(cell -> BlockPos.of(cell).distManhattan(new BlockPos(117, CELL, 0)) == 1)),
                "the clump never reached the storage");
        // Within one tick, or a step of the glebe's own may come between
        int poured = server.computeOnServer(minecraft ->
        {
            long before = fiery(minecraft);
            GlebeState.get(minecraft.overworld()).grow(minecraft.overworld(), 10);
            return (int) (fiery(minecraft) - before);
        });
        expect(poured == 10 * GlebeBalance.SESSILE_CELLS * GlebeBalance.ESSENCE_PER_STEP, "the bloom poured " + poured + " in ten steps");
        var bloom = server.computeOnServer(minecraft -> BlockPos.of(GlebeState.get(minecraft.overworld()).glebe()
                .ripe(GlebeState.get(minecraft.overworld()).glebe().cell(BLOOM.asLong()).planting())[0]));
        jade(context, server, bloom, bloom.getX() + 0.5, CELL + 0.6, bloom.getZ() - 2.2, "leaves_head", "glebe-harmony-jade-bloom");
        hideGui(context, true);
        aimFrom(context, server, 113.2, CELL + 1.4, -2.8, 115.8, CELL + 0.2, 0.5);
        context.takeScreenshot("glebe-harmony-bloom");
    }

    private static long fiery(MinecraftServer minecraft)
    {
        return EssenceReceivers.at(minecraft.overworld(), new BlockPos(117, CELL, 0)).amountOf(EssenceRegistry.FIERY);
    }

    private static int held(TestServerContext server, BlockPos trunk)
    {
        return server.computeOnServer(minecraft ->
        {
            var larder = GlebeState.get(minecraft.overworld()).larderAt(minecraft.overworld(), trunk);
            return larder == null ? -1 : larder.held();
        });
    }

    private static int ripe(TestServerContext server, BlockPos cell)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return glebe.ripe(glebe.cell(cell.asLong()).planting()).length;
        });
    }

    private static int count(MinecraftServer minecraft, BlockPos hopper, Item item)
    {
        return ((HopperBlockEntity) minecraft.overworld().getBlockEntity(hopper)).countItem(item);
    }

    private static int dropped(TestServerContext server, BlockPos at, Item item)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4),
                drop -> drop.getItem().is(item)).stream().mapToInt(drop -> drop.getItem().getCount()).sum());
    }

    /** Looks at a block until Jade is told something of it by the server, and captures the tooltip. */
    private static void jade(ClientGameTestContext context, TestServerContext server, BlockPos block, double x, double y, double z, String told, String name)
    {
        hideGui(context, false);
        JadeSeen.cellData = null;
        aimFrom(context, server, x, y, z, block.getX() + 0.5, block.getY() + 0.1, block.getZ() + 0.5);
        context.waitFor(minecraft -> block.equals(JadeSeen.shown) && JadeSeen.cellData != null && JadeSeen.cellData.contains(told), 400);
        context.waitTicks(10);
        context.takeScreenshot(name);
    }
}
