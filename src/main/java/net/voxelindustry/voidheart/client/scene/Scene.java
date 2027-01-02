package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamSegment;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.HeadStrike;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A short film of how something is built and used: steps of annotated action over real block models, written as a script and worked out from the time alone.
 * Nothing in it can be touched, and nothing in it runs: a scene has no world to fall out of step with.
 *
 * @param floor    blocks lying under the action from the first frame, neither animated nor part of what is taught
 * @param beam     the forge's beam, when the scene has one
 * @param rings    an armillary's rings, when the scene has one
 */
public record Scene(Identifier id, List<Step> steps, List<Cue> cues, List<Place> floor, @Nullable Beam beam, @Nullable VoidCube voidCube, @Nullable Rings rings)
{
    /**
     * @param view   where the camera moves to during this step
     * @param anchor what the step's text is about, in scene blocks
     * @param use    whether the step is something the player does with a right click
     */
    public record Step(String name, int ticks, SceneView view, Vec3 anchor, boolean use)
    {
    }

    /**
     * A point in time, held by step so that a step lengthened for its text keeps what happens in it together.
     */
    public record Moment(int step, int offset)
    {
        public static final Moment NEVER = new Moment(-1, 0);

        int resolve(SceneTimeline timeline)
        {
            return this == NEVER ? Integer.MAX_VALUE : timeline.at(step, offset);
        }
    }

    /** In place of a color: the one of the research's constellation. */
    public static final int THEME = -1;

    public sealed interface Cue permits Place, Clear, Ghost, Highlight, Flight, Reach, Link, Outline, Label, Click, Actor, Particles, Key, Creature, Spell,
            Complex, SeeThrough, Pearl, Cradle, Lens, Strike, Thicket, Pot, Nursery, Flower, ConquestCue
    {
    }

    /**
     * A level that moves over time: from one moment to another it goes on from where the changes before left it to this level, at an even pace. Before
     * the first, it stands at 0.
     */
    public record Change(Moment from, Moment to, float level)
    {
    }

    /**
     * A Collapsing Rubrum Pearl under its chain, drawn by the renderer it has in the world.
     *
     * @param growth  how far it has grown, from a speck at 0 to ripe at 1
     * @param fed     from when Fiery and void energy run into it, until starves
     * @param choir   the pearl whose pace its choir keeps, null while it hangs alone
     * @param joins   when it falls into step with its choir
     * @param rings   the superfluid wound about it, against all it can hold
     * @param pours   cradles pouring into it
     * @param draws   when a tesseract starts drawing its rings off, toward drawTo
     */
    public record Pearl(Moment from, Moment to, BlockPos pos, List<Change> growth, Moment fed, Moment starves, @Nullable BlockPos choir, Moment joins,
                        List<Change> rings, List<Pour> pours, Moment draws, @Nullable Vec3 drawTo) implements Cue
    {
    }

    /**
     * A cradle's stream into a pearl, forming from starts and fading from stops.
     */
    public record Pour(BlockPos cradle, Moment starts, Moment stops)
    {
    }

    /**
     * A ringed pearl pressing essence down onto the vessel under it, drawn as the world draws its lens.
     *
     * @param pearl  the pressing pearl's block
     * @param below  how many blocks under the pearl the vessel stands
     * @param rgb    the colour of the essence pressed
     * @param vessel the vessel's state
     */
    public record Lens(Moment from, Moment to, BlockPos pearl, int below, int rgb, BlockState vessel) implements Cue
    {
    }

    /**
     * A head of an Armed glebe striking a foe, drawn as the world draws it. The head's own block is placed as any other, and stands spent from here on.
     *
     * @param feet   where the foe stands as it lands, whose middle a thorn or a lash goes for
     * @param potted the side of its block a potted head's pot stands against, or null for a glebe's
     */
    public record Strike(Moment at, BlockPos head, HeadStrike strike, Allele feed, Vec3 feet, float width, float height, @Nullable Direction potted) implements Cue
    {
        public Strike(Moment at, BlockPos head, HeadStrike strike, Allele feed, Vec3 feet, float width, float height)
        {
            this(at, head, strike, feed, feet, width, height, null);
        }

