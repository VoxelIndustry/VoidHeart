package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Firing;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.FaceSurface;
import net.voxelindustry.voidheart.common.content.rune.complex.GravingSpread;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeys;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.client.scene.ResearchScenes.id;

/**
 * What runes laid on blocks can run: a furnace of a single rune, and a crop farm, a tree farm and a quarry, each a complex laid from a Graven Tablet with
 * its runes pinned where they must go, then shown at work for a little while. Each scene uses only glyphs its research and those before it teach. Each complex is laid by the same layout the game uses, over the faces the scene's blocks offer, so it lies in the
 * scene where it would lie in the world.
 */
public final class ComplexScenes
{
    private static final int SCENE_COMPLEX = -1;

    // The rune glyphs of each part, read as the game reads them, all proven to work by the scenes' game test
    private static final List<Glyph> PLANTER = List.of(Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
    private static final List<Glyph> FELLER  = List.of(Glyph.SUFFERING, Glyph.CHAIN, Glyph.BLOCK, Glyph.TIDE);
    private static final List<Glyph> GLEANER = List.of(Glyph.SUFFERING, Glyph.BURST, Glyph.ITEM, Glyph.TIDE);
    private static final List<Glyph> BREAKER = List.of(Glyph.SUFFERING, Glyph.BURST, Glyph.BLOCK, Glyph.TIDE);
    private static final List<Glyph> STORE   = List.of(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);

    private static final List<Glyph> SOWER     = List.of(Glyph.OFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE);
    private static final List<Glyph> HARVESTER = List.of(Glyph.SUFFERING, Glyph.BOLT, Glyph.BLOCK, Glyph.TIDE);
    private static final List<Glyph> SMELTER   = List.of(Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
    private static final List<Glyph> FIRER     = List.of(Glyph.FIERY, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);

    // The furnace: a rune on the ground for what lies on it, and one on a wall for the block set against it, each with a button beside it
    public static final RuneFace SMELTER_FACE   = new RuneFace(new BlockPos(-1, -1, 0), Direction.UP);
    public static final BlockPos SMELTER_BUTTON = new BlockPos(-2, 0, 0);
    public static final RuneFace FIRER_FACE     = new RuneFace(new BlockPos(2, 0, -1), Direction.SOUTH);
    public static final BlockPos FIRER_BUTTON   = new BlockPos(2, 1, -1);
    private static final int     ORE            = 16;

    // The crop farm: a row of farmland from the planter's barrel to the harvester's wall
    public static final int      ROW         = 6;
    public static final BlockPos SEEDS       = new BlockPos(-1, 0, 0);
    public static final BlockPos CROP_STORE  = new BlockPos(ROW, 0, 2);
    public static final BlockPos WATER       = new BlockPos(2, -1, -1);
    /** Each barrel is set in a wall whose foot meets the ground beside the row: a lone block's faces join no others, so a tablet could lay nothing from it. */
    public static final List<BlockPos> CROP_WALLS = List.of(new BlockPos(-1, 0, 1), new BlockPos(-1, 0, 2), new BlockPos(ROW, 0, 0), new BlockPos(ROW, 0, 1));
    public static final RuneFace CROP_START  = new RuneFace(SEEDS, Direction.EAST);
    /** Where the harvester and the store are pinned, in their order. */
    public static final List<RuneFace> CROP_PINS = List.of(new RuneFace(new BlockPos(ROW, 0, 0), Direction.WEST), new RuneFace(CROP_STORE, Direction.WEST));

    // The tree farm, around the spot the sapling stands on
    public static final BlockPos  SPOT       = BlockPos.ZERO;
    /**
     * The planter's barrel and the feller's wall face each other across the spot: runes of a complex keep a free face between them, and two faces on
     * neighbouring sides of the spot meet at its corner. For the same reason the gleaner lies on the ground beside the spot, not under it. Nothing stands
     * higher than two blocks near the spot, or a spruce could not grow there.
     */
    public static final BlockPos  INPUT      = new BlockPos(-1, 0, 0);
    public static final BlockPos  OUTPUT     = new BlockPos(-2, -1, 2);
    public static final List<BlockPos> WALL  = List.of(new BlockPos(1, 0, 0), new BlockPos(1, 1, 0), new BlockPos(1, 0, 1), new BlockPos(1, 1, 1),
            new BlockPos(1, 0, 2), new BlockPos(1, 1, 2));
    public static final RuneFace  FARM_START = new RuneFace(INPUT, Direction.EAST);
    /** Where the feller, the gleaner and the store are pinned, in their order. */
    public static final List<RuneFace> FARM_PINS = List.of(new RuneFace(new BlockPos(1, 0, 0), Direction.WEST),
            new RuneFace(new BlockPos(-1, -1, -2), Direction.UP), new RuneFace(OUTPUT, Direction.UP));
    private static final int TRUNK = 6;

    // The quarry: a roof a block over the stone, two barrels set in it
    /** Three blocks over the stone to dig: room for a player to stand and lay the runes, and for the scene to look up at them. */
    public static final int       ROOF        = 6;
    public static final BlockPos  STORE_A     = new BlockPos(-1, ROOF, -3);
    public static final BlockPos  STORE_B     = new BlockPos(3, ROOF, -3);
    public static final RuneFace  QUARRY_START = new RuneFace(new BlockPos(-2, ROOF, 0), Direction.DOWN);
    /** Where the second breaker and the two stores are pinned, in their order. */
    public static final List<RuneFace> QUARRY_PINS = List.of(new RuneFace(new BlockPos(2, ROOF, 0), Direction.DOWN), new RuneFace(STORE_A, Direction.DOWN),
            new RuneFace(STORE_B, Direction.DOWN));
    public static final int       LAYERS      = 3;
    private static final int ROOF_MIN_X = -5;
    private static final int ROOF_MAX_X = 6;
    private static final int ROOF_MIN_Z = -4;
    private static final int ROOF_MAX_Z = 3;

    private ComplexScenes()
    {
    }

    /**
     * A complex as a Graven Tablet holds it before it is laid: its runes, and the edges joining them.
     */
    public record Design(List<Rune> runes, ComplexGraph graph)
    {
    }

    /**
     * The blocks standing in the scene as it is written, so that the layout sees the faces the scene shows.
     */
    private static final class Stage
    {
        final Scene.Builder              scene;
        final Map<BlockPos, BlockState>  blocks = new LinkedHashMap<>();

        Stage(Scene.Builder scene)
        {
            this.scene = scene;
        }

        void floor(int fromX, int fromZ, int toX, int toZ, int y, BlockState state, Set<BlockPos> holes)
        {
            for (int x = fromX; x <= toX; x++)
                for (int z = fromZ; z <= toZ; z++)
                {
                    var pos = new BlockPos(x, y, z);
                    if (holes.contains(pos))
                        continue;
                    scene.floor(x, z, x, z, y, state);
                    blocks.put(pos, state);
                }
        }

        void place(int offset, BlockPos pos, BlockState state)
        {
            scene.place(offset, pos, state);
            blocks.put(pos, state);
        }

        void clear(int offset, BlockPos pos)
        {
            scene.clear(offset, pos);
            blocks.remove(pos);
        }

        FaceSurface surface()
        {
            return ComplexScenes.surface(blocks);
        }
    }

    /**
     * Every face of these blocks a complex may lie on, as ComplexSurfaces finds them in the world: sturdy on that side, with room in front.
     */
    public static FaceSurface surface(Map<BlockPos, BlockState> blocks)
    {
        var faces = new HashSet<RuneFace>();
        for (var entry : blocks.entrySet())
        {
            var state = entry.getValue();
            if (state.isAir())
                continue;
            for (var side : Direction.values())
            {
                var front = blocks.get(entry.getKey().relative(side));
                if (front != null && !front.canBeReplaced())
                    continue;
                if (state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, side))
                    faces.add(new RuneFace(entry.getKey(), side));
            }
        }
        return new FaceSurface(faces);
    }

    private static Rune rune(List<Glyph> glyphs, SlateSize slate)
    {
        return rune(glyphs, slate, RuneCarrier.COMPLEX_NODE);
    }

    private static Rune rune(List<Glyph> glyphs, SlateSize slate, RuneCarrier carrier)
    {
        var rune = RunePacking.pack(glyphs, carrier, slate, slate);
        if (rune == null)
            throw new IllegalStateException(glyphs + " should read on " + carrier + " on a " + slate + " slate");
        return rune;
    }

    /** The crop farm's tablet: planter, harvester and store; the harvester carries seeds to the planter first, then the rest to the store. */
    public static Design cropDesign()
    {
        var runes = List.of(rune(SOWER, SlateSize.LESSER), rune(HARVESTER, SlateSize.LESSER), rune(STORE, SlateSize.LESSER));
        var graph = new ComplexGraph(runes.stream().map(Rune::slate).toList(), List.of(new ComplexGraph.Edge(1, 0), new ComplexGraph.Edge(1, 2)));
        return new Design(runes, graph);
    }

    /** The tree farm's tablet: planter, feller, gleaner and store; the feller carries to the store, the gleaner to the planter first, then the store. */
    public static Design farmDesign()
    {
        var runes = List.of(rune(PLANTER, SlateSize.LESSER), rune(FELLER, SlateSize.GREATER), rune(GLEANER, SlateSize.GREATER), rune(STORE, SlateSize.LESSER));
        var graph = new ComplexGraph(runes.stream().map(Rune::slate).toList(),
                List.of(new ComplexGraph.Edge(1, 3), new ComplexGraph.Edge(2, 0), new ComplexGraph.Edge(2, 3)));
        return new Design(runes, graph);
    }

    /** The quarry's tablet: two breakers, each carrying to the first store, then the second. */
    public static Design quarryDesign()
    {
        var runes = List.of(rune(BREAKER, SlateSize.GREATER), rune(BREAKER, SlateSize.GREATER), rune(STORE, SlateSize.LESSER), rune(STORE, SlateSize.LESSER));
        var graph = new ComplexGraph(runes.stream().map(Rune::slate).toList(),
                List.of(new ComplexGraph.Edge(0, 2), new ComplexGraph.Edge(0, 3), new ComplexGraph.Edge(1, 2), new ComplexGraph.Edge(1, 3)));
        return new Design(runes, graph);
    }

    /**
     * Where the tablet would lay the design with the first few of its pins, as ComplexInscribing asks the layout: each pin for the next node after the first.
     */
    public static ComplexLayout layout(Design design, FaceSurface surface, RuneFace start, List<RuneFace> pins)
    {
        var pinned = new HashMap<Integer, RuneFace>();
        for (int index = 0; index < pins.size() && index + 1 < design.graph().nodes().size(); index++)
            pinned.put(index + 1, pins.get(index));
        return ComplexLayout.solve(design.graph(), surface, start, ComplexLayout.Reach.DEFAULT, pinned);
    }

    private static LaidComplex laid(Design design, ComplexLayout layout)
    {
        return LaidComplex.of(SCENE_COMPLEX, design.runes(), design.graph(), layout);
    }

    /** The same complex with one rune keyed to an item. */
    private static LaidComplex keyed(LaidComplex complex, int node, Item item)
    {
        var nodes = new ArrayList<>(complex.nodes());
        nodes.set(node, nodes.get(node).keyed(RuneKeys.of(item)));
        return new LaidComplex(complex.id(), nodes, complex.lines());
    }

    /** Where a click lands on a face, a hair out from it. */
    static Vec3 onFace(RuneFace face)
    {
        var normal = face.facing().getUnitVec3();
        return Vec3.atCenterOf(face.block()).add(normal.scale(0.52));
    }

    /** The middle of a node's square, a little out from its faces. */
    static Vec3 middle(LaidComplex.Node node, double out)
    {
        var faces = node.faces();
        var sum = Vec3.ZERO;
        for (var face : faces)
            sum = sum.add(Vec3.atCenterOf(face.block()));
        var normal = faces.getFirst().facing().getUnitVec3();
        return sum.scale(1.0 / faces.size()).add(normal.scale(0.5 + out));
    }

    /**
     * The tablet used on the first rune's face, a sneak-use pinning each rune after it, the ghost following each, and the complex laid by a last use.
     *
     * @param opens     whether the first rune's block opens on a use, as a barrel, so the tablet is sneak-used on it too
     * @param namedOver how far over each rune its name stands, clear of the click shown on it: more for a wider view
     *
     * @return the complex as laid
     */
    private static LaidComplex layWithPins(Stage stage, Design design, RuneFace start, List<RuneFace> pins, int layStep, int firstClick, int pinEvery,
                                           List<Component> names, boolean opens, double namedOver)
    {
        var scene = stage.scene;
        var surface = stage.surface();
        // Unset where the game's items are not registered, as in a unit test of the layout
        var tablet = RuneContent.GRAVEN_TABLET == null ? ItemStack.EMPTY : new ItemStack(RuneContent.GRAVEN_TABLET);
        var into = onFace(start);
        scene.flight(firstClick - 10, 10, scene.at(firstClick + 4), tablet, into.add(1.2, 0.8, 1.6), into);
        if (opens)
            scene.sneakClick(firstClick, into);
        else
            scene.click(firstClick, into);

        int shownFrom = firstClick + 2;
        for (int pinned = 0; pinned <= pins.size(); pinned++)
        {
            var layout = layout(design, surface, start, pins.subList(0, pinned));
            int shownTo = shownFrom + pinEvery;
            if (pinned < pins.size())
            {
                var at = onFace(pins.get(pinned));
                scene.flight(shownTo - 14, 10, scene.at(shownTo + 2), tablet, at.add(1.2, 0.8, 1.6), at);
                scene.sneakClick(shownTo - 2, at);
            }
            else if (opens)
                scene.sneakClick(shownTo - 2, into);
            else
                scene.click(shownTo - 2, into);
            if (layout.complete() || pinned == pins.size())
                scene.complex(scene.at(shownFrom), scene.at(shownTo), laid(design, layout), true, Moment.NEVER, List.of());
            shownFrom = shownTo;
        }

        var laid = laid(design, layout(design, surface, start, pins));
        // Each rune named over where it goes while it is the one being placed, so the names never pile up
        for (int node = 0; node < laid.nodes().size() && node < names.size(); node++)
            scene.label(firstClick + pinEvery * node, scene.at(firstClick + pinEvery * (node + 1)), middle(laid.nodes().get(node), 0.35).add(0, namedOver, 0),
                    names.get(node));
        return laid;
    }

    private static Component name(String scene, String part)
    {
        return Component.translatable("voidheart.scene." + scene + "." + part);
    }

    private static BlockState barrel(Direction facing)
    {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------ smelter

    private static BlockState button(boolean pressed)
    {
        return Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR).setValue(ButtonBlock.POWERED, pressed);
    }

    /** A rune graved alone on a face, as its slate lays it: a Lesser one covers the face it was used on. */
    private static LaidComplex alone(List<Glyph> glyphs, RuneFace face)
    {
        return new LaidComplex(SCENE_COMPLEX, List.of(new LaidComplex.Node(rune(glyphs, SlateSize.LESSER, RuneCarrier.FACE), List.of(face))), List.of());
    }

    private static ItemStack slate(LaidComplex laid)
    {
        // Unset where the game's items are not registered, as in a unit test
        if (RuneContent.LESSER_SLATE == null)
            return ItemStack.EMPTY;
        var slate = new ItemStack(RuneContent.LESSER_SLATE);
        slate.set(VoidHeartDataComponents.RUNE, laid.nodes().getFirst().rune());
        return slate;
    }

    /** A slate brought to a face and sneak-used on it, the rune's glyphs named over it until {@code named}. */
    private static void grave(Scene.Builder scene, LaidComplex laid, RuneFace face, int at, Moment named, Component name)
    {
        var into = onFace(face);
        scene.flight(at - 14, 12, scene.at(at + 2), slate(laid), into.add(0.6, 1.4, 1.4), into);
        scene.sneakClick(at, into);
        scene.label(at + 4, named, into.add(0, 1.3, 0), name);
    }

    static Scene smelter()
    {
        var scene = Scene.builder(id("rune_smelter"));
        scene.floor(-4, -3, 4, 3, -1, Blocks.SMOOTH_STONE.defaultBlockState());
        var item = alone(SMELTER, SMELTER_FACE);
        var block = alone(FIRER, FIRER_FACE);
        var onRune = onFace(SMELTER_FACE);
        var set = FIRER_FACE.block().relative(FIRER_FACE.facing());

        var near = new SceneView(205, 45, 4.5F, -1, 0.3F, 0);
        var wall = new SceneView(205, 32, 4.5F, 2, 0.6F, -0.3F);
        var both = new SceneView(200, 38, 7, 0.5F, 0.3F, 0);

        // Graved from its slate on the top of a block, a button beside it
        scene.use("grave", 90, near, onRune);
        scene.place(4, SMELTER_BUTTON, button(false));
        int graved = 34;
        grave(scene, item, SMELTER_FACE, graved, scene.next(), name("rune_smelter", "item"));
        var itemGraved = scene.at(graved + 2);

        // A stack dropped on it, and the button's pulse smelts the whole of it where it lies
        var firings = new ArrayList<Firing>();
        scene.use("drop", 110, near, onRune);
        var lying = onRune.add(0, 0.05, 0);
        int pressed = 44;
        scene.flight(4, 12, scene.at(pressed + 3), new ItemStack(Items.RAW_IRON, ORE), lying.add(0.5, 1.6, 1), lying);
        pulse(scene, SMELTER_BUTTON, pressed);
        firings.add(new Firing(scene.at(pressed + 1), 0));
        scene.puff(pressed + 3, SceneFx.poof(lying.add(0, 0.15, 0), new Vec3(0.3, 0.15, 0.3)));
        scene.particles(pressed + 2, scene.at(pressed + 16), SceneFx.flame(lying, 0.3));
        scene.flight(pressed + 3, 0, scene.next(), new ItemStack(Items.IRON_INGOT, ORE), lying, lying);
        scene.complex(itemGraved, Moment.NEVER, item, false, itemGraved, firings);

        // Block in place of Item, on a wall: the block set against it is smelted in place
        var fired = new ArrayList<Firing>();
        scene.use("block", 170, wall, onFace(FIRER_FACE));
        scene.place(4, FIRER_FACE.block(), Blocks.STONE_BRICKS.defaultBlockState());
        scene.place(8, FIRER_BUTTON, button(false));
        int carved = 36;
        grave(scene, block, FIRER_FACE, carved, scene.at(90), name("rune_smelter", "on_block"));
        var blockGraved = scene.at(carved + 2);
        scene.place(94, set, Blocks.SAND.defaultBlockState());
        pulse(scene, FIRER_BUTTON, 120);
        fired.add(new Firing(scene.at(121), 0));
        scene.puff(123, SceneFx.poof(Vec3.atCenterOf(set), new Vec3(0.5, 0.5, 0.5)));
        scene.place(123, set, Blocks.GLASS.defaultBlockState());
        scene.complex(blockGraved, Moment.NEVER, block, false, blockGraved, fired);

        scene.step("charge", 80, both, onRune);
        return scene.build();
    }

    /** A button pressed, and let up as soon as a stone one lets go. */
    private static void pulse(Scene.Builder scene, BlockPos button, int at)
    {
        scene.click(at, Vec3.atBottomCenterOf(button).add(0, 0.1, 0));
        scene.place(at, button, button(true));
        scene.place(at + 20, button, button(false));
    }

    // ---------------------------------------------------------------------------------------------------------------------------------------- crop farm

    /** What the crop farm stands on and in, laid out the scene's way, for its game test to build in the world: everything but the ground round the row. */
    public static Map<BlockPos, BlockState> cropField()
    {
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        blocks.put(WATER, Blocks.WATER.defaultBlockState());
        for (int x = 0; x < ROW; x++)
            blocks.put(new BlockPos(x, -1, 0), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE));
        blocks.put(SEEDS, barrel(Direction.EAST));
        for (var wall : CROP_WALLS)
            blocks.put(wall, Blocks.STONE.defaultBlockState());
        blocks.put(CROP_STORE, barrel(Direction.WEST));
        return blocks;
    }

