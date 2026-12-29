package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureSown;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Verdure covers and what it leaves be: a build but not a shut room of it, plants kept to be put back, crops only once far enough along, glebes that
 * don't hold their ground, never what salt wards; how it lets clicks through, is cut and stays cut, and what it does to whoever stands in it.
 */
public class VerdureClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_FEET, REACH = 24, GROWS = 400;

    private static final BlockPos DOOR   = new BlockPos(8, G, 0), CHEST = new BlockPos(12, G, 2), BARREL = new BlockPos(5, G, 6), LEVER = new BlockPos(5, G, -7);
    private static final BlockPos WHEAT  = new BlockPos(-6, G, 6), OTHER_WHEAT = new BlockPos(-6, G, 8), POPPY = new BlockPos(-6, G, 3);
    private static final BlockPos SALT   = new BlockPos(-9, G, -4), HOLDING = new BlockPos(-2, G, -9), OWN = new BlockPos(-2, G, 9);
    /** Open ground with nothing by it, to stand on and to cut. */
    private static final BlockPos STANDS = new BlockPos(2, G, 12), CUTS = new BlockPos(-12, G, 4);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tpFlying(server, 0.5, G + 8, 0.5);
                context.waitTicks(20);
                run(server, "bud");
                run(server, "open");
                run(server, "monstrance at 100");
                run(server, "monstrance free");
                creeps(context, server);
                scene(context, server);
                covers(context, server);
                letsClicksThrough(context, server);
                putsBack(context, server);
                keepsWhatHangs(context, server);
                keepsBothHalves(context, server);
                comesInByAnOpenDoor(server);
                takesGlebes(server);
                turnsCrops(context, server);
                cut(context, server);
                standing(context, server);
                keepsApart(context, server);
                withers(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0 " + G + " 0 run voidheart invasion overgrowth " + command);
    }

    private static BlockState at(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getBlockState(pos);
    }

    private static boolean lies(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> at(minecraft, pos).is(Verdures.VERDURE));
    }

    private static int count(MinecraftServer minecraft, BlockPos from, BlockPos to, Predicate<BlockState> which)
    {
        int found = 0;
        for (var pos : BlockPos.betweenClosed(from, to))
            if (which.test(at(minecraft, pos)))
                found++;
        return found;
    }

    private static int patches(MinecraftServer minecraft, Predicate<BlockState> which)
    {
        return count(minecraft, new BlockPos(-20, G, -20), new BlockPos(20, G + 9, 20), state -> state.is(Verdures.VERDURE) && which.test(state));
    }

    /** By itself, out of nothing, as its ground ticks. */
    private static void creeps(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure reach 8");
        server.runCommand("gamerule random_tick_speed " + GROWS);
        waitFor(context, server, 1200, () -> "left to itself it grew " + server.computeOnServer(minecraft -> patches(minecraft, any -> true) + " patches, "
                + patches(minecraft, state -> state.getValue(VerdureBlock.STAGE) == VerdureBlock.RIPE) + " of them ripe"), minecraft ->
                patches(minecraft, state -> state.getValue(VerdureBlock.PART) == VerdureBlock.Part.PATCH && state.getValue(VerdureBlock.STAGE) == VerdureBlock.RIPE) > 60
                        && patches(minecraft, state -> state.getValue(VerdureBlock.PART) == VerdureBlock.Part.CROWN) > 1);
        server.runCommand("gamerule random_tick_speed 0");
        // Its edge is stretched by up to a few blocks
        expect(server.computeOnServer(minecraft -> count(minecraft, new BlockPos(-20, G, 16), new BlockPos(20, G + 9, 20), state -> state.is(Verdures.VERDURE))) == 0, "it grew past its reach");
        run(server, "verdure clear");
        expect(server.computeOnServer(minecraft -> patches(minecraft, any -> true)) == 0, "some of it was left once taken away");
    }

    private static void scene(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 8 " + G + " -4 14 " + (G + 4) + " 4 stone hollow");
        server.runCommand("setblock 8 " + (G + 1) + " 0 oak_door[facing=east,half=upper]");
        server.runCommand("setblock 8 " + G + " 0 oak_door[facing=east,half=lower]");
        server.runCommand("setblock 12 " + G + " 2 chest");
        server.runCommand("setblock 5 " + G + " 6 barrel");
        server.runCommand("setblock 6 " + G + " -7 stone");
        server.runCommand("setblock 5 " + G + " -7 lever[face=wall,facing=west]");
        for (var wheat : new BlockPos[] { WHEAT, OTHER_WHEAT })
        {
            server.runCommand("setblock " + wheat.getX() + " " + (G - 1) + " " + wheat.getZ() + " farmland[moisture=7]");
            server.runCommand("setblock " + wheat.getX() + " " + G + " " + wheat.getZ() + " wheat[age=5]");
        }
        server.runCommand("setblock " + POPPY.getX() + " " + G + " " + POPPY.getZ() + " poppy");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(SALT, VoidHeartBlocks.SALT_WARD.defaultBlockState());
            ((ChestBlockEntity) level.getBlockEntity(CHEST)).setItem(0, new ItemStack(Items.DIAMOND, 3));
        });
        context.waitTicks(20);
    }

    private static int stones(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> count(minecraft, new BlockPos(8, G, -4), new BlockPos(14, G + 4, 4), state -> state.is(Blocks.STONE)));
    }

    private static void covers(ClientGameTestContext context, TestServerContext server)
    {
        int built = stones(server);
        run(server, "verdure cover " + REACH);
        expect(lies(server, new BlockPos(11, G + 5, 0)), "it doesn't lie on a roof");
        expect(lies(server, new BlockPos(7, G + 3, 2)), "it doesn't lie on a wall");
        int inside = server.computeOnServer(minecraft -> count(minecraft, new BlockPos(9, G, -3), new BlockPos(13, G + 3, 3), state -> state.is(Verdures.VERDURE)));
        expect(inside == 0, inside + " patches of it lie in a shut room");
        expect(server.computeOnServer(minecraft -> count(minecraft, SALT.offset(-1, 0, -1), SALT.offset(1, 1, 1), state -> state.is(Verdures.VERDURE))) == 0, "it lies on salted ground");
        expect(lies(server, SALT.offset(3, 0, 0)), "it doesn't come up to the salt");
        expect(lies(server, POPPY), "a flower keeps it off");
        expect(server.computeOnServer(minecraft -> at(minecraft, WHEAT).is(Blocks.WHEAT)), "it took a crop before it was far enough along");
        int left = stones(server);
        expect(left == built, "of " + built + " stones it covered " + left + " are left");
        expect(server.computeOnServer(minecraft -> at(minecraft, LEVER).is(Blocks.LEVER) && at(minecraft, BARREL).is(Blocks.BARREL)), "it took a lever or a barrel");
        context.waitTicks(5);
        expectClient(context, "the client doesn't see it", minecraft -> minecraft.level.getBlockState(new BlockPos(11, G + 5, 0)).is(Verdures.VERDURE));
    }

    /** A hand on the leaves over a thing works the thing. */
    private static void letsClicksThrough(ClientGameTestContext context, TestServerContext server)
    {
        var over = BARREL.above();
        expect(lies(server, over), "nothing lies over the barrel");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        aimFrom(context, server, over.getX() + 0.5, over.getY() + 0.8, over.getZ() - 0.6, over.getX() + 0.5, over.getY() + 0.05, over.getZ() + 0.5, 10);
        expectClient(context, "the player isn't aiming at the leaves over the barrel", minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(over));
        rightClick(context);
        waitForClient(context, 40, "a barrel can't be opened through it", minecraft -> minecraft.gui.screen() != null && minecraft.player.containerMenu instanceof ChestMenu);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, 40, "the barrel never closed", minecraft -> minecraft.gui.screen() == null);
        tpFlying(server, 0.5, G + 8, 0.5);
    }

    private static void putsBack(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure clear");
        expect(server.computeOnServer(minecraft -> at(minecraft, POPPY).is(Blocks.POPPY)), "the flower it covered didn't come back");
        expect(server.computeOnServer(minecraft -> patches(minecraft, any -> true)) == 0, "some of it was left once taken away");
        context.waitTicks(2);
    }

    /** Vines hanging in the air from one it covers fall with it, and come back with it. */
    private static void keepsWhatHangs(ClientGameTestContext context, TestServerContext server)
    {
        var top = new BlockPos(-14, G + 5, -13);
        server.runCommand("fill -14 " + G + " -15 -14 " + (G + 5) + " -14 stone");
        for (int down = 0; down < 4; down++)
            server.runCommand("setblock " + top.getX() + " " + (top.getY() - down) + " " + top.getZ() + " vine[north=true]");
        // Only the uppermost has anything behind it
        server.runCommand("fill -14 " + G + " -14 -14 " + (G + 4) + " -14 air");
        context.waitTicks(5);
        expect(vines(server, top) == 4, "only " + vines(server, top) + " of the four vines hang to begin with");
        run(server, "verdure cover " + REACH);
        expect(lies(server, top), "it doesn't lie over the vine that holds the others");
        context.waitTicks(5);
        run(server, "verdure clear");
        context.waitTicks(5);
        expect(vines(server, top) == 4, vines(server, top) + " of the four vines came back");
        server.runCommand("fill -14 " + G + " -15 -14 " + (G + 5) + " -13 air");
    }

    private static int vines(TestServerContext server, BlockPos top)
    {
        return server.computeOnServer(minecraft -> count(minecraft, top.below(3), top, state -> state.is(Blocks.VINE)));
    }

    /** A plant two blocks tall cut free at its foot waits for its upper half to be cleared, then stands there whole. */
    private static void keepsBothHalves(ClientGameTestContext context, TestServerContext server)
    {
        var foot = new BlockPos(14, G, -12);
        server.runCommand("fill 14 " + G + " -13 14 " + (G + 1) + " -13 stone");
        server.runOnServer(minecraft -> DoublePlantBlock.placeAt(minecraft.overworld(), Blocks.ROSE_BUSH.defaultBlockState(), foot, Block.UPDATE_ALL));
        run(server, "verdure cover " + REACH);
        expect(lies(server, foot) && lies(server, foot.above()), "it doesn't lie over both halves of a bush");
        destroys(server, foot, ItemStack.EMPTY);
        context.waitTicks(3);
        expect(!lies(server, foot) && lies(server, foot.above()), "a bare blow doesn't take the lower patch alone");
        destroys(server, foot.above(), ItemStack.EMPTY);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> halfOf(minecraft, foot, DoubleBlockHalf.LOWER) && halfOf(minecraft, foot.above(), DoubleBlockHalf.UPPER)),
                "a bush cut free half by half isn't whole again");
        run(server, "verdure clear");
        server.runCommand("fill 14 " + G + " -13 14 " + (G + 1) + " -12 air");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce forget");
        server.runCommand("kill @e[type=item]");
        context.waitTicks(2);
    }

    private static boolean halfOf(MinecraftServer minecraft, BlockPos pos, DoubleBlockHalf half)
    {
        var state = at(minecraft, pos);
        return state.is(Blocks.ROSE_BUSH) && state.getValue(DoublePlantBlock.HALF) == half;
    }

    private static void comesInByAnOpenDoor(TestServerContext server)
    {
        server.runCommand("setblock 8 " + (G + 1) + " 0 oak_door[facing=east,half=upper,open=true] strict");
        server.runCommand("setblock 8 " + G + " 0 oak_door[facing=east,half=lower,open=true] strict");
        run(server, "verdure cover " + REACH);
        int inside = server.computeOnServer(minecraft -> count(minecraft, new BlockPos(9, G, -3), new BlockPos(13, G + 3, 3), state -> state.is(Verdures.VERDURE)));
        expect(inside > 20, "only " + inside + " patches came in by an open door");
        expect(server.computeOnServer(minecraft -> at(minecraft, DOOR).is(Blocks.OAK_DOOR)), "it took the door");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(CHEST) instanceof ChestBlockEntity chest && chest.getItem(0).getCount() == 3), "it touched a chest");
        run(server, "verdure clear");
    }

    /** Its founder's own strain is its own; a ripe glebe that holds its ground keeps it. */
    private static void takesGlebes(TestServerContext server)
    {
        run(server, "verdure strain light fruit inert");
        var founder = WildStock.PLAIN.bent(Allele.LIGHT).bent(Allele.FRUIT).bent(Allele.INERT);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            int own = state.plant(level, founder, OWN, null).id();
            int holds = state.plant(level, WildStock.PLAIN.bent(Allele.SESSILE).bent(Allele.HOLDS), HOLDING, player(minecraft).getUUID()).id();
            state.grow(level, 60, planting -> planting == own || planting == holds);
        });
        expect(server.computeOnServer(minecraft -> GlebeContent.isCell(at(minecraft, OWN)) && GlebeContent.isCell(at(minecraft, HOLDING))), "the glebes to contest never grew");
        run(server, "verdure cover " + REACH);
        expect(lies(server, OWN), "its founder's own strain keeps it off");
        expect(server.computeOnServer(minecraft -> GlebeContent.isCell(at(minecraft, HOLDING))), "it took a ripe glebe that holds its ground");
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().cell(OWN.asLong()) == null), "a glebe it took is still kept");
    }

    private static void turnsCrops(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "monstrance stage orchard");
        var weed = POPPY.north(5);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(weed, GlebeContent.VOID_WEED.defaultBlockState()));
        run(server, "verdure cover " + REACH);
        expect(lies(server, weed), "a weed doesn't turn from the Orchard on");
        expect(lies(server, WHEAT) && lies(server, OTHER_WHEAT), "crops don't turn from the Orchard on");
        destroys(server, WHEAT, ItemStack.EMPTY);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypes.ITEM, item -> item.getItem().is(Items.WHEAT_SEEDS)).size() == 1), "a crop cut free gave no seeds");
        expect(server.computeOnServer(minecraft -> at(minecraft, WHEAT).isAir()), "a crop cut free stands there again");
        run(server, "verdure clear");
        expect(server.computeOnServer(minecraft -> at(minecraft, OTHER_WHEAT).is(Blocks.WHEAT) && at(minecraft, OTHER_WHEAT).getValue(CropBlock.AGE) == 5), "a crop it let go isn't as it was");
        expect(server.computeOnServer(minecraft -> at(minecraft, weed).is(GlebeContent.VOID_WEED)), "a weed it let go didn't come back");
        server.runCommand("kill @e[type=item]");
    }

    private static void destroys(TestServerContext server, BlockPos pos, ItemStack with)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, with);
            player.gameMode.destroyBlock(pos);
        });
    }

    private static boolean spared(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID()));
    }

    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure cover " + REACH + " 1");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce spare");
        expect(spared(server), "the player isn't spared to begin with");
        server.runCommand("gamemode survival @a");
        destroys(server, CUTS, ItemStack.EMPTY);
        context.waitTicks(3);
        expect(!spared(server), "it forgives a cut");
        expect(!lies(server, CUTS) && lies(server, CUTS.west()) && lies(server, CUTS.north()), "a bare blow doesn't take one patch");
        var other = CUTS.south(6);
        destroys(server, other, new ItemStack(GlebeContent.SICKLE));
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> count(minecraft, other.offset(-1, 0, -1), other.offset(1, 0, 1), state -> state.is(Verdures.VERDURE))) == 0, "a sickle leaves some of what is round its cut");
        expect(lies(server, other.west(2)), "a sickle cuts further than a block round");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypes.ITEM, any -> true).isEmpty()), "cut, it drops something");

        server.runCommand("gamemode creative @a");
        server.runCommand("gamerule random_tick_speed " + GROWS);
        context.waitTicks(40);
        expect(!lies(server, CUTS), "it grew back at once where it was cut");
        server.runCommand("gamerule random_tick_speed 0");
        long until = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) + 6000;
        server.runCommand("tick sprint 6000");
        waitFor(context, server, 6100, "five minutes never passed", minecraft -> minecraft.overworld().getGameTime() >= until);
        server.runCommand("gamerule random_tick_speed " + GROWS);
        waitFor(context, server, 400, "it never grew back where it was cut", minecraft -> at(minecraft, CUTS).is(Verdures.VERDURE));
        server.runCommand("gamerule random_tick_speed 0");
    }

    /** Its founder gnaws whoever it doesn't spare. It mends everyone, and none hunger in it. */
    private static void standing(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure strain light fruit hungry");
        run(server, "verdure cover " + REACH);
        expect(lies(server, STANDS), "nothing lies where the player is to stand");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce forget");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce spare");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).getAbilities().flying = false);
        tp(server, STANDS.getX() + 0.5, G, STANDS.getZ() + 0.5);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(8);
            player.getFoodData().setFoodLevel(10);
            player.getFoodData().setSaturation(0);
            player.causeFoodExhaustion(30);
        });
        context.waitTicks(200);
        float mended = server.computeOnServer(minecraft -> player(minecraft).getHealth()) - 8;
        expect(mended >= 4 && mended <= 6, "ten seconds in it mended " + mended);
        expect(server.computeOnServer(minecraft -> player(minecraft).getFoodData().getFoodLevel()) == 10, "whoever stands in it hungers");
        expect(server.computeOnServer(minecraft -> VoidExposure.depthAt(player(minecraft))) == CorruptionBalance.VERDURE_ORCHARD, "corruption doesn't climb in it as deep as it is far along");
        server.runCommand("execute as @a run voidheart invasion overgrowth truce break");
        server.runOnServer(minecraft -> player(minecraft).setHealth(20));
        context.waitTicks(120);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) < 20, "its founder's temper isn't laid on whoever it doesn't spare");
        server.runCommand("gamemode creative @a");
        tpFlying(server, 0.5, G + 8, 0.5);
    }

    /** Each chunk whose Verdure is whose, by where that one stands. */
    private static Map<ChunkPos, BlockPos> sowers(MinecraftServer minecraft)
    {
        var sowers = new HashMap<ChunkPos, BlockPos>();
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++)
            {
                var sown = minecraft.overworld().getChunk(x, z).getAttached(VerdureSown.SOWN);
                if (sown != null)
                    sowers.put(new ChunkPos(x, z), sown.from());
            }
        return sowers;
    }

    private static int crowns(MinecraftServer minecraft, BlockPos about)
    {
        return count(minecraft, about.offset(-12, 0, -12), about.offset(12, 9, 12), state -> state.is(Verdures.VERDURE) && state.getValue(VerdureBlock.PART) == VerdureBlock.Part.CROWN);
    }

    /** Where a daughter roots in its mother's Verdure, what climbs in a chunk stays whose it was: a chunk tells of one strain alone. */
    private static void keepsApart(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "verdure clear");
        run(server, "verdure cover 30 0");
        server.runCommand("execute positioned 0 " + G + " 0 rotated -90 0 run voidheart invasion overgrowth daughter root 24");
        context.waitTicks(10);
        var daughter = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.DAUGHTER_FLOWER).blockPosition());
        var before = server.computeOnServer(VerdureClientTest::sowers);
        expect(before.containsKey(ChunkPos.containing(daughter)) && !before.containsValue(daughter), "its mother's doesn't lie where the daughter roots: " + before);
        int stood = server.computeOnServer(minecraft -> crowns(minecraft, daughter));
        server.runCommand("gamerule random_tick_speed " + GROWS);
        waitFor(context, server, 1200, () -> "nothing climbed round the daughter, " + stood + " crowns at first", minecraft -> crowns(minecraft, daughter) > stood + 3);
        context.waitTicks(100);
        server.runCommand("gamerule random_tick_speed 0");
        var after = server.computeOnServer(VerdureClientTest::sowers);
        before.forEach((chunk, from) -> expect(from.equals(after.get(chunk)), "the Verdure of " + chunk + " went from " + from + " to " + after.get(chunk)));
        run(server, "daughter forget");
        context.waitTicks(5);
    }

    private static void withers(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "monstrance forget");
        server.runCommand("gamerule random_tick_speed " + GROWS);
        waitFor(context, server, 600, () -> server.computeOnServer(minecraft -> patches(minecraft, any -> true)) + " patches of it are left with its flower gone",
                minecraft -> patches(minecraft, any -> true) == 0);
        expect(server.computeOnServer(minecraft -> at(minecraft, POPPY).is(Blocks.POPPY)), "the flower it covered didn't come back as it withered");
    }
}
