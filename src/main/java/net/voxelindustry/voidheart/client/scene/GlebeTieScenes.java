package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Role;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialCabbageBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.energy.grid.PylonBundle;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * Where the Glebe reaches the other constellations: a cradle learning Verdant among a ripe garden and a Verdant pylon growing a Ley strain far from any
 * line; a strain grafted into a made creature, and a labourer sowing its strain round its chime; and a Perennial Seed cut, planted once its creature
 * fell, and the cabbage opening on it.
 */
public final class GlebeTieScenes
{
    private static final Vec3 HAND  = new Vec3(0, 1.3, 0);
    private static final int  GREEN = 0x8FC46A;
    private static final int  RING  = 0xC9A0A8;

    private static final Genome MANTLE = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.SNARING, Allele.YIELDS, Allele.FIXED);
    private static final Genome VEINS  = Genome.pure(Allele.ROOT, Allele.RUNNER, Allele.CARRION, Allele.NOTHING, Allele.HUNGRY, Allele.YIELDS, Allele.FIXED);
    private static final Genome CROWN  = Genome.pure(Allele.CANOPY, Allele.SPORE, Allele.LIGHT, Allele.GLOW, Allele.NOURISHING, Allele.YIELDS, Allele.FIXED);

    private GlebeTieScenes()
    {
    }

    private static Vec3 ground(double x, double z)
    {
        return new Vec3(x, 0, z);
    }

    private static BlockState carpet(int stage, Allele feed)
    {
        return GlebeContent.GLEBE_CARPET.defaultBlockState().setValue(GlebeCellBlock.STAGE, stage)
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(feed))
                .setValue(GlebeCellBlock.YIELD, Allele.of(Locus.YIELD).indexOf(Allele.FRUIT));
    }

    private static AbominationDesign grafted(FrameSize size, FrameForm form, Calling calling, Genome strain, long seed)
    {
        return new AbominationDesign(size, form, size == FrameSize.SMALL ? BloodTier.MAKER : BloodTier.QUICKENED, List.of(AbominationPart.GRAFT), Set.of(),
                calling, seed, strain);
    }

    /**
     * A cradle among ripe, fed cells drinks from them and grows its azurium Verdant; set on a pylon, a Verdant bundle's field feeds a Ley strain with no
     * ley line near.
     */
    static Scene verdant()
    {
        var cradle = BlockPos.ZERO;
        var pylon = new BlockPos(6, 0, 1);
        var near = new SceneView(205, 32, 7, 0.5F, 0.6F, 0.5F);
        var wide = new SceneView(215, 38, 12, 3, 0.4F, 1);
        var scene = Scene.builder(id("verdant_growth"))
                .floor(-4, -4, 10, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        var garden = new ArrayList<BlockPos>();
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                if ((x != 0 || z != 0) && x * x + z * z <= 5)
                    garden.add(new BlockPos(x, 0, z));
        scene.step("garden", 100, near, above(cradle, 0.5F));
        for (int index = 0; index < garden.size(); index++)
            scene.place(4 + index * 2, garden.get(index), carpet(2, Allele.LIGHT));
        scene.place(30, cradle, CrystalContent.CRYSTAL_CRADLE.defaultBlockState());
        scene.highlight(34, scene.next(), cradle);
        scene.reach(40, scene.next(), above(cradle, 0.05F), 2.5F, GREEN);

        scene.use("growth", 150, near, above(cradle, 0.8F));
        scene.flight(6, 14, scene.at(22), new ItemStack(VoidHeartItems.AZURIUM_SHARD, 4), above(cradle, 2.6F), above(cradle, 0.6F));
        scene.click(18, above(cradle, 0.5F));
        for (int index = 0; index < garden.size(); index += 2)
            scene.link(30 + index * 3, scene.at(120), above(garden.get(index), 0.2F), above(cradle, 0.5F), GREEN, Scene.Flow.PULSE);
        scene.place(120, cradle.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(CrystalBundleBlock.HABIT, CrystalHabit.VERDANT));
        scene.puff(120, SceneFx.poof(above(cradle, 1.4F), new Vec3(0.4, 0.4, 0.4)));
        scene.highlight(124, scene.next(), cradle.above());

        scene.step("pylon", 170, wide, above(pylon, 0.5F));
        scene.place(6, pylon, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
        scene.place(16, pylon.above(), VoidHeartBlocks.SMALL_AZURIUM_BUNDLE.defaultBlockState().setValue(CrystalBundleBlock.HABIT, CrystalHabit.VERDANT));
        scene.reach(22, scene.next(), above(pylon, 0.05F), PylonBundle.SMALL.radius(), GREEN);
        scene.label(30, scene.next(), above(pylon.offset(0, 0, 3), 0.8F), Component.translatable("voidheart.scene.verdant_growth.no_line"));
        List<BlockPos> ley = List.of(new BlockPos(5, 0, 3), new BlockPos(6, 0, 3), new BlockPos(7, 0, 3), new BlockPos(5, 0, 4), new BlockPos(6, 0, 4),
                new BlockPos(4, 0, 3), new BlockPos(7, 0, 4), new BlockPos(8, 0, 3));
        for (int index = 0; index < ley.size(); index++)
        {
            scene.place(40 + index * 8, ley.get(index), carpet(0, Allele.LEY));
            scene.place(70 + index * 8, ley.get(index), carpet(1, Allele.LEY));
        }
        return scene.build();
    }

    /**
     * A scion laid at the organ becomes a creature's graft: an earth body under a mantle, a flesh body veined with roots, and a labourer whose runner
     * strain it sows where it walks round its chime.
     */
    static Scene livingSod()
    {
        var maker = ground(3.4, 4.2);
        var near = new SceneView(205, 26, 6, 1, 0.8F, 1);
        var yard = new SceneView(205, 36, 11, 0, 0.4F, 1.5F);
        var scene = Scene.builder(id("living_sod"))
                .floor(-6, -4, 6, 6, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        var earth = grafted(FrameSize.MEDIUM, FrameForm.EARTH, Calling.COMPANION, MANTLE, 0x50D0_0001L);
        var flesh = grafted(FrameSize.SMALL, FrameForm.FLESH, Calling.COMPANION, VEINS, 0x50D0_0002L);
        var spot = ground(1.5, 1.5);
        var fleshSpot = ground(-1.5, 1.8);
        scene.use("graft", 110, near, spot.add(0, 0.8, 0));
        scene.flight(6, 14, scene.at(20), ScionItem.of(MANTLE), maker.add(HAND), spot.add(0, 1.4, 0));
        scene.label(22, scene.next(), spot.add(0, 2.2, 0), Component.translatable("voidheart.scene.living_sod.reagent"));
        AbominationScenes.letOut(scene, 40, earth, maker, spot);
        scene.abomination(scene.at(52), earth, spot, List.of(), maker, List.of(), List.of());

        scene.step("flesh", 110, near, fleshSpot.add(0, 0.6, 0));
        AbominationScenes.letOut(scene, 10, flesh, maker, fleshSpot);
        scene.abomination(scene.at(22), flesh, fleshSpot, List.of(), maker, List.of(), List.of());
        scene.label(30, scene.next(), fleshSpot.add(0, 1.6, 0), Component.translatable("voidheart.scene.living_sod.meat"));

        // A labourer with a runner strain sows where it walks round its chime
        var labourer = grafted(FrameSize.SMALL, FrameForm.EARTH, Calling.LABOURER, MANTLE, 0x50D0_0003L);
        var start = ground(-3.5, 3.5);
        scene.use("sow", 200, yard, ground(-1, 3));
        var chime = AbominationContent.WIND_CHIME.defaultBlockState().setValue(net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock.FACING,
                net.minecraft.core.Direction.SOUTH);
        scene.place(4, new BlockPos(-4, 0, 1), chime.setValue(net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        scene.place(4, new BlockPos(-4, 1, 1), chime.setValue(net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        scene.actor(4, Moment.NEVER, new BlockPos(-4, 0, 1), Role.CHIME);
        scene.reach(10, scene.next(), ground(-3.5, 1.5), 4, RING);
        var walk = new ArrayList<Leg>();
        List<BlockPos> path = List.of(new BlockPos(-3, 0, 3), new BlockPos(-2, 0, 3), new BlockPos(-1, 0, 3), new BlockPos(-1, 0, 2), new BlockPos(-2, 0, 2));
        int at = 20;
        for (var step : path)
        {
            walk.add(new Leg(scene.at(at), ground(step.getX() + 0.5, step.getZ() + 0.5), 24));
            scene.place(at + 26, step, carpet(0, Allele.LIGHT));
            scene.place(at + 70, step, carpet(1, Allele.LIGHT));
            at += 30;
        }
        scene.abomination(scene.at(0), labourer, start, walk, ground(-1, 2), List.of(), List.of());

        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, maker, List.of(), spot, List.of(), Moment.NEVER);
        return scene.build();
    }

    /**
     * A seed cut with the sickle from a living creature for a Void Clot; the creature falls and lies fallow; its seed planted grows a cabbage through its
     * stages and, ripe, opens on the creature whole.
     */
    static Scene perennial()
    {
        var maker = ground(3, 3.6);
        var spot = ground(0.5, 0.5);
        var bed = new BlockPos(0, 0, 0);
        var near = new SceneView(205, 28, 6, 0.5F, 0.7F, 0.5F);
        var close = new SceneView(205, 32, 4.5F, 0.5F, 0.5F, 0.5F);
        var scene = Scene.builder(id("perennial"))
                .floor(-3, -3, 5, 5, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        var body = grafted(FrameSize.SMALL, FrameForm.EARTH, Calling.COMPANION, CROWN, 0x9E2E_0001L);
        scene.use("seed", 90, near, spot.add(0, 0.8, 0));
        scene.flight(6, 12, scene.at(18), new ItemStack(GlebeContent.SICKLE), maker.add(HAND), spot.add(0, 0.9, 0));
        scene.flight(8, 12, scene.at(20), new ItemStack(AbominationContent.VOID_CLOT), maker.add(HAND), spot.add(0, 0.9, 0));
        scene.click(18, spot.add(0, 0.6, 0));
        scene.flight(26, 14, scene.at(40), new ItemStack(AbominationContent.PERENNIAL_SEED), spot.add(0, 0.9, 0), maker.add(HAND));

        int falls = 30;
        scene.step("fallow", 90, near, spot.add(0, 0.5, 0));
        scene.abomination(new Moment(0, 0), body, spot, List.of(), maker, List.of(), List.of(Scene.Bout.hurt(scene.at(falls - 6))), scene.at(falls));
        scene.puff(falls + SceneFrame.DEATH_TICKS, SceneFx.poof(spot.add(0, 0.6, 0), new Vec3(0.4, 0.4, 0.4)));
        scene.label(falls + 26, scene.next(), spot.add(0, 1.4, 0), Component.translatable("voidheart.scene.perennial.held"));

        scene.use("plant", 70, close, above(bed, 0.2F));
        scene.flight(6, 12, scene.at(18), new ItemStack(AbominationContent.PERENNIAL_SEED), maker.add(HAND), above(bed, 0.1F));
        scene.click(16, above(bed, 0.05F));
        var cabbage = AbominationContent.PERENNIAL_CABBAGE.defaultBlockState();
        scene.place(18, bed, cabbage);

        scene.step("grow", 160, close, above(bed, 0.4F));
        scene.place(30, bed, cabbage.setValue(PerennialCabbageBlock.STAGE, 1));
        scene.place(70, bed, cabbage.setValue(PerennialCabbageBlock.STAGE, 2));
        scene.place(110, bed, cabbage.setValue(PerennialCabbageBlock.STAGE, 3));
        scene.label(20, scene.next(), above(bed, 1.4F), Component.translatable("voidheart.scene.perennial.feeds",
                AbominationBalance.perennialTicks(FrameSize.SMALL) / 1200));

        scene.step("open", 90, near, above(bed, 0.4F));
        scene.clear(30, bed);
        scene.puff(30, SceneFx.poof(above(bed, 0.4F), new Vec3(0.5, 0.4, 0.5)));
        scene.abomination(scene.at(30), body, spot, List.of(), maker, List.of(), List.of());

        scene.creature(new Moment(0, 0), EntityTypes.PLAYER, maker, List.of(), spot, List.of(), Moment.NEVER);
        return scene.build();
    }
}