        /** Ticks after the head lets go at which the game would land it. */
        public int lands()
        {
            return strike.landsAfter(Vec3.atCenterOf(head).distanceTo(feet.add(0, height / 2, 0)));
        }

        /** The spot on the foe it goes for. */
        public Vec3 middle()
        {
            return feet.add(0, height * 0.6, 0);
        }
    }

    /**
     * The briars an Armed root head throws up, growing from one moment and withering toward another.
     *
     * @param foot   the block its middle column stands in, over its head
     * @param alongX whether its row runs east and west
     */
    public record Thicket(Moment from, Moment to, BlockPos foot, boolean alongX, HeadStrike strike, Allele feed) implements Cue
    {
    }

    /**
     * A potted cutting as it stands from one moment to another, drawn as the world draws it.
     *
     * @param against the side of its block it stands against
     * @param plant   what grows in it, a cell of its habit
     */
    public record Pot(Moment from, Moment to, BlockPos pos, Direction against, BlockState plant, boolean wilted) implements Cue
    {
    }

    /**
     * The mouth of a nursery that stands formed, what hangs in it and its lance's beam, drawn as the world draws them. Its blocks are placed as any other.
     *
     * @param lance    the lance's block, over the middle of the mouth
     * @param seeded   when a cold seed is hung in it
     * @param lights   when that becomes a star, no sooner than it is hung
     * @param kindled  how far the seed is kindled, from 0 to 1
     * @param heat     from cold at -1 to hot at 1, and likewise weight from swollen to dense and voice from serene to raging
     * @param trembles how near the star is to flaring, from 0 to 1
     * @param stains   the sins that show in it, each set in place of the one before
     */
    public record Nursery(Moment from, Moment to, BlockPos lance, Moment seeded, Moment lights, List<Change> kindled, List<Change> heat, List<Change> weight,
                          List<Change> voice, List<Change> trembles, List<Beaming> beams, List<Feed> feeds, List<Stained> stains, List<Moment> flares) implements Cue
    {
        public Nursery
        {
            kindled = List.copyOf(kindled);
            heat = List.copyOf(heat);
            weight = List.copyOf(weight);
            voice = List.copyOf(voice);
            trembles = List.copyOf(trembles);
            beams = List.copyOf(beams);
            feeds = List.copyOf(feeds);
            stains = List.copyOf(stains);
            flares = List.copyOf(flares);
        }
    }

    /**
     * A Monstrance as it stands from one moment to another, drawn as the world draws it, and the Barren graft that closes it.
     *
     * @param foot    the block its stem comes up in
     * @param size    how far grown it is, by the stage it has reached
     * @param petals  the kinds it has taken
     * @param grafted when a graft is cut into its stem, on that of its four sides, and {@code blows} when that is struck
     * @param dulled  how much of its colour that has taken, from 0 to 1, {@code opened} how far its eye has sunk away from the wound, and {@code knit} how far
     *                that is sewn, up to 2 as it shuts
     * @param fed     while Contravoid climbs its stem
     * @param withers when it starts to dry and fall apart
     */
    public record Flower(Moment from, Moment to, BlockPos foot, float yaw, int size, Genome strain, List<KindTally.Petal> petals, Moment grafted, int side,
                         List<Moment> blows, List<Change> dulled, List<Change> opened, List<Change> knit, List<Beaming> fed, Moment withers) implements Cue
    {
        public Flower
        {
            petals = List.copyOf(petals);
            blows = List.copyOf(blows);
            dulled = List.copyOf(dulled);
            opened = List.copyOf(opened);
            knit = List.copyOf(knit);
            fed = List.copyOf(fed);
        }
    }

    /** A lance's beam, up from one moment to another. */
    public record Beaming(Moment from, Moment to)
    {
    }

    /**
     * What a sluice pours into a star from one moment to another.
     *
     * @param corner of the rim, as {@link net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout#corner} counts them
     * @param width  how wide it runs, from 1
     */
    public record Feed(Moment from, Moment to, int corner, EssenceType essence, int width)
    {
    }

