package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.glebe.GlebeYields;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.energy.fissure.SeepMath;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureContent;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Glebe's ties to runes and Abominations: a signalled Offering rune on blocks brings a sprouting cell on to grown, spending bone meal; a Change rune
 * answers a cell growing in front of it, its Offering bringing the cell on to ripe; a labourer reaps a ripe Fruit cell in its chime's ring and carries the
 * fruit to the chest; and a wounded Flesh companion grazes a ripe Nourishing cell of its maker's to mend.
 */
public class GlebeTiesClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos SIGNAL_BARREL = new BlockPos(20, CELL, 0);
    private static final BlockPos SIGNAL_CELL   = SIGNAL_BARREL.east();
    private static final BlockPos CHANGE_BARREL = new BlockPos(20, CELL, 4);
    private static final BlockPos CHANGE_CELL   = CHANGE_BARREL.east();
    private static final BlockPos TILTH_BARREL  = new BlockPos(20, CELL, 12);
    private static final BlockPos TILTH_CELL    = TILTH_BARREL.east();

    private static final BlockPos CHIME = new BlockPos(-20, CELL, 6);
    private static final BlockPos CHEST = CHIME.east();
    private static final BlockPos FRUIT = new BlockPos(-17, CELL, 8);

    private static final BlockPos PASTURE = new BlockPos(44, CELL, 0);

    private static final BlockPos FISSURE = new BlockPos(80, CELL, 0);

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
                run(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamerule random_tick_speed 0");
        server.runCommand("gamemode creative @a");
        tp(server, 22.5, CELL, -4.5);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            knowledge.grant(RuneGates.GRAVEN_FACES);
            for (var research : List.of("lammas", "rogation", "maker_of_life", "sinew_and_joint", "burden_and_hand"))
                knowledge.grant(id(research));
        });
        context.waitTicks(5);

        runes(context, server);
        tilth(context, server);
        labourer(context, server);
        grazing(context, server);
        seep(context, server);
    }

    /** A Seep-fed glebe grown ripe inside a fissure's spreading seep draws on it, and the seep spreads slower for it. */
    private static void seep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 64 " + GROUND + " -16 96 " + GROUND + " 16 grass_block");
        server.runCommand("fill 64 " + CELL + " -16 96 " + (CELL + 6) + " 16 air");
        tp(server, FISSURE.getX() - 6.5, CELL, -6.5);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidFissureContent.FISSURE_SEED));
            useOn(player, FISSURE.below());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var fissure = fissure(minecraft);
            fissure.setWidth(level, 3);
            fissure.setSeepRadius(level, 8);
            fissure.countDrawingGlebe(level, level.getGameTime());
            expect(!fissure.isDrawnOn(), "a seep with no glebe in it was drawn on");
        });

        plant(server, Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.SEEP, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED), FISSURE.east(2));
        context.waitTicks(2);
        server.runCommand("voidheart glebe grow " + GlebeBalance.RIPE_STEPS * 18);
        context.waitTicks(5);
        int ripe = server.computeOnServer(minecraft -> GlebeState.ripeCellsFedOn(minecraft.overworld(), Allele.SEEP, FISSURE,
                fissure(minecraft).seepRadius(minecraft.overworld().getGameTime())));
        expect(ripe > 0, "no Seep-fed cell ripened inside the seep");

        // The fissure counts the glebe on its own clock
        waitFor(context, server, 2 * VoidFissureBalance.GLEBE_COUNT_TICKS, "the fissure never noticed the " + ripe + " ripe Seep-fed cells in its seep",
                minecraft -> fissure(minecraft).isDrawnOn());
        server.runOnServer(minecraft ->
        {
            var fissure = fissure(minecraft);
            long now = minecraft.overworld().getGameTime();
            float minute = fissure.seepRadius(now + SeepMath.TICKS_PER_MINUTE) - fissure.seepRadius(now);
            expect(minute < VoidFissureBalance.SEEP_GROWTH_PER_MINUTE * 0.9F, "the drawn seep still spreads " + minute + " blocks a minute");
        });
        hideGui(context, true);
        aimFrom(context, server, FISSURE.getX() - 7.5, CELL + 4, -7.5, FISSURE.getX() + 0.5, CELL, 0.5);
        context.takeScreenshot("glebe-ties-seep");
        hideGui(context, false);
    }

    private static VoidFissureTile fissure(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(FISSURE) instanceof VoidFissureTile fissure)
            return fissure;
        throw new AssertionError("no fissure tore open at " + FISSURE.toShortString() + ", found " + minecraft.overworld().getBlockState(FISSURE));
    }

    /** A signalled Offering rune quickens a sprout to grown; a Change rune answers the cell growing and quickens it on to ripe. */
    private static void runes(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 18 " + GROUND + " -2 26 " + GROUND + " 6 grass_block");
        server.runCommand("fill 18 " + CELL + " -2 26 " + (CELL + 4) + " 6 air");
        var signalled = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var changed = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.CHANGE);
        for (var barrel : List.of(SIGNAL_BARREL, CHANGE_BARREL))
        {
            server.runCommand("setblock " + barrel.getX() + " " + barrel.getY() + " " + barrel.getZ() + " barrel[facing=east]");
            server.runOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(barrel)).setItem(0, new ItemStack(Items.BONE_MEAL, 3)));
        }
        plant(server, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED), SIGNAL_CELL);
        plant(server, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED), CHANGE_CELL);
        context.waitTicks(2);
        expect(stage(server, SIGNAL_CELL) == 0 && stage(server, CHANGE_CELL) == 0, "the two cells weren't planted as sprouts");
        // Change only reads on a complex's node, so both are laid as complexes of one
        lay(server, signalled, SIGNAL_BARREL);
        lay(server, changed, CHANGE_BARREL);
        context.waitTicks(20);
        expect(stage(server, SIGNAL_CELL) == 0, "the Offering rune quickened the cell before any signal");
        expect(boneMeal(server, CHANGE_BARREL) == 3, "the Change rune answered with nothing growing");

        server.runCommand("setblock " + (SIGNAL_BARREL.getX() - 1) + " " + CELL + " " + SIGNAL_BARREL.getZ() + " redstone_block");
        waitFor(context, server, 40, () -> "a signalled Offering rune on blocks never quickened the sprout, stage " + stage(server, SIGNAL_CELL),
                minecraft -> stage(minecraft, SIGNAL_CELL) == 1);
        expect(boneMeal(server, SIGNAL_BARREL) < 3, "quickening the cell spent no bone meal");

        server.runCommand("voidheart glebe grow " + GlebeBalance.GROWN_STEPS);
        waitFor(context, server, 60, () -> "a Change rune never answered the cell growing in front of it, stage " + stage(server, CHANGE_CELL)
                                           + ", bone meal " + boneMeal(server, CHANGE_BARREL), minecraft -> stage(minecraft, CHANGE_CELL) == 2);
        expect(boneMeal(server, CHANGE_BARREL) < 3, "the Change rune's Offering spent no bone meal");

        hideGui(context, true);
        aimFrom(context, server, 23.5, CELL + 2, -2.5, 20.5, CELL, 2.5, 5);
        context.takeScreenshot("glebe-ties-runes");
        hideGui(context, false);
    }

    /**
     * A Tilth rune watching a Fruit glebe answers only what befalls it after it is laid: not a reaping from before, which would have it quicken the grown
     * cell, nor a cell standing ripe; then, once the cell ripens again and is reaped
     * back to grown, its Offering on blocks quickens that cell to ripe again, spending bone meal.
     */
    private static void tilth(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 18 " + GROUND + " 10 26 " + GROUND + " 16 grass_block");
        server.runCommand("fill 18 " + CELL + " 10 26 " + (CELL + 4) + " 16 air");
        server.runCommand("setblock " + TILTH_BARREL.getX() + " " + TILTH_BARREL.getY() + " " + TILTH_BARREL.getZ() + " barrel[facing=east]");
        server.runOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(TILTH_BARREL)).setItem(0, new ItemStack(Items.BONE_MEAL, 3)));
        plant(server, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED), TILTH_CELL);
        server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 2));
        context.waitTicks(5);
        expect(stage(server, TILTH_CELL) == 2, "the cell before the Tilth rune didn't ripen, stage " + stage(server, TILTH_CELL));

        // Reaped before the rune is laid and left grown: were that replayed, the Offering would quicken it and spend bone meal
        expect(!server.computeOnServer(minecraft -> GlebeYields.reapFruit(minecraft.overworld(), TILTH_CELL)).isEmpty(), "the ripe cell gave no fruit");
        expect(stage(server, TILTH_CELL) == 1, "the reaped cell isn't grown, stage " + stage(server, TILTH_CELL));
        var tilth = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.COMPLEX_NODE, Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TILTH);
        lay(server, tilth, TILTH_BARREL);
        context.waitTicks(40);
        expect(stage(server, TILTH_CELL) == 1, "the Tilth rune answered a reaping from before it was laid, stage " + stage(server, TILTH_CELL));
        expect(boneMeal(server, TILTH_BARREL) == 3, "the Tilth rune answered what befell its glebe before it was laid");

        server.runCommand("voidheart glebe grow " + (GlebeBalance.RIPE_STEPS + 2));
        context.waitTicks(40);
        expect(stage(server, TILTH_CELL) == 2, "the cell before the Tilth rune didn't ripen again, stage " + stage(server, TILTH_CELL));

        var reaped = server.computeOnServer(minecraft -> GlebeYields.reapFruit(minecraft.overworld(), TILTH_CELL));
        expect(!reaped.isEmpty(), "the ripe cell before the Tilth rune gave no fruit");
        waitFor(context, server, 100, () -> "a Tilth rune never answered its cell being reaped, stage " + stage(server, TILTH_CELL)
                                            + ", bone meal " + boneMeal(server, TILTH_BARREL), minecraft -> stage(minecraft, TILTH_CELL) == 2);
        expect(boneMeal(server, TILTH_BARREL) < 3, "the Tilth rune's Offering spent no bone meal");

        hideGui(context, true);
        aimFrom(context, server, 23.5, CELL + 2, 9.5, 20.5, CELL, 12.5, 5);
        context.takeScreenshot("glebe-ties-tilth");
        hideGui(context, false);
    }

    /** A labourer let out by a chime reaps the ripe Fruit cell in its ring and carries the fruit to the chest against the chime. */
    private static void labourer(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -26 " + GROUND + " 0 -12 " + GROUND + " 14 grass_block");
        server.runCommand("fill -26 " + CELL + " 0 -12 " + (CELL + 6) + " 14 air");
        tp(server, -18.5, CELL, 2.5);
        context.waitTicks(5);
        plant(server, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.INERT, Allele.YIELDS, Allele.FIXED), FRUIT);
        context.waitTicks(2);
        server.runCommand("voidheart glebe grow " + GlebeBalance.RIPE_STEPS * 12);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> !reapedNear(minecraft, FRUIT)) && stage(server, FRUIT) == 2,
                "the Fruit clump never all ripened, stage " + stage(server, FRUIT));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lower = AbominationContent.WIND_CHIME.defaultBlockState().setValue(WindChimeBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(CHIME, lower.setValue(WindChimeBlock.HALF, DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(CHIME.above(), lower.setValue(WindChimeBlock.HALF, DoubleBlockHalf.UPPER));
            level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn small flesh arms+pouch labourer+jar");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (GlassJarItem.jarred(inventory.getItem(slot)) != null)
                {
                    player.setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItemNoUpdate(slot));
                    break;
                }
            useOn(player, new BlockPos(CHIME.getX() - 1, GROUND, CHIME.getZ() - 2));
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var bodies = bodies(minecraft, CHIME);
            expect(bodies.size() == 1, "expected the jar to let the labourer out, found " + bodies.size());
            var labourer = bodies.getFirst();
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.TENDING_BELL));
            player.setShiftKeyDown(true);
            player.interactOn(labourer, InteractionHand.MAIN_HAND, labourer.position());
            player.setShiftKeyDown(false);
            useOn(player, CHIME);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            expect(CHIME.equals(labourer.chime()), "expected the labourer to keep to the chime, keeps to " + labourer.chime());
        });

        // A Sessile strain grows a small clump, any of whose ripe cells the labourer may reap first
        waitFor(context, server, 1200, () -> "the labourer never reaped a ripe Fruit cell, stage " + stage(server, FRUIT),
                minecraft -> reapedNear(minecraft, FRUIT));
        hideGui(context, true);
        aimFrom(context, server, -18.5, CELL + 2, 2.5, -18, CELL, 7.5, 2);
        context.takeScreenshot("glebe-ties-labourer");
        hideGui(context, false);
        waitFor(context, server, 1200, "the labourer never carried the fruit to the chest", minecraft ->
                ((Container) minecraft.overworld().getBlockEntity(CHEST)).countItem(GlebeContent.GLEBE_FRUIT) >= 1);
    }

    /** A wounded Flesh companion walks to its maker's ripe Nourishing cell, grazes it back to grown and mends. */
    private static void grazing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 34 " + GROUND + " -8 54 " + GROUND + " 8 grass_block");
        server.runCommand("fill 34 " + CELL + " -8 54 " + (CELL + 6) + " 8 air");
        tp(server, 38.5, CELL, 0.5);
        context.waitTicks(5);
        plant(server, Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.NOTHING, Allele.NOURISHING, Allele.YIELDS, Allele.FIXED), PASTURE);
        context.waitTicks(2);
        server.runCommand("voidheart glebe grow " + GlebeBalance.RIPE_STEPS);
        context.waitTicks(5);
        expect(stage(server, PASTURE) == 2, "the Nourishing cell never ripened, stage " + stage(server, PASTURE));

        server.runCommand("execute as @a at @a run voidheart abomination spawn small flesh");
        context.waitTicks(5);
        var wounded = server.computeOnServer(minecraft ->
        {
            var bodies = bodies(minecraft, PASTURE);
            expect(bodies.size() == 1, "expected one Flesh companion, found " + bodies.size());
            var body = bodies.getFirst();
            body.setHealth(body.getMaxHealth() * 0.3F);
            return new float[] { body.getHealth(), body.getMaxHealth(), 0 };
        });
        var id = server.computeOnServer(minecraft -> bodies(minecraft, PASTURE).getFirst().getUUID());
        waitFor(context, server, 600, () -> "the wounded companion never grazed the ripe Nourishing cell, stage " + stage(server, PASTURE),
                minecraft -> stage(minecraft, PASTURE) == 1);
        float health = server.computeOnServer(minecraft -> ((Abomination) minecraft.overworld().getEntity(id)).getHealth());
        expect(health >= wounded[0] + wounded[1] * GlebeBalance.GRAZE_MEND * 0.9F, "grazing mended too little: " + wounded[0] + " to " + health
                                                                                      + " of " + wounded[1]);
        hideGui(context, true);
        aimFrom(context, server, 41.5, CELL + 2, -3.5, 44.5, CELL, 0.5, 2);
        context.takeScreenshot("glebe-ties-grazing");
        hideGui(context, false);
    }

    private static void plant(TestServerContext server, Genome genome, BlockPos cell)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(genome));
            useOn(player, cell.below());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
    }

    private static void lay(TestServerContext server, Rune rune, BlockPos block)
    {
        server.runOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), complex -> new LaidComplex(complex,
                        List.of(new LaidComplex.Node(rune, List.of(new RuneFace(block, Direction.EAST)))), List.of()),
                new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.OFFERING, FacePower.capacity(1)))));
    }

    private static List<Abomination> bodies(MinecraftServer minecraft, BlockPos near)
    {
        return minecraft.overworld().getEntitiesOfClass(Abomination.class, new AABB(near).inflate(24),
                body -> body.isAlive() && body.design().size() == FrameSize.SMALL);
    }

    private static int boneMeal(TestServerContext server, BlockPos barrel)
    {
        return server.computeOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(barrel)).countItem(Items.BONE_MEAL));
    }

    private static int stage(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> stage(minecraft, pos));
    }

    /** Whether a cell of the strain planted at the given block has been reaped back to grown. */
    private static boolean reapedNear(MinecraftServer minecraft, BlockPos planted)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        var cell = glebe.cell(planted.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        if (planting == null)
            return false;
        for (long position : planting.cells())
            if (stage(minecraft, BlockPos.of(position)) == 1)
                return true;
        return false;
    }

    private static int stage(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getBlockState(pos).getOptionalValue(GlebeCellBlock.STAGE).orElse(-1);
    }
}