    private static BlockState wheat(int age)
    {
        return Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age);
    }

    static Scene cropFarm()
    {
        var design = cropDesign();
        var builder = Scene.builder(id("rune_crop_farm"));
        var stage = new Stage(builder);
        var field = cropField();
        stage.floor(-2, -3, ROW + 1, 3, -1, Blocks.PODZOL.defaultBlockState(), field.keySet());

        // The harvester and the store face west, the planter east: the first are seen from the south-west and the planter from the south-east
        var whole = new SceneView(205, 42, 9, 2.5F, 0, 0.3F);
        var east = new SceneView(225, 38, 8, 3.2F, 0.2F, 0.6F);
        var west = new SceneView(140, 38, 5.5F, 0.2F, 0.2F, 0.4F);
        var above = new SceneView(170, 48, 8.5F, 2.5F, 0, 0.3F);

        var seeds = new ItemStack(Items.WHEAT_SEEDS);
        var planterAt = onFace(CROP_START);
        var harvesterAt = onFace(CROP_PINS.get(0));
        var storeAt = onFace(CROP_PINS.get(1));

        builder.step("build", 100, whole, new Vec3(ROW / 2.0, 0, 0.5));
        field.forEach((pos, state) ->
        {
            if (pos.getY() < 0)
                stage.place(0, pos, state);
        });
        stage.place(14, SEEDS, barrel(Direction.EAST));
        builder.highlight(14, builder.next(), SEEDS);
        for (int index = 0; index < CROP_WALLS.size(); index++)
            stage.place((index < 2 ? 22 : 38) + index % 2 * 4, CROP_WALLS.get(index), Blocks.STONE.defaultBlockState());
        stage.place(50, CROP_STORE, barrel(Direction.WEST));
        builder.highlight(50, builder.next(), CROP_STORE);

        // The tablet used on the seed barrel, the harvester and the store pinned, and laid
        int lay = 1;
        builder.use("lay", 170, east, harvesterAt);
        builder.seeThrough(0, builder.next(), Vec3.atCenterOf(SEEDS), 1.2F);
        var names = List.of(name("rune_crop_farm", "planter"), name("rune_crop_farm", "harvester"), name("rune_crop_farm", "store"));
        var laid = layWithPins(stage, design, CROP_START, CROP_PINS, lay, 14, 34, names, true, 2.2);
        int laidAt = 14 + 2 + 34 * (CROP_PINS.size() + 1);
        float spread = GravingSpread.done(laid.nodes().size());

        // The harvester keyed while it is in sight, then the planter from the other side, and its barrel filled
        int reaperKeyed = laidAt + (int) spread + 12;
        builder.flight(reaperKeyed - 12, 10, builder.at(reaperKeyed + 2), seeds, harvesterAt.add(-0.9, 0.9, 0.9), harvesterAt);
        builder.sneakClick(reaperKeyed, harvesterAt);
        var reaper = keyed(laid, 1, Items.WHEAT_SEEDS);
        var keyedAll = keyed(reaper, 0, Items.WHEAT_SEEDS);

        int key = 2;
        var inBarrel = Vec3.atCenterOf(SEEDS).add(0, 0.6, 0);
        // Once the camera has come round to the planter
        int sowerKeyed = 40;
        builder.use("key", 110, west, planterAt);
        builder.flight(sowerKeyed - 12, 10, builder.at(sowerKeyed + 2), seeds, planterAt.add(0.9, 0.8, 0.9), planterAt);
        builder.sneakClick(sowerKeyed, planterAt);
        builder.flight(60, 12, builder.at(74), new ItemStack(Items.WHEAT_SEEDS, 16), inBarrel.add(0.4, 1.5, 0.8), inBarrel);

        builder.complex(new Moment(lay, laidAt), new Moment(lay, reaperKeyed), laid, false, new Moment(lay, laidAt),
                List.of(new Firing(new Moment(lay, laidAt + (int) spread), 0)));
        builder.complex(new Moment(lay, reaperKeyed), new Moment(key, sowerKeyed), reaper, false, Moment.NEVER, List.of());

        var firings = new ArrayList<Firing>();

        // Beat by beat the planter sows the row, the nearest bare farmland first
        builder.step("sow", 20 + ROW * 16, above, new Vec3(ROW / 2.0, 0.4, 0.5));
        for (int x = 0; x < ROW; x++)
            sow(builder, stage, firings, x, 8 + x * 16, seeds, planterAt);

        // The crops ripen each at its own pace, and the harvester takes the nearest ripe one, its seeds back to the planter and its wheat to the store
        builder.step("reap", 200, above, new Vec3(ROW / 2.0, 0.4, 0.5));
        // Of these only the ones reaped ripen before the scene ends, so none stands ripe with the harvester idle
        int[] ripe = { 220, 160, 250, 48, 96, 60 };
        for (int x = 0; x < ROW; x++)
        {
            stage.place(ripe[x] / 3, new BlockPos(x, 0, 0), wheat(3));
            stage.place(ripe[x] * 2 / 3, new BlockPos(x, 0, 0), wheat(5));
        }
        int[] reaped = { 3, 5, 4 };
        for (int x : reaped)
            stage.place(ripe[x], new BlockPos(x, 0, 0), wheat(CropBlock.MAX_AGE));
        for (int index = 0; index < reaped.length; index++)
        {
            var crop = new BlockPos(reaped[index], 0, 0);
            var middle = Vec3.atCenterOf(crop);
            // Each a beat after it ripens, the harvester taking the nearest to it that is ripe
            int at = 56 + index * 26;
            firings.add(new Firing(builder.at(at), 1));
            stage.clear(at + 2, crop);
            builder.particles(at + 2, builder.at(at + 12), SceneFx.crumbs(seeds, middle, planterAt));
            builder.particles(at + 2, builder.at(at + 12), SceneFx.crumbs(new ItemStack(Items.WHEAT), middle, storeAt));
            sow(builder, stage, firings, reaped[index], at + 20, seeds, planterAt);
        }
        builder.label(140, Moment.NEVER, new Vec3(4.5, 1.6, 0.5), name("rune_crop_farm", "again"));

        builder.complex(new Moment(key, sowerKeyed), Moment.NEVER, keyedAll, false, Moment.NEVER, firings);
        return builder.build();
    }

    /** The planter setting a seed from its barrel on a bare farmland of the row. */
    private static void sow(Scene.Builder builder, Stage stage, List<Firing> firings, int x, int at, ItemStack seeds, Vec3 planter)
    {
        var crop = new BlockPos(x, 0, 0);
        firings.add(new Firing(builder.at(at), 0));
        builder.particles(at, builder.at(at + 6), SceneFx.crumbs(seeds, planter, Vec3.atBottomCenterOf(crop).add(0, 0.2, 0)));
        stage.place(at + 6, crop, wheat(0));
    }

    // ---------------------------------------------------------------------------------------------------------------------------------------- tree farm

    /** A small spruce as bone meal grows one: a trunk of six, its boughs wide and narrow by turns up to a tip. */
    public static List<BlockPos> leaves()
    {
        var leaves = new ArrayList<BlockPos>();
        // Each bough: its height over the spot, how far it reaches, and whether it is cut square or round
        int[][] boughs = { { 2, 2, 0 }, { 3, 1, 1 }, { 4, 2, 0 }, { 5, 1, 0 } };
        for (var bough : boughs)
        {
            int radius = bough[1];
            boolean square = bough[2] == 1;
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++)
                    if ((x != 0 || z != 0) && (square || Math.abs(x) + Math.abs(z) <= radius) && !WALL.contains(SPOT.offset(x, bough[0], z)))
                        leaves.add(SPOT.offset(x, bough[0], z));
        }
        leaves.add(SPOT.above(TRUNK));
        return leaves;
    }

    static Scene treeFarm()
    {
        var design = farmDesign();
        var builder = Scene.builder(id("rune_tree_farm"));
        var stage = new Stage(builder);
        // Podzol, as under spruces: scenes draw grass without its biome's tint
        stage.floor(-4, -4, 3, 4, -1, Blocks.PODZOL.defaultBlockState(), Set.of(OUTPUT));

        // The planter faces east, so it is keyed from the north-east with the wall off to the side; the feller faces west, so the spruce falls seen from
        // the west-north-west with the gleaner in front of it. What stands in front of the work is seen through
        var near = new SceneView(215, 42, 5.5F, -0.3F, 0.4F, 0.3F);
        var close = new SceneView(35, 30, 4.5F, -0.6F, 0.5F, 0.2F);
        var growing = new SceneView(40, 20, 8.5F, -0.2F, 2.8F, 0.2F);
        var tall = new SceneView(300, 22, 7, 0, 2.4F, 0);
        var ground = new SceneView(205, 55, 7, -0.5F, 0.3F, 0);

        var saplingStack = new ItemStack(Items.SPRUCE_SAPLING);
        var logStack = new ItemStack(Items.SPRUCE_LOG);
        var boneMeal = new ItemStack(Items.BONE_MEAL);
        var spotTop = Vec3.atBottomCenterOf(SPOT);
        var inputFront = onFace(FARM_START);
        var outputTop = onFace(new RuneFace(OUTPUT, Direction.UP));

        // Built: a barrel dug into the ground for the harvest, one beside the spot for saplings and bone meal, a wall two blocks high on its other side
        builder.step("build", 90, near, Vec3.atCenterOf(INPUT));
        stage.place(6, OUTPUT, barrel(Direction.UP));
        builder.highlight(6, builder.next(), OUTPUT);
        stage.place(18, INPUT, barrel(Direction.EAST));
        builder.highlight(18, builder.next(), INPUT);
        for (int index = 0; index < WALL.size(); index++)
            stage.place(30 + index * 3, WALL.get(index), Blocks.STONE.defaultBlockState());
        builder.highlight(52, builder.next(), SPOT.below());

        // The tablet used on the barrel's face toward the spot, each other rune pinned, and laid
        int lay = 1;
        builder.use("lay", 200, near, inputFront);
        // The barrel would hide the planter on its far face and the gleaner behind it
        builder.seeThrough(0, builder.next(), new Vec3(-0.2, 0.4, -0.4), 1.2F);
        var names = List.of(name("rune_tree_farm", "planter"), name("rune_tree_farm", "feller"), name("rune_tree_farm", "gleaner"),
                name("rune_tree_farm", "store"));
        var laid = layWithPins(stage, design, FARM_START, FARM_PINS, lay, 14, 34, names, true, 1.6);
        int laidAt = 14 + 2 + 34 * (FARM_PINS.size() + 1);
        float spread = GravingSpread.done(laid.nodes().size());

        // The feller keyed to logs while it is in sight, then the planter to saplings from the other side, and its barrel filled
        var feller = middle(laid.nodes().get(1), 0.02);
        int fellerKeyed = laidAt + (int) spread + 12;
        builder.flight(fellerKeyed - 12, 10, builder.at(fellerKeyed + 2), logStack, feller.add(-0.9, 0.7, 1.2), feller);
        builder.sneakClick(fellerKeyed, feller);
        var logged = keyed(laid, 1, Items.SPRUCE_LOG);
        var keyedAll = keyed(logged, 0, Items.SPRUCE_SAPLING);

        int key = 2;
        var inBarrel = Vec3.atCenterOf(INPUT).add(0, 0.6, 0);
        builder.use("key", 100, close, inputFront);
        builder.seeThrough(0, builder.next(), inputFront, 1.2F);
        builder.flight(2, 10, builder.at(16), saplingStack, inputFront.add(0.9, 0.7, -1.2), inputFront);
        builder.sneakClick(14, inputFront);
        builder.flight(32, 12, builder.at(46), new ItemStack(Items.SPRUCE_SAPLING, 16), inBarrel.add(0.6, 1.6, -1), inBarrel);
        builder.flight(46, 12, builder.at(60), new ItemStack(Items.BONE_MEAL, 64), inBarrel.add(0.6, 1.6, -1), inBarrel);

        builder.complex(new Moment(lay, laidAt), new Moment(lay, fellerKeyed), laid, false, new Moment(lay, laidAt),
                List.of(new Firing(new Moment(lay, laidAt + (int) spread), 0)));
        builder.complex(new Moment(lay, fellerKeyed), new Moment(key, 14), logged, false, Moment.NEVER, List.of());

        var firings = new ArrayList<Firing>();

        // The planter sets a sapling from its barrel, then spends bone meal on it until it grows
        builder.step("grow", 110, growing, spotTop);
        builder.seeThrough(0, builder.at(78), spotTop.add(0, 0.5, 0), 1.2F);
        firings.add(new Firing(builder.at(8), 0));
        builder.particles(8, builder.at(14), SceneFx.crumbs(saplingStack, inputFront, spotTop.add(0, 0.3, 0)));
        stage.place(14, SPOT, Blocks.SPRUCE_SAPLING.defaultBlockState());
        firings.add(new Firing(builder.at(40), 0));
        builder.particles(40, builder.at(46), SceneFx.crumbs(boneMeal, inputFront, spotTop.add(0, 0.4, 0)));
        stage.place(46, SPOT, Blocks.SPRUCE_SAPLING.defaultBlockState().setValue(SaplingBlock.STAGE, 1));
        firings.add(new Firing(builder.at(70), 0));
        builder.particles(70, builder.at(76), SceneFx.crumbs(boneMeal, inputFront, spotTop.add(0, 0.4, 0)));
        for (int y = 0; y < TRUNK; y++)
            stage.place(78, SPOT.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
        var leaves = leaves();
        for (var leaf : leaves)
            stage.place(80, leaf, Blocks.SPRUCE_LEAVES.defaultBlockState());

        // The feller follows the trunk and carries every log to the store
        builder.step("fell", 90, tall, Vec3.atCenterOf(SPOT.above(3)));
        builder.seeThrough(0, builder.next(), Vec3.atCenterOf(SPOT.above(2)), 1);
        firings.add(new Firing(builder.at(10), 1));
        for (int y = 0; y < TRUNK; y++)
        {
            var log = SPOT.above(y);
            stage.clear(12 + y * 3, log);
            builder.particles(12 + y * 3, builder.at(20 + y * 3), SceneFx.crumbs(logStack, Vec3.atCenterOf(log), outputTop));
        }

        // The leaves fall away; the gleaner gathers what they drop, saplings to the planter's barrel, the rest to the store, and the farm goes round
        builder.step("glean", 150, ground, spotTop);
        builder.seeThrough(0, builder.at(150), middle(laid.nodes().get(2), 0), 1.2F);
        var drops = drops(leaves);
        for (int index = 0; index < leaves.size(); index++)
            stage.clear(4 + index * 40 / leaves.size(), leaves.get(index));
        int gathered = 70;
        firings.add(new Firing(builder.at(gathered - 2), 2));
        for (var drop : drops)
        {
            var at = Vec3.atCenterOf(drop.leaf());
            var lying = new Vec3(drop.lands().getX() + 0.5, drop.lands().getY() + 0.1, drop.lands().getZ() + 0.5);
            int falls = 4 + leaves.indexOf(drop.leaf()) * 40 / leaves.size();
            builder.flight(falls, 10, builder.at(gathered), drop.stack(), at, lying);
            var to = drop.stack().is(Items.SPRUCE_SAPLING) ? inputFront : outputTop;
            builder.flight(gathered, 12, builder.at(gathered + 12), drop.stack(), lying, to);
        }
        firings.add(new Firing(builder.at(110), 0));
        builder.particles(110, builder.at(116), SceneFx.crumbs(saplingStack, inputFront, spotTop.add(0, 0.3, 0)));
        stage.place(116, SPOT, Blocks.SPRUCE_SAPLING.defaultBlockState());
        builder.label(118, Moment.NEVER, spotTop.add(0, 1.4, 0), name("rune_tree_farm", "again"));

        builder.complex(new Moment(key, 14), Moment.NEVER, keyedAll, false, Moment.NEVER, firings);
        return builder.build();
    }

    /** What a leaf lets fall, and where it comes to rest. */
    record Drop(BlockPos leaf, BlockPos lands, ItemStack stack)
    {
    }

    /** A few of the leaves drop a sapling or sticks as they decay, landing on the ground under them or on what stands there. */
    private static List<Drop> drops(List<BlockPos> leaves)
    {
        var drops = new ArrayList<Drop>();
        // The gleaner beside the trunk reaches the whole tree
        var reached = leaves;
        int[] picks = { 1, 5, 14, 22, 30 };
        for (int index = 0; index < picks.length && picks[index] < reached.size(); index++)
        {
            var leaf = reached.get(picks[index]);
            var stack = index % 2 == 0 ? new ItemStack(Items.SPRUCE_SAPLING) : new ItemStack(Items.STICK);
            drops.add(new Drop(leaf, landing(leaf), stack));
        }
        return drops;
    }

    private static BlockPos landing(BlockPos leaf)
    {
        // The wall and the barrel are the only things standing; everything else falls to the grass
        for (int y = 3; y > 0; y--)
            if (WALL.contains(new BlockPos(leaf.getX(), y - 1, leaf.getZ())))
                return new BlockPos(leaf.getX(), y, leaf.getZ());
        if (leaf.getX() == INPUT.getX() && leaf.getZ() == INPUT.getZ())
            return INPUT.above();
        return new BlockPos(leaf.getX(), 0, leaf.getZ());
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------- quarry

    /**
     * The blocks a breaker takes from each layer: its square widened by one on every side, as a Burst on blocks reaches.
     */
    public static Set<BlockPos> dug(LaidComplex.Node breaker, int y)
    {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (var face : breaker.faces())
        {
            minX = Math.min(minX, face.block().getX());
            maxX = Math.max(maxX, face.block().getX());
            minZ = Math.min(minZ, face.block().getZ());
            maxZ = Math.max(maxZ, face.block().getZ());
        }
        var dug = new LinkedHashMap<BlockPos, Boolean>();
        for (int x = minX - 1; x <= maxX + 1; x++)
            for (int z = minZ - 1; z <= maxZ + 1; z++)
                dug.put(new BlockPos(x, y, z), true);
        return dug.keySet();
    }

    private static @Nullable ItemStack drop(BlockState state)
    {
        if (state.is(Blocks.STONE))
            return new ItemStack(Items.COBBLESTONE);
        if (state.is(Blocks.IRON_ORE))
            return new ItemStack(Items.RAW_IRON);
        if (state.is(Blocks.DIAMOND_ORE))
            return new ItemStack(Items.DIAMOND);
        return null;
    }

    /** The roof, its barrels and the two breakers' squares, laid out the scene's way, for the quarry's game test to build in the world. */
    public static Map<BlockPos, BlockState> quarryRoof()
    {
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        for (int x = ROOF_MIN_X; x <= ROOF_MAX_X; x++)
            for (int z = ROOF_MIN_Z; z <= ROOF_MAX_Z; z++)
                blocks.put(new BlockPos(x, ROOF, z), Blocks.STONE.defaultBlockState());
        blocks.put(STORE_A, barrel(Direction.DOWN));
        blocks.put(STORE_B, barrel(Direction.DOWN));
        for (int x : new int[] { ROOF_MIN_X, ROOF_MAX_X })
            for (int z : new int[] { ROOF_MIN_Z, ROOF_MAX_Z })
                for (int y = 0; y < ROOF; y++)
                    blocks.put(new BlockPos(x, y, z), Blocks.STONE_BRICKS.defaultBlockState());
        return blocks;
    }

    static Scene quarry()
    {
        var design = quarryDesign();
        var builder = Scene.builder(id("rune_quarry"));
        var stage = new Stage(builder);
        stage.floor(ROOF_MIN_X, ROOF_MIN_Z, ROOF_MAX_X, ROOF_MAX_Z, -1, Blocks.STONE.defaultBlockState(), Set.of());

        var above = new SceneView(200, 30, 13, 0.5F, 3, 0);
        var under = new SceneView(200, -24, 12, 0.5F, ROOF - 1.5F, -0.5F);
        // From below, the breakers working on the roof's underside and the stores filling while the pit deepens. The stone in front is seen through
        var rising = new SceneView(200, -14, 11, 0.5F, 3.2F, 0);

        // The stone to dig, open on the side the scene is seen from, with an ore or two in it
        var body = new LinkedHashMap<BlockPos, BlockState>();
        for (int x = -4; x <= 5; x++)
            for (int z = -3; z <= 2; z++)
                for (int y = 0; y < LAYERS; y++)
                    body.put(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        body.put(new BlockPos(-1, 1, 0), Blocks.IRON_ORE.defaultBlockState());
        body.put(new BlockPos(3, 0, 1), Blocks.DIAMOND_ORE.defaultBlockState());

        builder.step("roof", 100, above, new Vec3(0.5, ROOF + 1, 0));
        body.forEach((pos, state) -> stage.place(0, pos, state));
        var roofBlocks = quarryRoof();
        for (var entry : roofBlocks.entrySet())
        {
            var pos = entry.getKey();
            boolean storeBarrel = pos.equals(STORE_A) || pos.equals(STORE_B);
            int at = storeBarrel ? 60 : pos.getY() < ROOF ? 6 + pos.getY() * 2 : 16 + (pos.getZ() - ROOF_MIN_Z) * 4;
            stage.place(at, pos, entry.getValue());
        }
        builder.highlight(60, builder.next(), STORE_A);
        builder.highlight(60, builder.next(), STORE_B);

        int lay = 1;
        builder.use("lay", 200, under, onFace(QUARRY_START));
        var breakerName = name("rune_quarry", "breaker");
        var storeName = name("rune_quarry", "store");
        var laid = layWithPins(stage, design, QUARRY_START, QUARRY_PINS, lay, 14, 34, List.of(breakerName, breakerName, storeName, storeName), false, 1.6);
        int laidAt = 14 + 2 + 34 * (QUARRY_PINS.size() + 1);
        float spread = GravingSpread.done(laid.nodes().size());
        var firings = new ArrayList<Firing>();
        firings.add(new Firing(new Moment(lay, laidAt + (int) spread), 0));

        var storeA = onFace(new RuneFace(STORE_A, Direction.DOWN));
        var storeB = onFace(new RuneFace(STORE_B, Direction.DOWN));

        // Each beat, a breaker takes the nearest layer it reaches and hands what it breaks to the first store with room
        builder.step("dig", 120, rising, new Vec3(0.5, LAYERS - 0.5, 0));
        builder.seeThrough(0, builder.next(), new Vec3(0.5, LAYERS - 0.5, -0.5), 2.5F);
        digLayer(builder, stage, laid, firings, LAYERS - 1, 10, storeA);

        // Down it goes, a layer a beat; the first store full, the second takes the rest
        builder.step("deeper", 140, rising, new Vec3(0.5, 0.5, 0));
        builder.seeThrough(0, builder.at(140), new Vec3(0.5, 0.8, -0.5), 2.5F);
        digLayer(builder, stage, laid, firings, LAYERS - 2, 6, storeA);
        builder.label(56, Moment.NEVER, storeA.add(0, -0.5, 0), name("rune_quarry", "full"));
        digLayer(builder, stage, laid, firings, LAYERS - 3, 66, storeB);

        builder.complex(new Moment(lay, laidAt), Moment.NEVER, laid, false, new Moment(lay, laidAt), firings);
        return builder.build();
    }

    /**
     * Both breakers taking the layer at {@code y}, one beat after the other, what they break flowing to the store.
     */
    private static void digLayer(Scene.Builder builder, Stage stage, LaidComplex laid, List<Firing> firings, int y, int from, Vec3 store)
    {
        for (int breaker = 0; breaker < 2; breaker++)
        {
            int at = from + breaker * 22;
            firings.add(new Firing(builder.at(at), breaker));
            var taken = dug(laid.nodes().get(breaker), y);
            var center = Vec3.ZERO;
            int count = 0;
            var kinds = new LinkedHashMap<Item, Boolean>();
            for (var pos : taken)
            {
                var state = stage.blocks.get(pos);
                if (state == null)
                    continue;
                var drop = drop(state);
                if (drop != null)
                    kinds.put(drop.getItem(), true);
                stage.clear(at + 2, pos);
                center = center.add(Vec3.atCenterOf(pos));
                count++;
            }
            if (count == 0)
                continue;
            center = center.scale(1.0 / count);
            builder.puff(at + 2, SceneFx.poof(center, new Vec3(1.5, 0.2, 1.5)));
            for (var kind : kinds.keySet())
                builder.particles(at + 3, builder.at(at + 18), SceneFx.crumbs(new ItemStack(kind), center, store));
        }
    }
}