    public record Stained(Moment at, List<StarLook.Stain> stains)
    {
    }

    /**
     * A Crystal Cradle's bed and the bundle rising out of it, drawn by the renderer it has in the world. The cradle's own block is placed as any other.
     *
     * @param held   shards' worth laid in it
     * @param grown  shards' worth grown into its bundle, which a pour takes back down
     * @param source what feeds it, pooled at the bundle's foot from feeds until stops
     */
    public record Cradle(Moment from, Moment to, BlockPos pos, CrystalKind kind, List<Change> held, List<Change> grown, CrystalCradleTile.Source source,
                         Moment feeds, Moment stops) implements Cue
    {
    }

    /**
     * What only its own renderer can show: blocks whose model is empty, and what machines do once they work.
     */
    public enum Role
    {
        COLLECTOR,
        SPIKE,
        ENGINE,
        FISSURE,
        /** A fissure closing over the two seconds after it starts to work. */
        FISSURE_CLOSING,
        BARRIER,
        REACTOR,
        /** An organ's making, rising out of its font through a hymn of amount ticks from works, then drawn into the console facing south. */
        KNITTING,
        /** A wind chime facing south, turning quietly and ringing out from works, for amount ticks or for good at 0. */
        CHIME
    }

    /**
     * Something drawn by the renderer it has in the world, standing from one moment to another and at work from a third.
     *
     * @param works  when it starts doing what it does, never for something that only stands there
     * @param target where what it sends goes, in scene blocks, when it sends anything
     * @param rgb    the color of what it burns or carries, for those that take one
     * @param amount how much of it there is, for those that come in sizes: the width of a fissure
     */
    public record Actor(Moment from, Moment to, BlockPos pos, Role role, Moment works, @Nullable Vec3 target, int rgb, float amount) implements Cue
    {
    }

    /**
     * An Underway key at work in its hatch, its shield losing the pane the game picks for each blow and coming back whole at each reform. The hatch opens at
     * charged.
     *
     * @param pos   the key's spot, at a corner of the scene's blocks
     * @param blows in the order they land
     */
    public record Key(Moment from, Moment to, BlockPos pos, Moment charges, Moment charged, List<Blow> blows, List<Moment> reforms) implements Cue
    {
    }

    public record Blow(Moment at, Vec3 from)
    {
    }

