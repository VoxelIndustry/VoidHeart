package net.voxelindustry.voidheart.client.scene;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.scene.Scene.Look;
import net.voxelindustry.voidheart.client.scene.Scene.Shape;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneForesightTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // A bare slate is filmed on an iron sword or chestplate, whose stacks need their components
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    private static Rune rune(RuneCarrier carrier, Glyph... glyphs)
    {
        var rune = RunePacking.pack(List.of(glyphs), carrier, SlateSize.LESSER, carrier.largest());
        assertThat(rune).as("%s on %s packs", List.of(glyphs), carrier).isNotNull();
        return rune;
    }

    private static Scene scene(RuneCarrier carrier, Glyph... glyphs)
    {
        return RuneForesight.scene(rune(carrier, glyphs), carrier, ItemStack.EMPTY, false);
    }

    private static List<Scene.Spell> spells(Scene scene, Shape shape)
    {
        return scene.cues().stream().filter(Scene.Spell.class::isInstance).map(Scene.Spell.class::cast).filter(spell -> spell.shape() == shape).toList();
    }

    private static List<Scene.Creature> creatures(Scene scene)
    {
        return scene.cues().stream().filter(Scene.Creature.class::isInstance).map(Scene.Creature.class::cast).toList();
    }

    private static long wearing(Scene scene, Object type, Look look)
    {
        return creatures(scene).stream().filter(creature -> creature.type() == type)
                .filter(creature -> creature.bouts().stream().anyMatch(bout -> bout.look() == look)).count();
    }

    @Test
    void fieryBolt_fliesAndSetsItsFoeAlight()
    {
        var scene = scene(RuneCarrier.STAFF, FIERY, BOLT);
        assertThat(spells(scene, Shape.BOLT)).hasSize(1);
        assertThat(wearing(scene, EntityTypes.ZOMBIE, Look.BURNING)).isEqualTo(1);
        assertThat(wearing(scene, EntityTypes.ZOMBIE, Look.HURT)).isEqualTo(1);
    }

    @Test
    void stillnessChain_stillsEachLink()
    {
        var scene = scene(RuneCarrier.STAFF, STILLNESS, CHAIN);
        assertThat(spells(scene, Shape.LINE)).hasSizeGreaterThanOrEqualTo(2);
        assertThat(wearing(scene, EntityTypes.ZOMBIE, Look.STILLED)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void offeringTouch_mendsTheAllyAndNoFoe()
    {
        var scene = scene(RuneCarrier.STAFF, OFFERING, TOUCH);
        assertThat(wearing(scene, EntityTypes.WOLF, Look.MENDED)).isEqualTo(1);
        assertThat(creatures(scene).stream().filter(creature -> creature.type() == EntityTypes.ZOMBIE).allMatch(creature -> creature.bouts().isEmpty()))
                .isTrue();
    }

    @Test
    void fieryWard_laysEmbersUnderTheFoesInside()
    {
        var scene = scene(RuneCarrier.STAFF, FIERY, WARD);
        assertThat(spells(scene, Shape.WARD)).hasSize(1);
        assertThat(wearing(scene, EntityTypes.ZOMBIE, Look.BURNING)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void voidBurst_opensAHole()
    {
        var scene = scene(RuneCarrier.STAFF, VOID, BURST);
        assertThat(spells(scene, Shape.HOLE)).hasSize(1);
        assertThat(spells(scene, Shape.BURST)).isEmpty();
    }

    @Test
    void faceRune_liesOnTheFloorWithNoPlayer()
    {
        var scene = scene(RuneCarrier.FACE, FIERY, TOUCH, TREAD);
        assertThat(spells(scene, Shape.SEAL)).isNotEmpty();
        assertThat(creatures(scene)).noneMatch(creature -> creature.type() == EntityTypes.PLAYER);
        assertThat(wearing(scene, EntityTypes.ZOMBIE, Look.BURNING)).isEqualTo(1);
    }

    @Test
    void bareWeaponSlate_isHeldOnASword()
    {
        var scene = scene(RuneCarrier.WEAPON, FIERY, BOLT, STRIKE);
        var player = creatures(scene).stream().filter(creature -> creature.type() == EntityTypes.PLAYER).findFirst().orElseThrow();
        assertThat(player.gear().get(EquipmentSlot.MAINHAND).isEmpty()).isFalse();
        assertThat(player.blows()).hasSize(1);
    }

    @Test
    void unreadRune_waitsWithNothingCast()
    {
        var rune = Rune.blank(SlateSize.LESSER);
        var placed = rune.with(new Rune.Placement(FIERY, 0, 0, 0));
        var scene = RuneForesight.scene(placed, RuneCarrier.STAFF, ItemStack.EMPTY, false);
        assertThat(scene.cues()).noneMatch(Scene.Spell.class::isInstance);
        assertThat(creatures(scene)).isNotEmpty();
    }

    @Test
    void everyReadingRune_hasAFilm()
    {
        for (var element : List.of(FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING, HUNGER))
        {
            for (var form : Glyph.of(GlyphRole.FORM))
            {
                var scene = scene(RuneCarrier.STAFF, element, form);
                assertThat(creatures(scene)).as("%s %s", element, form).isNotEmpty();
                for (var temper : List.of(CLEAR, STILL, SCOURED))
                    scene(RuneCarrier.STAFF, element, form, temper);
            }
        }
        for (var trigger : List.of(STRIKE, KILL, GLUT))
            scene(RuneCarrier.WEAPON, SUFFERING, CHAIN, trigger);
        for (var trigger : List.of(WOUND, BRINK, FALL))
        {
            scene(RuneCarrier.ARMOR, STILLNESS, TOUCH, trigger);
            scene(RuneCarrier.BODY, OFFERING, TOUCH, trigger);
        }
        scene(RuneCarrier.BODY, OFFERING, TOUCH, HEARTBREAK);
        scene(RuneCarrier.VOID_ARMOR, CONTRAVOID, BURST, WOUND);
        for (var trigger : List.of(TREAD, GAZE, APPROACH, HARM, SIGNAL))
            scene(RuneCarrier.FACE, SUFFERING, WARD, trigger);
        for (var target : List.of(BLOCK, ITEM))
            assertThat(spells(scene(RuneCarrier.FACE, FIERY, BEAM, TREAD, target), Shape.SEAL)).hasSize(2);
        for (var trigger : List.of(KILL, GLUT))
            assertThat(zombies(scene(RuneCarrier.WEAPON, SUFFERING, TOUCH, trigger))).as("%s leaves one to reach", trigger).isGreaterThanOrEqualTo(2);
        for (var trigger : List.of(ANSWER, CONCORD, TIDE, REST, CHANGE))
            scene(RuneCarrier.COMPLEX_NODE, VOID, CHAIN, trigger);
    }

    @Test
    void scene_ofARuneOnTheWorld_bringsOnlyWhatWakesIt()
    {
        assertThat(zombies(scene(RuneCarrier.FACE, FIERY, BEAM, SIGNAL, BLOCK))).as("a signal needs no creature").isZero();
        assertThat(zombies(scene(RuneCarrier.FACE, FIERY, BEAM, TREAD, BLOCK))).as("a tread needs one to tread").isEqualTo(1);
        assertThat(zombies(scene(RuneCarrier.FACE, STILLNESS, TOUCH, APPROACH, ITEM))).isEqualTo(1);
    }

    /** What the film puts at the block a rune on the world reaches, in the order it shows them; air where it is cleared. */
    private static List<BlockState> blockStates(Scene scene)
    {
        return blockStates(scene, new BlockPos(6, 0, 2));
    }

    private static List<BlockState> blockStates(Scene scene, BlockPos target)
    {
        var timeline = new SceneTimeline(new int[] { RuneForesight.FILM_TICKS });
        return scene.cues().stream().filter(cue -> cue instanceof Scene.Place place && place.pos().equals(target) || cue instanceof Scene.Clear clear && clear.pos().equals(target))
                .sorted(Comparator.comparingInt(cue -> cue instanceof Scene.Place place ? place.at().resolve(timeline) : ((Scene.Clear) cue).at().resolve(timeline)))
                .map(cue -> cue instanceof Scene.Place place ? place.state() : Blocks.AIR.defaultBlockState()).toList();
    }

    @Test
    void scene_ofARuneOnBlocks_showsWhatItsElementDoesToTheBlock()
    {
        assertThat(blockStates(scene(RuneCarrier.FACE, FIERY, BEAM, SIGNAL, BLOCK))).extracting(state -> state.getBlock())
                .containsExactly(Blocks.ICE, Blocks.WATER);
        var freezing = scene(RuneCarrier.FACE, STILLNESS, BEAM, SIGNAL, BLOCK);
        assertThat(blockStates(freezing)).extracting(state -> state.getBlock()).containsExactly(Blocks.WATER, Blocks.ICE);
        assertThat(blockStates(freezing, new BlockPos(6, 0, 1))).extracting(state -> state.getBlock()).as("lava beside the water")
                .containsExactly(Blocks.LAVA, Blocks.OBSIDIAN);
        assertThat(blockStates(scene(RuneCarrier.FACE, CONTRAVOID, BEAM, SIGNAL, BLOCK))).extracting(state -> state.getBlock())
                .containsExactly(Blocks.STONE, Blocks.AIR);
        var grown = blockStates(scene(RuneCarrier.FACE, OFFERING, BEAM, SIGNAL, BLOCK));
        assertThat(grown).extracting(state -> state.getBlock()).containsOnly(Blocks.WHEAT);
        assertThat(grown.getLast().getValue(CropBlock.AGE)).isGreaterThan(grown.getFirst().getValue(CropBlock.AGE));
        assertThat(blockStates(scene(RuneCarrier.FACE, SUFFERING, BEAM, SIGNAL, BLOCK))).extracting(state -> state.getBlock())
                .as("Suffering does nothing to a block alone").containsExactly(Blocks.STONE);
        assertThat(blockStates(scene(RuneCarrier.FACE, FIERY, BEAM, SIGNAL, ITEM))).extracting(state -> state.getBlock())
                .as("a rune on items leaves the block as it is").containsExactly(Blocks.STONE);
    }

    private static final Identifier KLEIN_STAR = Identifier.fromNamespaceAndPath("voidheart", "klein_star");

    @Test
    void knownLitany_playsItsOwnCastInsteadOfItsGlyphs()
    {
        var rune = rune(RuneCarrier.STAFF, CONTRAVOID, BURST, DEEP, STILL);
        var plain = RuneForesight.scene(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, null);
        var star = RuneForesight.scene(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, KLEIN_STAR);
        assertThat(star.cues()).isNotEqualTo(plain.cues());
        assertThat(spells(star, Shape.BOLT)).as("the star flies").hasSize(1);
        assertThat(spells(star, Shape.BURST)).as("and bursts").hasSize(1);
        assertThat(wearing(star, EntityTypes.ZOMBIE, Look.RADIANT)).as("burning Contravoid on those it reaches").isGreaterThanOrEqualTo(1);
        assertThat(spells(plain, Shape.BOLT)).as("a plain burst flies no star").isEmpty();
    }

    @Test
    void everyLitanyHasAFilm_andAnUnknownOneFallsBackToItsGlyphs()
    {
        for (var litany : List.of("klein_star", "funerary_flame", "bile", "dragoon_beam"))
        {
            var id = Identifier.fromNamespaceAndPath("voidheart", litany);
            var scene = RuneForesight.scene(rune(RuneCarrier.STAFF, FIERY, BEAM), RuneCarrier.STAFF, ItemStack.EMPTY, false, id);
            assertThat(scene.cues()).as(litany).anyMatch(Scene.Spell.class::isInstance);
            var timeline = new SceneTimeline(new int[] { RuneForesight.FILM_TICKS });
            for (var cue : scene.cues())
                if (cue instanceof Scene.Spell spell)
                    assertThat(spell.to().resolve(timeline)).as(litany).isLessThanOrEqualTo(RuneForesight.FILM_TICKS);
        }
        var unknown = Identifier.fromNamespaceAndPath("voidheart", "no_such_litany");
        var rune = rune(RuneCarrier.STAFF, FIERY, BOLT);
        assertThat(RuneForesight.scene(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, unknown).cues())
                .isEqualTo(RuneForesight.scene(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, null).cues());
    }

    private static long zombies(Scene scene)
    {
        return creatures(scene).stream().filter(creature -> creature.type() == EntityTypes.ZOMBIE).count();
    }

    @Test
    void framed_fitsTheWholeFloorInEveryPane()
    {
        for (int[] size : new int[][] { { 76, 213 }, { 76, 80 }, { 300, 150 } })
        {
            var view = RuneForesight.framed(size[0], size[1]);
            for (int corner = 0; corner < 8; corner++)
            {
                var at = view.project((corner & 1) * 9, (corner & 2) == 0 ? -1 : 0, (corner & 4) == 0 ? 0 : 5, size[0], size[1]);
                assertThat(at[0]).as("%sx%s corner %s", size[0], size[1], corner).isBetween(0F, (float) size[0]);
                assertThat(at[1]).as("%sx%s corner %s", size[0], size[1], corner).isBetween(0F, (float) size[1]);
            }
        }
        assertThat(RuneForesight.framed(76, 213).yaw()).as("a tall pane looks down the stage").isNotEqualTo(RuneForesight.framed(300, 150).yaw());
    }

    @Test
    void fittingHeight_showsTheWholeFloorWithLittleToSpare()
    {
        int width = 74;
        int height = RuneForesight.fittingHeight(width);
        assertThat(height).isGreaterThan(width);
        var view = RuneForesight.framed(width, height);
        float lowest = Float.MAX_VALUE, highest = -Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++)
        {
            var at = view.project((corner & 1) * 9, (corner & 2) == 0 ? -1 : 0, (corner & 4) == 0 ? 0 : 5, width, height);
            assertThat(at[1]).isBetween(0F, (float) height);
            lowest = Math.min(lowest, at[1]);
            highest = Math.max(highest, at[1]);
        }
        assertThat(highest - lowest).as("the floor fills most of a stage fitted to it").isGreaterThan(height * 0.5F);
    }

    @Test
    void film_staysInsideItsTime()
    {
        var scene = scene(RuneCarrier.STAFF, FIERY, BURST, STILL);
        var timeline = new SceneTimeline(new int[] { RuneForesight.FILM_TICKS });
        for (var cue : scene.cues())
        {
            if (cue instanceof Scene.Spell spell)
                assertThat(spell.to().resolve(timeline)).isLessThanOrEqualTo(RuneForesight.FILM_TICKS);
        }
    }
}
