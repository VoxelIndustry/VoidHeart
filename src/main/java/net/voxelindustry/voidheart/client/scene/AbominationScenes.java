package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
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
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.jar.JarredAbomination;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.FLOOR;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.above;
import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * Abominations: one knitted at an organ and let out of its jar, a guardian keeping its wind chime's ring, and a labourer working one.
 */
public final class AbominationScenes
{
    /** The body the organ scene knits, which its console's renderer draws rising out of the font. */
    public static final AbominationDesign MADE = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER,
            List.of(AbominationPart.LEGS, AbominationPart.CLAWS), Set.of(), Calling.COMPANION, 0x5EED_0F_11FEL);

    private static final AbominationDesign GUARDIAN = new AbominationDesign(FrameSize.SMALL, FrameForm.EARTH, BloodTier.MAKER,
            List.of(AbominationPart.LEGS, AbominationPart.CLAWS), Set.of(), Calling.GUARDIAN, 0x6A7D_1A4EL);

    private static final AbominationDesign LABOURER = new AbominationDesign(FrameSize.SMALL, FrameForm.METAL, BloodTier.MAKER,
            List.of(AbominationPart.LEGS, AbominationPart.ARMS, AbominationPart.POUCH), Set.of(), Calling.LABOURER, 0x1AB0_0E5L);

    private static final Direction FACING = Direction.SOUTH;
    private static final BlockPos  ORIGIN = BlockPos.ZERO;

    private static final int HYMN_TICKS  = 5 * OrganHymn.BAR * OrganHymn.BEAT;
    private static final int RING_RGB    = 0xC9A0A8;
    private static final Vec3 HAND       = new Vec3(0, 1.3, 0);

    private static final int ORGAN_LAYING = 3;

    private static final int CHIME_FREED = 1;
    private static final int CHIME_FOE   = 3;

    private static final int LABOUR_FREED = 1;
    private static final int LABOUR_HAUL  = 2;

    private AbominationScenes()
    {
    }

    /** A filled jar, drawn with its creature stirring inside as the game draws one. */
    private static ItemStack jarred(AbominationDesign design)
    {
        var stack = new ItemStack(AbominationContent.GLASS_JAR);
        var id = new UUID(0, design.seed());
        stack.set(VoidHeartDataComponents.JARRED, new JarredAbomination(design, id, id, CustomData.EMPTY));
        return stack;
    }

    private static BlockState chime(DoubleBlockHalf half)
    {
        return AbominationContent.WIND_CHIME.defaultBlockState().setValue(WindChimeBlock.FACING, FACING).setValue(WindChimeBlock.HALF, half);
    }

    private static void placeChime(Scene.Builder scene, int offset)
    {
        scene.place(offset, ORIGIN, chime(DoubleBlockHalf.LOWER));
        scene.place(offset, ORIGIN.above(), chime(DoubleBlockHalf.UPPER));
    }

    private static Vec3 ground(double x, double z)
    {
        return new Vec3(x, 0, z);
    }

    /** The maker throwing a filled jar down and the creature in it standing up where it lands. */
    private static void letOut(Scene.Builder scene, int offset, AbominationDesign design, Vec3 maker, Vec3 spot)
    {
        scene.flight(offset, 12, scene.at(offset + 12), jarred(design), maker.add(HAND), spot.add(0, 0.3, 0));
        scene.click(offset + 10, spot.add(0, 0.1, 0));
        scene.puff(offset + 12, SceneFx.poof(spot.add(0, 0.4, 0), new Vec3(0.3, 0.3, 0.3)));
    }

    /**
     * Console, pipes and font laid out, the frame, its reagents and a jar laid in, then the hymn knitting the body out of the font as it bleeds its maker,
     * and the jar it fills let out.
     */
    static Scene organ()
    {
        var font = OrganLayout.font(ORIGIN, FACING);
        var maker = ground(1.95, 2.6);
        var consoleFace = new Vec3(0.5, 0.7, 1.05);
        var close = new SceneView(205, 24, 6, 0.5F, 1, 0.5F);
        var whole = new SceneView(205, 26, 7, 0.5F, 1, 0.8F);
        var hymn = new SceneView(205, 24, 5, 0.8F, 0.8F, 1.6F);
        var freed = new SceneView(205, 30, 6.5F, 1.4F, 0.6F, 3.4F);

        var scene = Scene.builder(id("amalgamation_organ"))
                .floor(-2, -2, 3, 5, -1, FLOOR.defaultBlockState());

        scene.step("console", 50, close, above(ORIGIN, 1));
        scene.place(6, ORIGIN, AbominationContent.AMALGAMATION_ORGAN.defaultBlockState().setValue(AmalgamationOrganBlock.FACING, FACING));

        scene.step("pipes", 90, whole, above(ORIGIN.north(), 1.5F));
        var pipes = OrganLayout.rank(ORIGIN, FACING, 1);
        for (int index = 0; index < pipes.size(); index++)
        {
            var pos = pipes.get(index);
            scene.place(6 + index * 6, pos, AbominationContent.ORGAN_PIPE.defaultBlockState()
                    .setValue(OrganPipeBlock.AXIS, Direction.Axis.X)
                    .setValue(OrganPipeBlock.MOUTH, pos.getY() == OrganLayout.mouthHeight(1)));
        }

        scene.step("font", 60, whole, above(font, 1));
        scene.place(6, font, AbominationContent.ORGAN_FONT.defaultBlockState());
        scene.highlight(10, scene.next(), font);

        scene.use("laying", 110, close, consoleFace);
        var laid = List.of(new ItemStack(AbominationContent.FRAMES.get(FrameSize.SMALL).get(FrameForm.FLESH)), new ItemStack(AbominationContent.HOLLOW_FEMUR),
                new ItemStack(AbominationContent.SEVERED_CHELA), new ItemStack(AbominationContent.GLASS_JAR));
        for (int index = 0; index < laid.size(); index++)
            scene.flight(8 + index * 14, 12, scene.at(20 + index * 14), laid.get(index), maker.add(HAND), consoleFace);
        scene.click(84, consoleFace);

        scene.step("hymn", HYMN_TICKS + 40, hymn, above(font, 1));
        scene.actor(0, Moment.NEVER, ORIGIN, Role.KNITTING, scene.at(0), null, Scene.THEME, HYMN_TICKS);
        var out = Vec3.atLowerCornerOf(FACING.getUnitVec3i());
        int draughts = MakingRules.blood(MADE);
        var bled = new ArrayList<Bout>();
        for (int tick = 0; tick < HYMN_TICKS; tick++)
        {
            for (var note : OrganHymn.at(tick, HYMN_TICKS, MADE.seed(), 1))
            {
                var mouth = OrganLayout.mouth(ORIGIN, FACING, OrganLayout.voiceRank(note.voice(), 1), OrganLayout.pipeFor(note.semitone()));
                scene.puff(tick, SceneFx.breath(mouth, out));
                scene.puff(tick, SceneFx.glint(mouth));
            }
            if (MakingRules.drawsOn(tick, draughts, HYMN_TICKS))
            {
                bled.add(Bout.hurt(scene.at(tick)));
                scene.particles(tick, scene.at(tick + 6), SceneFx.draught(maker.add(0, 1.1, 0), above(font, OrganLayout.FONT_SURFACE)));
            }
        }

        scene.use("release", 110, freed, maker);
        var spot = ground(1.2, 4.4);
        scene.flight(4, 12, scene.at(16), jarred(MADE), consoleFace, maker.add(HAND));
        letOut(scene, 30, MADE, maker, spot);
        scene.abomination(scene.at(42), MADE, spot, List.of(new Leg(scene.at(58), ground(2.5, 3.7), 22)), maker, List.of(), List.of());

        scene.creature(new Moment(ORGAN_LAYING, 0), EntityTypes.PLAYER, maker, List.of(), above(ORIGIN, 1), List.of(), Moment.NEVER, Map.of(), bled);
        return scene.build();
    }

    /**
     * A wind chime set down, a guardian let out beside it and the ring it keeps, then a zombie walking into the ring: the chime rings out and the
     * guardian puts it down.
     */
    static Scene chime()
    {
        var maker = ground(3.2, 3.4);
        var post = ground(2.4, 1.6);
        var close = new SceneView(205, 22, 6, 0.5F, 1.2F, 0.5F);
        var near = new SceneView(205, 28, 8, 1.5F, 0.6F, 2);
        var ring = new SceneView(205, 48, 27, 0.5F, 0, 0.5F);
        var fight = new SceneView(205, 30, 10, -3.4F, 0.6F, 3);
        float radius = (float) AbominationBalance.RING;

        var scene = Scene.builder(id("wind_chime"))
                .floor(-12, -12, 12, 12, -1, Blocks.GRASS_BLOCK.defaultBlockState());

        scene.step("chime", 70, close, above(ORIGIN, 1.5F));
        placeChime(scene, 6);
        int alarm = 32;
        int falls = 108;
        scene.actor(6, Moment.NEVER, ORIGIN, Role.CHIME, new Moment(CHIME_FOE, alarm), null, Scene.THEME, falls + 10 - alarm);

        scene.use("release", 100, near, post);
        letOut(scene, 20, GUARDIAN, maker, post);

        scene.step("ring", 100, ring, above(ORIGIN, 0));
        scene.reach(6, Moment.NEVER, above(ORIGIN, 0), radius, RING_RGB);
        scene.measure(14, scene.next(), above(ORIGIN, 0.05F), above(ORIGIN, 0.05F).add(radius, 0, 0), EnergyScenes.blocks((int) radius), RING_RGB);

        scene.step("foe", 170, fight, ground(-3, 3));
        // The zombie crosses the ring about halfway along its walk, and the chime rings out from then until it falls
        var foeStart = ground(-13, 4.5);
        var foeStand = ground(-4.4, 3.2);
        var guardStand = ground(-3.4, 3.0);
        int[] bites = { 74, 90, 106 };
        var hurt = new ArrayList<Bout>();
        var bitesAt = new ArrayList<Moment>();
        for (int bite : bites)
        {
            bitesAt.add(scene.at(bite));
            hurt.add(Bout.hurt(scene.at(bite)));
        }
        scene.creature(scene.at(0), EntityTypes.ZOMBIE, foeStart, List.of(new Leg(scene.at(0), foeStand, 66)), guardStand,
                List.of(scene.at(82), scene.at(98)), scene.at(falls), Map.of(), hurt);
        scene.puff(falls + SceneFrame.DEATH_TICKS, SceneFx.poof(foeStand.add(0, 1, 0), new Vec3(0.4, 0.7, 0.4)));

        scene.abomination(new Moment(CHIME_FREED, 32), GUARDIAN, post, List.of(
                        new Leg(new Moment(CHIME_FOE, alarm + 4), guardStand, 34),
                        new Leg(new Moment(CHIME_FOE, falls + SceneFrame.DEATH_TICKS + 6), post, 34)),
                foeStand, bitesAt, List.of());

        scene.creature(new Moment(CHIME_FREED, 0), EntityTypes.PLAYER, maker, List.of(), post, List.of(), Moment.NEVER);
        return scene.build();
    }

    private static BlockState wheat(int age)
    {
        return Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age);
    }

    /**
     * A labourer let out by a chime with a barrel against its post, hauling loose things into the barrel, then reaping a row of ripe wheat, planting each
     * back, and carrying the sheaves home.
     */
    static Scene labourer()
    {
        var maker = ground(3.6, 3.6);
        var post = ground(2.9, 2.3);
        var barrel = ORIGIN.east();
        var atBarrel = ground(2.65, 0.5);
        // Every place it works lies to its west, so it settles facing that way: toward a crop, a barrel or what it picks up
        var west = ground(-200, 2);
        var near = new SceneView(205, 24, 7, 1, 1, 0.5F);
        var yard = new SceneView(205, 34, 10, 0, 0.4F, 2.4F);

        var farmland = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        var grass = Blocks.GRASS_BLOCK.defaultBlockState();
        var scene = Scene.builder(id("labourer"))
                .floor(-6, -2, 5, -1, -1, grass)
                .floor(-6, 0, -5, 3, -1, grass)
                .floor(-2, 0, 5, 3, -1, grass)
                .floor(-6, 4, 5, 6, -1, grass)
                .floor(-4, 0, -3, 3, -1, farmland);

        scene.step("depot", 80, near, above(barrel, 1));
        placeChime(scene, 6);
        scene.actor(6, Moment.NEVER, ORIGIN, Role.CHIME);
        scene.place(16, barrel, Blocks.BARREL.defaultBlockState());
        scene.highlight(20, scene.next(), barrel);
        for (int x = -4; x <= -3; x++)
            for (int z = 0; z <= 3; z++)
                scene.place(0, new BlockPos(x, 0, z), wheat(CropBlock.MAX_AGE));

        scene.use("release", 90, near, post);
        letOut(scene, 20, LABOURER, maker, post);

        scene.step("haul", 140, yard, ground(1.5, 3));
        var bone = ground(4.2, 5.0);
        var flesh = ground(-1.0, 5.2);
        scene.flight(0, 0, scene.at(34), new ItemStack(Items.BONE), bone.add(0, 0.15, 0), bone.add(0, 0.15, 0));
        scene.flight(0, 0, scene.at(78), new ItemStack(Items.ROTTEN_FLESH), flesh.add(0, 0.15, 0), flesh.add(0, 0.15, 0));
        scene.flight(122, 8, scene.at(130), new ItemStack(Items.BONE), atBarrel.add(0, 0.8, 0), above(barrel, 0.6F));
        scene.flight(128, 8, scene.at(136), new ItemStack(Items.ROTTEN_FLESH), atBarrel.add(0, 0.8, 0), above(barrel, 0.6F));

        scene.step("reap", 180, yard, ground(-1.5, 2));
        var legs = new ArrayList<Leg>(List.of(
                new Leg(new Moment(LABOUR_HAUL, 6), bone.add(0.7, 0, 0), 26),
                new Leg(new Moment(LABOUR_HAUL, 38), flesh.add(0.7, 0, 0), 38),
                new Leg(new Moment(LABOUR_HAUL, 82), atBarrel, 38)));
        var reaches = new ArrayList<Moment>(List.of(new Moment(LABOUR_HAUL, 34), new Moment(LABOUR_HAUL, 78), new Moment(LABOUR_HAUL, 122)));
        int at = 6;
        for (int z = 3; z >= 0; z--)
        {
            var crop = new BlockPos(-3, 0, z);
            var stand = ground(-1.7, z + 0.5);
            int walk = z == 3 ? 38 : 10;
            legs.add(new Leg(scene.at(at), stand, walk));
            int reap = at + walk + 4;
            reaches.add(scene.at(reap));
            scene.place(reap, crop, wheat(0));
            scene.flight(reap, 6, scene.at(reap + 6), new ItemStack(Items.WHEAT), above(crop, 0.6F), stand.add(0, 0.6, 0));
            at = reap + 8;
        }
        legs.add(new Leg(scene.at(at), atBarrel, 32));
        int home = at + 36;
        scene.flight(home, 8, scene.at(home + 8), new ItemStack(Items.WHEAT, 4), atBarrel.add(0, 0.8, 0), above(barrel, 0.6F));
        reaches.add(scene.at(home));

        scene.abomination(new Moment(LABOUR_FREED, 32), LABOURER, post, legs, west, reaches, List.of());
        scene.creature(new Moment(LABOUR_FREED, 0), EntityTypes.PLAYER, maker, List.of(), post, List.of(), Moment.NEVER);
        return scene.build();
    }
}