    /**
     * A creature of the game drawn by its own renderer, facing what it goes for between legs, striking so that each blow lands at its moment.
     *
     * @param legs in order, none starting before the one before it ends
     */
    public record Creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls,
                           Map<EquipmentSlot, ItemStack> gear, List<Bout> bouts, @Nullable AbominationDesign body, @Nullable Walked walked) implements Cue
    {
        public Creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls,
                        Map<EquipmentSlot, ItemStack> gear, List<Bout> bouts, @Nullable AbominationDesign body)
        {
            this(from, type, start, legs, faces, blows, falls, gear, bouts, body, null);
        }

        public Creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls)
        {
            this(from, type, start, legs, faces, blows, falls, Map.of(), List.of());
        }

        public Creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls,
                        Map<EquipmentSlot, ItemStack> gear, List<Bout> bouts)
        {
            this(from, type, start, legs, faces, blows, falls, gear, bouts, null);
        }
    }

    /** The strain a Changeling is walked by, and what it turns to at each moment, walking until the first. Cut, the strain is gone once it has fallen. */
    public record Walked(Genome strain, int seed, List<Turn> turns)
    {
        public Walked
        {
            turns = List.copyOf(turns);
        }
    }

    public record Turn(Moment at, ChangelingGraft.Mood mood)
    {
    }

    /**
     * What a rune leaves on a creature it reaches, shown on the creature itself.
     */
    public enum Look
    {
        /** Alight, as the game draws anything on fire. */
        BURNING,
        /** The red flash of a blow taken. */
        HURT,
        /** A ring of the script turning slowly at its feet. */
        STILLED,
        /** The ring, with glyphs standing round it like stakes. */
        PINNED,
        /** Gone dark, out of step, its ring of the script drawn in Void's colour. */
        FOLDED,
        /** A crown of the script over its head. */
        RADIANT,
        /** Glyphs dripping from it. */
        BLEEDING,
        /** Glyphs rising from it. */
        MENDED,
        /** Not there to be seen, as once it is through a portal. */
        UNSEEN
    }

    /** A look worn from one moment to another. */
    public record Bout(Moment from, Moment to, Look look)
    {
        private static final int HURT_TICKS = 10;

        /** The flash of a blow landing at this moment. */
        public static Bout hurt(Moment at)
        {
            return new Bout(at, new Moment(at.step(), at.offset() + HURT_TICKS), Look.HURT);
        }
    }

    /**
     * How a rune's working shows, drawn in glyphs of the script as the game draws it.
     */
    public enum Shape
    {
        /** A glyph flying from start to end with a halo, as a rune's bolt does, gone on arrival. */
        BOLT,
        /** Small glyphs lit along a line from start to end and burning out: a beam, a chain's leap, a tether's pulse. */
        LINE,
        /** Glyphs lit flat in a ring of its size round start, with the element's glyph in the middle, burning out: a burst. */
        BURST,
        /** Glyphs lighting and going out round the edge of a field of its size, its element's glyph in the middle: a ward. */
        WARD,
        /** Glyphs lit ever nearer the middle of a field of its size: the hole a Void burst opens. */
        HOLE,
        /** The element's glyph at start, facing the viewer, burning out: what a rune leaves on what it reaches. */
        MARK,
        /** The element's glyph lying flat on a face, start on it and end the way the face looks, burning out. */
        SEAL
    }

    /**
     * A rune's working, from one moment to another.
     *
     * @param end   where a bolt or a line goes, the way a seal's face looks, else unused
     * @param size  a ring's or field's radius in blocks, for those that have one
     * @param glyph the character of the script for its element, as RuneCasting picks it
     */
    public record Spell(Moment from, Moment to, Shape shape, Vec3 start, Vec3 end, float size, int rgb, int glyph) implements Cue
    {
    }

    /**
     * A rune complex lying on faces of the scene, drawn as the game draws one: the ghost a Graven Tablet shows before it is laid, or graved, spreading out
     * from its first rune as it is laid and lit as each of its runes acts.
     *
     * @param complex in scene blocks, keys and all
     * @param ghost   whether it is only the tablet's ghost of where it would lie
     * @param laid    when it is graved and starts spreading, never for a ghost
     * @param firings each act of one of its runes, a message running on from it along its edges
     */
    public record Complex(Moment from, Moment to, LaidComplex complex, boolean ghost, Moment laid, List<Firing> firings) implements Cue
    {
    }

    public record Firing(Moment at, int node)
    {
    }

    /**
     * Blocks between the viewer and a point fade while it lasts, so that what lies behind a wall or under a roof shows through it. They are those within a
     * cone that opens towards the viewer from the point, whichever way the view turns.
     *
     * @param radius in blocks around the point, the cone's width where it starts
     */
    public record SeeThrough(Moment from, Moment to, Vec3 focus, float radius) implements Cue
    {
    }

    public record Leg(Moment at, Vec3 to, int walk)
    {
    }

    /**
     * How a link shows what it carries.
     */
    public enum Flow
    {
        /** A plain line: a distance, or two things that belong together. */
        STILL,
        /** Pulses running from start to end, as essence does between relays. */
        PULSE,
        /** A jagged arc, as energy leaps between pylons. */
        ARC
    }

    /**
     * A block arriving. One that arrives where another already stands replaces it at once, which is how things light up.
     */
    public record Place(Moment at, BlockPos pos, BlockState state) implements Cue
    {
    }

    /** A block leaving. */
    public record Clear(Moment at, BlockPos pos) implements Cue
    {
    }

    public record Ghost(Moment from, Moment to, BlockPos pos, BlockState state) implements Cue
    {
    }

    public record Highlight(Moment from, Moment to, BlockPos pos) implements Cue
    {
    }

    /**
     * An item appearing at start, travelling to end, and staying there until it is gone.
     */
    public record Flight(Moment from, int travel, Moment gone, ItemStack stack, Vec3 start, Vec3 end) implements Cue
    {
    }

    /**
     * How far something reaches: a ring of light lying flat that spreads out from its middle, under a dome where it is the
     * sphere a block shows in the world.
     *
     * @param radius in blocks from the center
     */
    public record Reach(Moment from, Moment to, Vec3 center, float radius, int rgb, boolean dome) implements Cue
    {
    }

    /**
     * A line from one point to another that grows from its start.
     */
    public record Link(Moment from, Moment to, Vec3 start, Vec3 end, int rgb, Flow flow) implements Cue
    {
    }

    /**
     * The edges of a box, around the room a structure takes or the blocks a gesture covers.
     */
    public record Outline(Moment from, Moment to, Vec3 min, Vec3 max, int rgb) implements Cue
    {
    }

    /**
     * A few words pinned to a point of the scene, for a number the picture cannot give by itself.
     */
    public record Label(Moment from, Moment to, Vec3 at, Component text) implements Cue
    {
    }

    /**
     * A right click landing on a point, once.
     */
    public record Click(Moment at, Vec3 pos, boolean sneak) implements Cue
    {
    }

    /**
     * Particles let out from one moment to another. Those born before the end live their lives out, and one that starts and ends at once is a single puff.
     */
    public record Particles(Moment from, Moment to, SceneEmitter emitter) implements Cue
    {
    }

    /**
     * @param view what the beam's strands look for, the scene's finished structure
     */
    public record Beam(Moment forms, Moment dissolves, SceneBeamView view, List<BeamSegment> segments)
    {
    }

    public record VoidCube(Moment warms, Moment cools)
    {
    }

    /**
     * An armillary's rings over its core, rising, turning as fast as what the armillary is doing asks, and tearing a portal open between them.
     *
     * @param spins   changes of pace, in order. Until the first, the rings turn at their steady pace with the inner ring lit
     * @param falters when the connection starts to fail, the rings stuttering worse until the portal closes
     * @param portal  the colour of the portal's rim
     */
    public record Rings(BlockPos core, Moment rises, List<Spin> spins, Moment opens, Moment falters, Moment closes, int portal)
    {
    }

    /**
     * @param warmth how lit the inner ring wants to be, from cold at 0 to glowing at 1
     */
    public record Spin(Moment at, float spin, float warmth)
    {
    }

    public String textKey(int step)
    {
        return "voidheart.scene." + id.getPath() + "." + steps.get(step).name();
    }

    public String titleKey()
    {
        return "voidheart.scene." + id.getPath();
    }

    /**
     * Times each step for the text it has to show.
     */
    public SceneTimeline timeline(java.util.function.ToIntFunction<String> textLength)
    {
        int[] durations = new int[steps.size()];
        for (int step = 0; step < durations.length; step++)
            durations[step] = SceneTimeline.duration(steps.get(step).ticks(), textLength.applyAsInt(textKey(step)));
        return new SceneTimeline(durations);
    }

    /**
     * What stands at the end of the scene.
     */
    public List<Place> finished()
    {
        var finished = new java.util.LinkedHashMap<BlockPos, Place>();
        for (var cue : cues)
        {
            if (cue instanceof Place place)
                finished.put(place.pos(), place);
            else if (cue instanceof Clear clear)
                finished.remove(clear.pos());
        }
        return List.copyOf(finished.values());
    }

    public static Builder builder(Identifier id)
    {
        return new Builder(id);
    }

    public static final class Builder
    {
        private final Identifier  id;
        private final List<Step>  steps = new ArrayList<>();
        private final List<Cue>   cues  = new ArrayList<>();
        private final List<Place> floor = new ArrayList<>();

        private BlockPos beamForge;
        private final Map<BlockPos, EssenceType> beamAspects = new HashMap<>();
        private Moment   beamForms;
        private Moment   beamDissolves;
        private VoidCube voidCube;

        private BlockPos         ringsCore;
        private Moment           ringsRise;
        private final List<Spin> spins = new ArrayList<>();
        private Moment           portalOpens   = Moment.NEVER;
        private Moment           ringsFalter   = Moment.NEVER;
        private Moment           portalCloses  = Moment.NEVER;
        private int              portalRgb;

        private Builder(Identifier id)
        {
            this.id = id;
        }

        public Builder floor(int fromX, int fromZ, int toX, int toZ, int y, BlockState state)
        {
            for (int x = fromX; x <= toX; x++)
            {
                for (int z = fromZ; z <= toZ; z++)
                    floor.add(new Place(new Moment(0, 0), new BlockPos(x, y, z), state));
            }
            return this;
        }

        public Builder step(String name, int ticks, SceneView view, Vec3 anchor)
        {
            steps.add(new Step(name, ticks, view, anchor, false));
            return this;
        }

        public Builder use(String name, int ticks, SceneView view, Vec3 anchor)
        {
            steps.add(new Step(name, ticks, view, anchor, true));
            return this;
        }

        /** A moment of the step being written. */
        public Moment at(int offset)
        {
            return new Moment(steps.size() - 1, offset);
        }

        /** The start of the step after the one being written. */
        public Moment next()
        {
            return new Moment(steps.size(), 0);
        }

        public Builder place(int offset, BlockPos pos, BlockState state)
        {
            cues.add(new Place(at(offset), pos, state));
            return this;
        }

        public Builder clear(int offset, BlockPos pos)
        {
            cues.add(new Clear(at(offset), pos));
            return this;
        }

        public Builder ghost(int offset, Moment to, BlockPos pos, BlockState state)
        {
            cues.add(new Ghost(at(offset), to, pos, state));
            return this;
        }

        public Builder highlight(int offset, Moment to, BlockPos pos)
        {
            cues.add(new Highlight(at(offset), to, pos));
            return this;
        }

        public Builder flight(int offset, int travel, Moment gone, ItemStack stack, Vec3 start, Vec3 end)
        {
            cues.add(new Flight(at(offset), travel, gone, stack, start, end));
            return this;
        }

        public Builder seeThrough(int offset, Moment to, Vec3 focus, float radius)
        {
            cues.add(new SeeThrough(at(offset), to, focus, radius));
            return this;
        }

        public Builder reach(int offset, Moment to, Vec3 center, float radius, int rgb)
        {
            cues.add(new Reach(at(offset), to, center, radius, rgb, false));
            return this;
        }

        /** {@link #reach} of what shows a sphere in the world, such as a pylon's field. */
        public Builder field(int offset, Moment to, Vec3 center, float radius, int rgb)
        {
            cues.add(new Reach(at(offset), to, center, radius, rgb, true));
            return this;
        }

        public Builder link(int offset, Moment to, Vec3 start, Vec3 end, int rgb, Flow flow)
        {
            cues.add(new Link(at(offset), to, start, end, rgb, flow));
            return this;
        }

        /** Around every block from one corner to the other, both included. */
        public Builder outline(int offset, Moment to, BlockPos from, BlockPos until, int rgb)
        {
            var min = BlockPos.min(from, until);
            var max = BlockPos.max(from, until);
            cues.add(new Outline(at(offset), to, Vec3.atLowerCornerOf(min), Vec3.atLowerCornerOf(max.offset(1, 1, 1)), rgb));
            return this;
        }

        public Builder label(int offset, Moment to, Vec3 at, Component text)
        {
            cues.add(new Label(at(offset), to, at, text));
            return this;
        }

        /** A distance: a line between two points with what it measures written at its middle. */
        public Builder measure(int offset, Moment to, Vec3 start, Vec3 end, Component text, int rgb)
        {
            link(offset, to, start, end, rgb, Flow.STILL);
            return label(offset + 6, to, start.lerp(end, 0.5), text);
        }

        public Builder actor(int offset, Moment to, BlockPos pos, Role role)
        {
            return actor(offset, to, pos, role, Moment.NEVER, null, THEME, 1);
        }

        public Builder actor(int offset, Moment to, BlockPos pos, Role role, Moment works, @Nullable Vec3 target, int rgb, float amount)
        {
            cues.add(new Actor(at(offset), to, pos, role, works, target, rgb, amount));
            return this;
        }

        /** From a moment of its own, since it is written once all its blows are known. */
        public Builder key(Moment from, Moment to, BlockPos pos, Moment charges, Moment charged, List<Blow> blows, List<Moment> reforms)
        {
            cues.add(new Key(from, to, pos, charges, charged, List.copyOf(blows), List.copyOf(reforms)));
            return this;
        }

        public Builder creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls)
        {
            cues.add(new Creature(from, type, start, List.copyOf(legs), faces, List.copyOf(blows), falls));
            return this;
        }

        public Builder creature(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, Moment falls,
                                Map<EquipmentSlot, ItemStack> gear, List<Bout> bouts)
        {
            cues.add(new Creature(from, type, start, List.copyOf(legs), faces, List.copyOf(blows), falls, Map.copyOf(gear), List.copyOf(bouts)));
            return this;
        }

        /** One of a line's, which fights nobody and holds whatever it was armed with. */
        public Builder soldier(Moment from, AbominationDesign body, Map<EquipmentSlot, ItemStack> arms, Vec3 start, List<Leg> legs, Vec3 faces, List<Bout> bouts)
        {
            cues.add(soldierOf(from, body, arms, start, legs, faces, bouts));
            return this;
        }

        static Creature soldierOf(Moment from, AbominationDesign body, Map<EquipmentSlot, ItemStack> arms, Vec3 start, List<Leg> legs, Vec3 faces, List<Bout> bouts)
        {
            return new Creature(from, FactoryContent.SOLDIER, start, List.copyOf(legs), faces, List.of(), Moment.NEVER, Map.copyOf(arms), List.copyOf(bouts), body);
        }

        public Builder abomination(Moment from, AbominationDesign body, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, List<Bout> bouts)
        {
            cues.add(new Creature(from, Abomination.typeOf(body.size()), start, List.copyOf(legs), faces, List.copyOf(blows), Moment.NEVER, Map.of(),
                    List.copyOf(bouts), body));
            return this;
        }

        /** A made creature that falls at a moment, as a slain one does. */
        public Builder abomination(Moment from, AbominationDesign body, Vec3 start, List<Leg> legs, Vec3 faces, List<Moment> blows, List<Bout> bouts,
                                   Moment falls)
        {
            cues.add(new Creature(from, Abomination.typeOf(body.size()), start, List.copyOf(legs), faces, List.copyOf(blows), falls, Map.of(),
                    List.copyOf(bouts), body));
            return this;
        }

        public Builder spell(int offset, Moment to, Shape shape, Vec3 start, Vec3 end, float size, int rgb, int glyph)
        {
            cues.add(new Spell(at(offset), to, shape, start, end, size, rgb, glyph));
            return this;
        }

        /** A bolt flying for travel ticks, gone as it lands. */
        public Builder bolt(int offset, int travel, Vec3 start, Vec3 end, int rgb, int glyph)
        {
            return spell(offset, at(offset + Math.max(1, travel)), Shape.BOLT, start, end, 0, rgb, glyph);
        }

        /** From a moment of its own, since its firings are known only once what it does has been written. */
        public Builder complex(Moment from, Moment to, LaidComplex complex, boolean ghost, Moment laid, List<Firing> firings)
        {
            cues.add(new Complex(from, to, complex, ghost, laid, List.copyOf(firings)));
            return this;
        }

        public Builder particles(int offset, Moment to, SceneEmitter emitter)
        {
            cues.add(new Particles(at(offset), to, emitter));
            return this;
        }

        /** Everything the emitter lets out at once, and nothing after. */
        public Builder puff(int offset, SceneEmitter emitter)
        {
            return particles(offset, at(offset), emitter);
        }

        public Builder click(int offset, Vec3 pos)
        {
            cues.add(new Click(at(offset), pos, false));
            return this;
        }

        public Builder sneakClick(int offset, Vec3 pos)
        {
            cues.add(new Click(at(offset), pos, true));
            return this;
        }

        public Builder beam(int offset, Moment dissolves, BlockPos forge)
        {
            beamForge = forge;
            beamForms = at(offset);
            beamDissolves = dissolves;
            return this;
        }

        /**
         * What the collector placed at pos is attuned to, as the beam reads it: in a level its block entity says so.
         */
        public Builder attune(BlockPos pos, EssenceType aspect)
        {
            beamAspects.put(pos, aspect);
            return this;
        }

        public Builder voidCube(int offset, Moment cools)
        {
            voidCube = new VoidCube(at(offset), cools);
            return this;
        }

        public Builder rings(int offset, BlockPos core)
        {
            ringsCore = core;
            ringsRise = at(offset);
            return this;
        }

        public Builder spin(int offset, float spin, float warmth)
        {
            spins.add(new Spin(at(offset), spin, warmth));
            return this;
        }

        public Builder portal(int offset, int rgb)
        {
            portalOpens = at(offset);
            portalRgb = rgb;
            return this;
        }

        /**
         * The connection failing from this moment, until its portal closes at closes.
         */
        public Builder falter(int offset, Moment closes)
        {
            ringsFalter = at(offset);
            portalCloses = closes;
            return this;
        }

        public Builder pearl(Moment from, Moment to, BlockPos pos, List<Change> growth, Moment fed, Moment starves, @Nullable BlockPos choir, Moment joins,
                             List<Change> rings, List<Pour> pours, Moment draws, @Nullable Vec3 drawTo)
        {
            cues.add(new Pearl(from, to, pos, List.copyOf(growth), fed, starves, choir, joins, List.copyOf(rings), List.copyOf(pours), draws, drawTo));
            return this;
        }

        public Builder cradle(Moment from, Moment to, BlockPos pos, CrystalKind kind, List<Change> held, List<Change> grown, CrystalCradleTile.Source source,
                              Moment feeds, Moment stops)
        {
            cues.add(new Cradle(from, to, pos, kind, List.copyOf(held), List.copyOf(grown), source, feeds, stops));
            return this;
        }

        public Builder lens(int offset, Moment to, BlockPos pearl, int below, int rgb, BlockState vessel)
        {
            cues.add(new Lens(at(offset), to, pearl, below, rgb, vessel));
            return this;
        }

        public Builder strike(Strike strike)
        {
            cues.add(strike);
            return this;
        }

        /** A thicket that stands as long as the game's does. */
        public Builder thicket(int offset, BlockPos foot, boolean alongX, HeadStrike strike, Allele feed)
        {
            cues.add(new Thicket(at(offset), at(offset + GlebeBalance.THICKET_TICKS), foot, alongX, strike, feed));
            return this;
        }

        public Builder pot(Pot pot)
        {
            cues.add(pot);
            return this;
        }

        public Builder nursery(Nursery nursery)
        {
            cues.add(nursery);
            return this;
        }

        public Builder flower(Flower flower)
        {
            cues.add(flower);
            return this;
        }

        public Builder conquest(ConquestCue cue)
        {
            cues.add(cue);
            return this;
        }

        /** A creature a glebe strain walks in its sleep. */
        public Builder changeling(Moment from, EntityType<?> type, Vec3 start, List<Leg> legs, Vec3 faces, List<Bout> bouts, Walked walked)
        {
            cues.add(new Creature(from, type, start, List.copyOf(legs), faces, List.of(), Moment.NEVER, Map.of(), List.copyOf(bouts), null, walked));
            return this;
        }

        public Scene build()
        {
            var rings = ringsCore == null ? null : new Rings(ringsCore, ringsRise, List.copyOf(spins), portalOpens, ringsFalter, portalCloses, portalRgb);
            var scene = new Scene(id, List.copyOf(steps), List.copyOf(cues), List.copyOf(floor), null, voidCube, rings);
            if (beamForge == null)
                return scene;

            // The beam is resolved by the rules the real forge follows, so a scene whose structure would not work has no beam to show
            var view = new SceneBeamView(scene.finished(), beamAspects);
            var resolution = BeamResolver.resolve(view, beamForge);
            return new Scene(id, scene.steps(), scene.cues(), scene.floor(), new Beam(beamForms, beamDissolves, view, resolution.segments()), voidCube, rings);
        }
    }
}
