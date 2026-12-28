package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Look;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Shape;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.BileLitany;
import net.voxelindustry.voidheart.common.content.rune.DragoonBeamLitany;
import net.voxelindustry.voidheart.common.content.rune.FuneraryFlameLitany;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The film the Graving Table shows of a rune at work: the item it is set in, worn or held by a stand-in of the player, what wakes it, the form it takes, and
 * what it leaves on those it reaches. Worked out from the same outcome the server lays down, so what the film shows is what the rune does; its numbers are the
 * foretelling's to give.
 * <p>
 * The stage is small and the same for every rune: the player at one end facing a few zombies, a wolf of theirs beside them for what gives or spares allies.
 * Distances are the rune's own where the stage holds them and drawn in where it does not, since the film shows what happens, not how far.
 */
public final class RuneForesight
{
    /** How long the film runs before it starts over. */
    public static final int FILM_TICKS = 110;
    static final int        WAKES      = 18;

    private static final SceneView VIEW       = new SceneView(-34, 30, 7.2F, 4.6F, 0.9F, 2.6F);
    // A pane that is not much wider than tall looks down the stage's length, from behind the player, which keeps those on it larger
    private static final SceneView TALL       = new SceneView(-84, 40, 1, 4.5F, 0.7F, 2.5F);
    private static final SceneView SIDE       = new SceneView(VIEW.yaw(), VIEW.pitch(), 1, 4.5F, 0.7F, 2.5F);
    private static final float     WIDE_SHAPE = 1.3F;
    private static final float     FIT_ROOM   = 1.08F;
    private static final float     STAGE_REACH = 3.4F;
    private static final double    BOLT_SPEED  = 1.1;
    private static final int       MARK_TICKS  = 12;
    private static final int       LINE_TICKS  = 10;
    private static final int       CHAIN_STEP  = 4;
    private static final int       BURST_TICKS = 16;
    private static final int       MENDS_TICKS = 40;
    private static final double    PUSH_LEAST  = 0.5;
    private static final double    PUSH_MOST   = 1.6;

    private static final Vec3 USER  = new Vec3(1.5, 0, 2.5);
    private static final Vec3 ALLY  = new Vec3(2.6, 0, 4.4);
    private static final Vec3 NEAR  = new Vec3(2.9, 0, 2.5);
    private static final Vec3 SEAL  = new Vec3(4.5, 0, 2.5);
    // Clear of the stone a rune on the world acts on, and of the way to the seal
    private static final Vec3 WAKER = new Vec3(5.2, 0, 4.2);
    // Bone meal grows a crop two to five stages
    private static final int  CROP_SOWN  = 0;
    private static final int  CROP_GROWN = 4;
    // How long after planting the rune is shown acting again to grow what it planted
    private static final int  REGROW_TICKS = 25;

    private RuneForesight()
    {
    }

    /**
     * Someone on the stage, written as the film decides what happens to them and turned into a cue once it is done.
     */
    private static final class Figure
    {
        final EntityType<?>                 type;
        Vec3                                start;
        final List<Leg>                     legs  = new ArrayList<>();
        final List<Moment>                  blows = new ArrayList<>();
        final List<Bout>                    bouts = new ArrayList<>();
        final Map<EquipmentSlot, ItemStack> gear  = new EnumMap<>(EquipmentSlot.class);
        final boolean                       user;
        final boolean                       ally;
        Vec3   faces;
        Vec3   at;
        Moment falls = Moment.NEVER;

        Figure(EntityType<?> type, Vec3 start, Vec3 faces, boolean user, boolean ally)
        {
            this.type = type;
            this.start = start;
            this.at = start;
            this.faces = faces;
            this.user = user;
            this.ally = ally;
        }

        Vec3 head()
        {
            return at.add(0, type.getHeight() + 0.35, 0);
        }

        Vec3 chest()
        {
            return at.add(0, type.getHeight() * 0.6, 0);
        }

        void walk(int offset, Vec3 to, int ticks)
        {
            legs.add(new Leg(new Moment(0, offset), to, ticks));
            at = to;
        }

        void wear(int from, int ticks, Look look)
        {
            bouts.add(new Bout(new Moment(0, from), new Moment(0, Math.min(FILM_TICKS, from + Math.max(1, ticks))), look));
        }
    }

    /**
     * The camera for a stage of this size, drawn back until the floor and those standing on it fit: from the side where the stage is much wider than tall,
     * else turned down the stage's length, as for the Foresight's pane beside the table.
     */
    public static SceneView framed(int width, int height)
    {
        return fitted(width > height * WIDE_SHAPE ? SIDE : TALL, width, height);
    }

    /** The film's own side-on camera, drawn back until the floor and those standing on it fit a stage of this size, as the film opened wide shows it. */
    public static SceneView framedSide(int width, int height)
    {
        return fitted(SIDE, width, height);
    }

    private static SceneView fitted(SceneView view, int width, int height)
    {
        var spread = spread(view);
        float shorter = Math.min(width, height);
        float span = Math.max(spread[0] * shorter / width, spread[1] * shorter / height) * FIT_ROOM;
        return new SceneView(view.yaw(), view.pitch(), span, view.x(), view.y(), view.z());
    }

    /**
     * How tall a stage this wide must be to show the whole film looking down the stage's length, with no room to spare: a pane free to choose its height
     * takes this one and gives the rest to words.
     */
    public static int fittingHeight(int width)
    {
        var spread = spread(TALL);
        return Math.round(width * spread[1] / spread[0] * FIT_ROOM);
    }

    /** How far across and down the stage and those on it spread, seen from this camera, in blocks. */
    private static float[] spread(SceneView view)
    {
        var matrix = view.matrix();
        float left = Float.MAX_VALUE, right = -Float.MAX_VALUE, top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++)
        {
            var at = matrix.transformPosition(new Vector3f((corner & 1) * 9, (corner & 2) == 0 ? -1 : 2.4F, (corner & 4) == 0 ? 0 : 5));
            left = Math.min(left, at.x);
            right = Math.max(right, at.x);
            top = Math.min(top, at.y);
            bottom = Math.max(bottom, at.y);
        }
        return new float[] { right - left, bottom - top };
    }

    /**
     * The film of a rune on its carrier, or of the stage waiting when the rune does not read yet.
     *
     * @param stack the item on the table, which the player stand-in holds or wears
     */
    public static Scene scene(Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid)
    {
        return scene(rune, carrier, stack, inVoid, null);
    }

    /**
     * @param litany the litany the rune answers as for the one looking, known to them, which the film then plays in place of what its glyphs would do; null
     *               for a rune that answers as its glyphs, a litany not yet known included, since a staff casts those as their glyphs
     */
    public static Scene scene(Rune rune, RuneCarrier carrier, ItemStack stack, boolean inVoid, @Nullable Identifier litany)
    {
        var builder = Scene.builder(Identifier.fromNamespaceAndPath(MODID, "foresight"))
                .floor(0, 0, 9, 5, -1, Blocks.POLISHED_DEEPSLATE.defaultBlockState())
                .step("foresee", FILM_TICKS, VIEW, new Vec3(4.5, 1, 2.5));

        boolean laid = carrier.laid();
        // Only a rune laid in the world may name a target; on anything else a target leaves it silent, as the foretelling has it
        var cast = laid ? RuneEffects.resolveLaid(rune, carrier) : RuneEffects.resolve(rune, carrier);
        var element = rune.single(GlyphRole.ELEMENT).orElse(null);
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(carrier.defaultTrigger());

        var figures = new ArrayList<Figure>();
        Figure user = null;
        if (!laid)
        {
            user = new Figure(EntityTypes.PLAYER, USER, USER.add(1, 0, 0), true, true);
            dress(user, carrier, stack);
            figures.add(user);
        }
        var ally = new Figure(EntityTypes.WOLF, ALLY, ALLY.add(1, 0, 0), false, true);
        figures.add(ally);

        if (laid && element != null)
            builder.spell(0, new Moment(0, FILM_TICKS), Shape.SEAL, SEAL.add(0, 0.01, 0), new Vec3(0, 1, 0), 0, RuneCasting.rgb(element),
                    RuneCasting.character(element));

        if (cast == null || litany != null && Litanies.isGraven(litany))
        {
            // Not a rune yet, or a graven litany, which never answers its trigger: the stage waits, with nothing to wake
            figures.add(new Figure(EntityTypes.ZOMBIE, new Vec3(6, 0, 2.5), USER, false, false));
            return finish(builder, figures);
        }

        var tempering = RuneTempering.of(cast, inVoid);
        var reach = RuneOutcome.reach(cast, tempering);
        boolean targetsWorld = !rune.of(GlyphRole.TARGET).isEmpty();
        // A rune on the world reaches no creature: only what wakes it stands on the stage
        var foes = targetsWorld ? wakers(trigger, figures) : foes(cast, reach, carrier, figures);

        int wakes = WAKES;
        Vec3 source = wake(carrier, trigger, user, foes, figures, wakes);
        if (!targetsWorld && foes.isEmpty())
            foes.add(foe(spreadCenter(laid), figures));
        if (reach.waits() > 0)
        {
            builder.spell(wakes, new Moment(0, wakes + reach.waits()), Shape.MARK, source, Vec3.ZERO, 0, RuneCasting.rgb(cast.element()),
                    RuneCasting.character(cast.element()));
            wakes += reach.waits();
        }

        if (litany != null && litany(builder, litany, source, wakes, figures, foes))
            return finish(builder, figures);
        if (targetsWorld)
            worldTarget(builder, cast, source, wakes, rune.single(GlyphRole.TARGET).orElse(null) == Glyph.BLOCK);
        else
            form(builder, cast, tempering, reach, source, wakes, figures, foes, user, spreadCenter(laid));
        return finish(builder, figures);
    }

    // Litanies, each played as its own cast plays it in the world, drawn in where the stage is too small

    private static final int    KLEIN_RGB      = 0xFFF1C8;
    private static final double KLEIN_SPEED    = 2.6;
    private static final int    DRAGOON_CHARGE = 14;
    private static final int    DRAGOON_FIRE   = 30;
    private static final int    DRAGOON_HITS   = 3;
    private static final float  BILE_RADIUS    = 2.2F;
    private static final int    BILE_LASTS     = 50;
    private static final int    FLAME_STEP     = 3;

    /**
     * The film of a known litany, in place of its glyphs': false for one the film doesn't know how to play, which then shows as its glyphs.
     */
    private static boolean litany(Scene.Builder builder, Identifier litany, Vec3 source, int at, List<Figure> figures, List<Figure> foes)
    {
        switch (litany.getPath())
        {
            // A star grows on the staff, flies to where its caster looks and bursts, burning all around, allies too
            case "klein_star" ->
            {
                int glyph = RuneCasting.character(Glyph.CONTRAVOID);
                var center = spreadCenter().add(0, 0.6, 0);
                int arrives = at + Math.max(3, (int) Math.ceil(source.distanceTo(center) / KLEIN_SPEED));
                builder.bolt(at, arrives - at, source, center, KLEIN_RGB, glyph);
                builder.spell(arrives, new Moment(0, arrives + BURST_TICKS), Shape.BURST, spreadCenter(), Vec3.ZERO, STAGE_REACH, KLEIN_RGB, glyph);
                for (var figure : inside(figures, spreadCenter(), STAGE_REACH))
                {
                    figure.bouts.add(Bout.hurt(new Moment(0, arrives)));
                    figure.wear(arrives, MENDS_TICKS * 2, Look.RADIANT);
                }
            }
            // Green fire leaps from the first foe looked at to every other within its long leap, and clings to each
            case "funerary_flame" ->
            {
                int glyph = RuneCasting.character(Glyph.FIERY);
                var from = source;
                int when = at;
                for (var foe : foes)
                {
                    builder.spell(when, new Moment(0, when + LINE_TICKS), Shape.LINE, from, foe.chest(), 0, FuneraryFlameLitany.GREEN, glyph);
                    builder.spell(when + 1, new Moment(0, Math.min(FILM_TICKS, when + 1 + MARK_TICKS)), Shape.MARK, foe.head(), Vec3.ZERO, 0,
                            FuneraryFlameLitany.GREEN, glyph);
                    foe.bouts.add(Bout.hurt(new Moment(0, when + 1)));
                    foe.wear(when + 1, FuneraryFlameLitany.BURN_TICKS, Look.BURNING);
                    from = foe.chest();
                    when += FLAME_STEP;
                }
            }
            // Bile runs out to where its caster looks and spreads in a pool that wounds all standing in it, feeding its caster
            case "bile" ->
            {
                int glyph = RuneCasting.character(Glyph.SUFFERING);
                var center = spreadCenter();
                builder.spell(at, new Moment(0, at + LINE_TICKS), Shape.LINE, source, center, 0, BileLitany.BILE_RGB, glyph);
                int pours = at + 3;
                builder.spell(pours, new Moment(0, Math.min(FILM_TICKS, pours + BILE_LASTS)), Shape.WARD, center, Vec3.ZERO, BILE_RADIUS, BileLitany.BILE_RGB,
                        glyph);
                var user = figures.stream().filter(figure -> figure.user).findFirst().orElse(null);
                for (var figure : inside(figures, center, BILE_RADIUS))
                {
                    if (figure.user)
                        continue;
                    figure.bouts.add(Bout.hurt(new Moment(0, pours + 4)));
                    figure.wear(pours + 4, BILE_LASTS, Look.BLEEDING);
                    if (user != null)
                        user.wear(pours + 6, MENDS_TICKS, Look.MENDED);
                }
            }
            // The Dragoon's void fire charges on the staff's head, then holds on the line looked along, burning all it crosses
            case "dragoon_beam" ->
            {
                int glyph = RuneCasting.character(Glyph.FIERY);
                builder.spell(at, new Moment(0, at + DRAGOON_CHARGE), Shape.MARK, source, Vec3.ZERO, 0, DragoonBeamLitany.VOID_FIRE, glyph);
                int fires = at + DRAGOON_CHARGE;
                var end = new Vec3(8.5, source.y, source.z);
                for (int burst = 0; burst < DRAGOON_HITS; burst++)
                {
                    int from = fires + burst * DRAGOON_FIRE / DRAGOON_HITS;
                    builder.spell(from, new Moment(0, Math.min(FILM_TICKS, from + DRAGOON_FIRE / DRAGOON_HITS + 2)), Shape.LINE, source, end, 0,
                            DragoonBeamLitany.VOID_FIRE, glyph);
                }
                for (var foe : foes)
                {
                    if (Math.abs(foe.at.z - source.z) >= 0.6)
                        continue;
                    for (int hit = 0; hit < DRAGOON_HITS; hit++)
                        foe.bouts.add(Bout.hurt(new Moment(0, fires + 2 + hit * DRAGOON_FIRE / DRAGOON_HITS)));
                    foe.wear(fires + 2, DragoonBeamLitany.BURN_SECONDS * 20 + DRAGOON_FIRE, Look.BURNING);
                }
            }
            default ->
            {
                return false;
            }
        }
        return true;
    }

    private static Scene finish(Scene.Builder builder, List<Figure> figures)
    {
        for (var figure : figures)
            builder.creature(new Moment(0, 0), figure.type, figure.start, figure.legs, figure.faces, figure.blows, figure.falls, figure.gear, figure.bouts);
        return builder.build();
    }

    /**
     * The stand-in holds or wears the item on the table, or what a bare slate would be set in.
     */
    private static void dress(Figure user, RuneCarrier carrier, ItemStack stack)
    {
        boolean bare = RuneHolders.carrierOf(stack) == null;
        switch (carrier.kind())
        {
            // The staff is registered with the game's content, which a film worked out apart from it does without: the hand is then empty
            case STAFF -> user.gear.put(EquipmentSlot.MAINHAND, !bare ? stack.copy() : RuneContent.RUNE_STAFF == null ? ItemStack.EMPTY
                    : new ItemStack(RuneContent.RUNE_STAFF));
            case WEAPON -> user.gear.put(EquipmentSlot.MAINHAND, bare ? new ItemStack(Items.IRON_SWORD) : stack.copy());
            case ARMOR ->
            {
                var equippable = bare ? null : stack.get(DataComponents.EQUIPPABLE);
                if (equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR)
                    user.gear.put(equippable.slot(), stack.copy());
                else
                    user.gear.put(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            }
            // An addon's carrier is held, as far as the film can tell
            case null ->
            {
                if (!bare)
                    user.gear.put(EquipmentSlot.MAINHAND, stack.copy());
            }
            default ->
            {
            }
        }
    }

    /**
     * Who stands against the player, placed where the form reaches them: one close for a touch, a line for a beam, a scatter for a chain, a knot round the
     * point a burst or a ward opens on.
     */
    private static List<Figure> foes(RuneEffects.Cast cast, RuneOutcome.Reach reach, RuneCarrier carrier, List<Figure> figures)
    {
        var places = switch (cast.form().delivery())
        {
            case TOUCH -> List.of(carrier.laid() ? new Vec3(5.6, 0, 2.5) : NEAR);
            case BEAM -> List.of(new Vec3(4.6, 0, 2.5), new Vec3(6.8, 0, 2.5), new Vec3(6.6, 0, 4.4));
            case CHAIN -> List.of(new Vec3(4.6, 0, 2.5), new Vec3(6.4, 0, 1.0), new Vec3(8.2, 0, 2.6), new Vec3(6.6, 0, 4.4));
            case BURST, GULLET, WARD ->
            {
                var center = spreadCenter(carrier.laid());
                double radius = shownRadius(reach);
                yield List.of(center.add(-radius * 0.4, 0, -radius * 0.45), center.add(radius * 0.5, 0, 0.1), center.add(-radius * 0.1, 0, radius * 0.55),
                        new Vec3(8.8, 0, 0.6));
            }
            default -> List.of(new Vec3(6.2, 0, 2.5), new Vec3(7.6, 0, 4.2));
        };
        var foes = new ArrayList<Figure>();
        for (var place : places)
            foes.add(foe(place, figures));
        return foes;
    }

    /**
     * Who wakes a rune that acts on the world: a creature only for a trigger that needs one, stood clear of the stone.
     */
    private static List<Figure> wakers(@Nullable Glyph trigger, List<Figure> figures)
    {
        var wakers = new ArrayList<Figure>();
        if (trigger == Glyph.TREAD || trigger == Glyph.APPROACH || trigger == Glyph.GAZE || trigger == Glyph.HARM || trigger == Glyph.STRIKE
                || trigger == Glyph.KILL || trigger == Glyph.GLUT)
            wakers.add(foe(WAKER, figures));
        return wakers;
    }

    /** Where a staff's Burst, Gullet or Ward opens, ahead of its user. */
    private static Vec3 spreadCenter()
    {
        return new Vec3(6.2, 0, 2.5);
    }

    /** Where a spread opens: around the seal for a rune laid in the world, as FaceRunes opens it at the face, else ahead of the user. */
    private static Vec3 spreadCenter(boolean laid)
    {
        return laid ? SEAL : spreadCenter();
    }

    private static double shownRadius(RuneOutcome.Reach reach)
    {
        return Math.min(STAGE_REACH, Math.max(0.8, reach.radius()));
    }

    /**
     * What wakes the rune, played out up to the moment it acts, and where it leaves from.
     */
    private static Vec3 wake(RuneCarrier carrier, @Nullable Glyph trigger, @Nullable Figure user, List<Figure> foes, List<Figure> figures, int at)
    {
        var first = foes.isEmpty() ? null : foes.getFirst();
        if (user == null)
        {
            if (first == null)
                return SEAL.add(0, 0.3, 0);
            // Something comes upon the face: onto it to tread it, near it to be seen or come close
            if (trigger == Glyph.TREAD || trigger == Glyph.APPROACH || trigger == Glyph.GAZE)
            {
                var stop = trigger == Glyph.TREAD ? SEAL : first.start;
                first.start = first.start.add(2.5, 0, 0);
                first.at = first.start;
                first.walk(2, stop, at - 2);
            }
            else if (trigger == Glyph.HARM)
                first.bouts.add(Bout.hurt(new Moment(0, at)));
            return SEAL.add(0, 0.3, 0);
        }

        if (first != null && (trigger == Glyph.STRIKE || trigger == Glyph.KILL || trigger == Glyph.GLUT))
        {
            first.start = NEAR;
            first.at = NEAR;
            user.blows.add(new Moment(0, at));
            first.bouts.add(Bout.hurt(new Moment(0, at)));
            if (trigger == Glyph.STRIKE)
                return user.chest().add(0.4, 0, 0);
            // What dies wakes the rune, which leaves from it for the next
            first.falls = new Moment(0, at);
            foes.removeFirst();
            return first.chest();
        }
        if (trigger == Glyph.WOUND || trigger == Glyph.BRINK || trigger == Glyph.HEARTBREAK)
        {
            var biter = new Figure(EntityTypes.ZOMBIE, NEAR.add(0.1, 0, 0.9), USER, false, false);
            biter.blows.add(new Moment(0, at));
            figures.add(biter);
            user.bouts.add(Bout.hurt(new Moment(0, at)));
            return user.chest();
        }
        if (trigger == Glyph.FALL)
        {
            user.start = USER.add(0, 3.2, 0);
            user.at = user.start;
            user.walk(at - 6, USER, 6);
            return USER.add(0, 0.2, 0);
        }
        // A cast: what the staff or the frame lets out leaves from the hand
        user.blows.add(new Moment(0, at));
        return user.chest().add(0.5, 0.1, 0);
    }

    private static Figure foe(Vec3 at, List<Figure> figures)
    {
        var foe = new Figure(EntityTypes.ZOMBIE, at, USER, false, false);
        figures.add(foe);
        return foe;
    }

    /**
     * The block a rune on the world reaches, as {@code WorldVerbs} acts on it: Fiery melts ice into water, or Scoured puts a fire out; Stillness freezes water
     * into ice and, beside it, lava into obsidian; Contravoid breaks stone, though not Scoured; Offering plants a crop on open ground and grows it with bone meal. Suffering and
     * Void only carry blocks along a complex's edges, and the rest do nothing to a block alone, so their stone is only marked.
     */
    static void acted(Scene.Builder builder, Glyph element, boolean scoured, BlockPos pos, int arrives)
    {
        switch (element.kind())
        {
            case FIERY ->
            {
                builder.place(0, pos, scoured ? Blocks.FIRE.defaultBlockState() : Blocks.ICE.defaultBlockState());
                if (scoured)
                    builder.clear(arrives, pos);
                else
                    builder.place(arrives, pos, IceBlock.meltsInto());
            }
            case STILLNESS ->
            {
                builder.place(0, pos, Blocks.WATER.defaultBlockState());
                builder.place(arrives, pos, Blocks.ICE.defaultBlockState());
                // Lava beside it turns to obsidian, on the side away from the waker's way to the seal
                var lava = pos.north();
                builder.place(0, lava, Blocks.LAVA.defaultBlockState());
                builder.place(arrives, lava, Blocks.OBSIDIAN.defaultBlockState());
                builder.highlight(arrives, new Moment(0, FILM_TICKS), lava);
            }
            case CONTRAVOID ->
            {
                builder.place(0, pos, Blocks.STONE.defaultBlockState());
                if (!scoured)
                    builder.clear(arrives, pos);
            }
            case OFFERING ->
            {
                // Planted from what its container holds on the open ground, then grown with the container's bone meal on its next act
                builder.place(arrives, pos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CROP_SOWN));
                builder.place(Math.min(FILM_TICKS - 1, arrives + REGROW_TICKS), pos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CROP_GROWN));
            }
            case null, default -> builder.place(0, pos, Blocks.STONE.defaultBlockState());
        }
    }

    /**
     * A rune that names a block or an item acts on the world, not on creatures: its form reaches the block ahead, which takes its mark and,
     * for a rune on blocks, what its element does to it.
     */
    private static void worldTarget(Scene.Builder builder, RuneEffects.Cast cast, Vec3 source, int at, boolean blocks)
    {
        var pos = new BlockPos(6, 0, 2);
        var face = Vec3.atBottomCenterOf(pos).add(-0.51, 0.5, 0);
        int rgb = RuneCasting.rgb(cast.element());
        int glyph = RuneCasting.character(cast.element());
        int arrives = at;
        if (cast.flies())
        {
            arrives = at + travel(source, face);
            builder.bolt(at, arrives - at, source, face, rgb, glyph);
        }
        else if (cast.form().delivery() != FormDelivery.TOUCH)
            builder.spell(at, new Moment(0, at + LINE_TICKS), Shape.LINE, source, face, 0, rgb, glyph);
        // A rune on items gathers them from before it; there is no block to change, so the stone only takes its mark
        if (blocks)
            acted(builder, cast.element(), cast.tempered(Glyph.SCOURED), pos, arrives);
        else
            builder.place(0, pos, Blocks.STONE.defaultBlockState());
        builder.highlight(arrives, new Moment(0, FILM_TICKS), pos);
        builder.spell(arrives, new Moment(0, arrives + MARK_TICKS * 2), Shape.SEAL, face, new Vec3(-1, 0, 0), 0, rgb, glyph);
    }

    /**
     * The form carrying the rune out from where it woke, and what it leaves on each it reaches.
     */
    /**
     * @param center where a Burst, Gullet or Ward opens
     */
    private static void form(Scene.Builder builder, RuneEffects.Cast cast, RuneTempering tempering, RuneOutcome.Reach reach, Vec3 source, int at,
                             List<Figure> figures, List<Figure> foes, @Nullable Figure user, Vec3 center)
    {
        int rgb = RuneCasting.rgb(cast.element());
        int glyph = RuneCasting.character(cast.element());
        boolean clear = cast.tempered(Glyph.CLEAR);
        // What gives or spares is aimed at an ally, what harms at the foes; whatever reaches the others shows on them too
        boolean helps = cast.gives() || !tempering.harms();
        var ally = figures.stream().filter(figure -> figure.ally && !figure.user).findFirst().orElseThrow();
        var targets = new ArrayList<Figure>();
        if (helps && RuneEffects.reaches(cast, clear, false, true))
            targets.add(ally);
        for (var foe : foes)
            if (RuneEffects.reaches(cast, clear, false, false))
                targets.add(foe);

        switch (cast.form().delivery())
        {
            case TOUCH ->
            {
                if (targets.isEmpty())
                    return;
                var target = targets.getFirst();
                land(builder, cast, tempering, source, target, at, 0, user);
            }
            case BOLT ->
            {
                var target = targets.isEmpty() ? null : targets.getFirst();
                var to = target == null ? source.add(6, 0, 0) : target.chest();
                int arrives = at + travel(source, to);
                builder.bolt(at, arrives - at, source, to, rgb, glyph);
                if (target == null)
                    return;
                if (cast.element() == Glyph.VOID && tempering.harms())
                {
                    builder.spell(arrives, new Moment(0, Math.min(FILM_TICKS, arrives + 40)), Shape.HOLE, target.at, Vec3.ZERO,
                            (float) Math.max(0.8, Math.min(STAGE_REACH, reach.radius())), rgb, glyph);
                    for (var other : targets)
                        pull(other, target.at, arrives);
                }
                land(builder, cast, tempering, source, target, arrives, 0, user);
            }
            case BEAM ->
            {
                if (helps && targets.contains(ally))
                {
                    builder.spell(at, new Moment(0, at + LINE_TICKS), Shape.LINE, source, ally.chest(), 0, rgb, glyph);
                    land(builder, cast, tempering, source, ally, at + 2, 0, user);
                    // An Offering Beam stays as a tether on what it gave to, giving again each pulse while it stays in reach
                    if (cast.element() == Glyph.OFFERING)
                    {
                        int ends = Math.min(FILM_TICKS, at + 2 + tempering.ticks(RuneBalance.TETHER_TICKS));
                        for (int pulse = at + 2 + RuneBalance.TETHER_PULSE_TICKS; pulse < ends; pulse += RuneBalance.TETHER_PULSE_TICKS)
                        {
                            builder.spell(pulse, new Moment(0, Math.min(FILM_TICKS, pulse + LINE_TICKS)), Shape.LINE, source, ally.chest(), 0, rgb, glyph);
                            ally.wear(pulse, MENDS_TICKS, Look.MENDED);
                        }
                    }
                    return;
                }
                var end = source.add(Math.min(8.5 - source.x, Math.max(STAGE_REACH, reach.reach())), 0, 0);
                builder.spell(at, new Moment(0, at + LINE_TICKS), Shape.LINE, source, end, 0, rgb, glyph);
                for (var target : targets)
                {
                    if (Math.abs(target.at.z - source.z) < 0.6 && target.at.x <= end.x)
                        land(builder, cast, tempering, source, target, at + 2, 0, user);
                }
            }
            case CHAIN ->
            {
                var from = source;
                int when = at;
                int links = Math.min(reach.links(), targets.size());
                for (int link = 0; link < links; link++)
                {
                    var target = targets.get(link);
                    builder.spell(when, new Moment(0, when + LINE_TICKS), Shape.LINE, from, target.chest(), 0, rgb, glyph);
                    land(builder, cast, tempering, from, target, when + 1, link, user);
                    from = target.chest();
                    when += CHAIN_STEP;
                }
                // A Void Chain draws its links together toward where they stood in the middle, once all are struck
                if (cast.element() == Glyph.VOID && tempering.harms() && links > 1)
                {
                    var middle = Vec3.ZERO;
                    for (int link = 0; link < links; link++)
                        middle = middle.add(targets.get(link).at);
                    middle = middle.scale(1D / links);
                    for (int link = 0; link < links; link++)
                        pull(targets.get(link), middle, when - CHAIN_STEP + 2);
                }
            }
            case BURST, GULLET ->
            {
                double radius = shownRadius(reach);
                // A Void one opens a hole, Scoured too: that one pulls no one and only cleanses those around it as it pulses
                boolean hole = cast.element() == Glyph.VOID;
                // A harmful Gullet drags what it doesn't give to into its throat before its element lands
                boolean throat = cast.form().delivery() == FormDelivery.GULLET && tempering.harms() && !cast.gives();
                builder.spell(at, new Moment(0, hole ? Math.min(FILM_TICKS, at + reach.lasts()) : at + BURST_TICKS), hole ? Shape.HOLE : Shape.BURST, center,
                        Vec3.ZERO, (float) radius, rgb, glyph);
                for (var target : inside(targets, center, radius))
                {
                    if (hole && tempering.harms())
                        pull(target, center, at);
                    else if (hole)
                        spread(builder, RuneOutcome.spread(cast.element(), cast.form(), tempering, false), cast, tempering, target, center, at + 10, user);
                    else
                    {
                        if (throat)
                            pull(target, center, at);
                        spread(builder, RuneOutcome.spread(cast.element(), cast.form(), tempering, cast.form().delivery() == FormDelivery.GULLET), cast, tempering, target, center, at + 2,
                                user);
                    }
                }
            }
            case WARD ->
            {
                double radius = shownRadius(reach);
                builder.spell(at, new Moment(0, Math.min(FILM_TICKS, at + Math.max(40, reach.lasts()))), Shape.WARD, center, Vec3.ZERO, (float) radius, rgb,
                        glyph);
                for (var target : inside(targets, center, radius))
                    spread(builder, RuneOutcome.pulse(cast.element(), cast.form(), tempering), cast, tempering, target, center, at + 10, user);
                if (helps && targets.contains(ally))
                {
                    // A shrine or a sanctuary: the wolf comes in to it
                    ally.walk(at, center.add(-0.8, 0, 0.2), 16);
                    spread(builder, RuneOutcome.pulse(cast.element(), cast.form(), tempering), cast, tempering, ally, center, at + 18, user);
                }
            }
            default ->
            {
            }
        }
    }

    private static List<Figure> inside(List<Figure> targets, Vec3 center, double radius)
    {
        return targets.stream().filter(figure -> Math.hypot(figure.at.x - center.x, figure.at.z - center.z) <= radius + 0.05).toList();
    }

    private static int travel(Vec3 from, Vec3 to)
    {
        return Math.max(3, (int) Math.ceil(from.distanceTo(to) / BOLT_SPEED));
    }

    private static void pull(Figure figure, Vec3 center, int at)
    {
        var to = figure.at.lerp(center, 0.6);
        figure.walk(at, new Vec3(to.x, 0, to.z), 10);
    }

    private static void land(Scene.Builder builder, RuneEffects.Cast cast, RuneTempering tempering, Vec3 from, Figure target, int at, int link,
                             @Nullable Figure user)
    {
        var effects = RuneOutcome.landing(cast.element(), cast.form(), tempering, RuneColour.PLAIN, link);
        apply(builder, effects, cast, tempering, from, target, at, user);
    }

    private static void spread(Scene.Builder builder, List<RuneOutcome.Effect> effects, RuneEffects.Cast cast, RuneTempering tempering, Figure target,
                               Vec3 center, int at, @Nullable Figure user)
    {
        apply(builder, effects, cast, tempering, center, target, at, user);
    }

    /**
     * Each effect as it shows on the creature it lands on, and on the user for what comes back to them.
     */
    static void apply(Scene.Builder builder, List<RuneOutcome.Effect> effects, RuneEffects.Cast cast, RuneTempering tempering, Vec3 from, Figure target, int at,
                      @Nullable Figure user)
    {
        if (at >= FILM_TICKS)
            return;
        int rgb = RuneCasting.rgb(cast.element());
        builder.spell(at, new Moment(0, Math.min(FILM_TICKS, at + MARK_TICKS)), Shape.MARK, target.head(), Vec3.ZERO, 0, rgb,
                RuneCasting.character(cast.element()));
        for (var effect : effects)
        {
            switch (RuneOutcome.shown(effect, RuneColour.PLAIN, tempering))
            {
                case RuneOutcome.Hurt hurt ->
                {
                    target.bouts.add(Bout.hurt(new Moment(0, at)));
                    if (hurt.then() != RuneOutcome.Then.NOTHING && user != null)
                        user.wear(at + 2, MENDS_TICKS, Look.MENDED);
                }
                case RuneOutcome.Ignite ignite -> target.wear(at, Math.round(ignite.seconds() * 20), Look.BURNING);
                case RuneOutcome.Afflict afflict ->
                {
                    var look = look(afflict.status());
                    if (look != null && afflict.who() == RuneOutcome.Who.ANY)
                        target.wear(at, afflict.ticks(), look);
                }
                case RuneOutcome.Hold hold ->
                {
                    var look = look(hold.status());
                    if (look != null)
                        target.wear(at, hold.ticks(), look);
                }
                case RuneOutcome.Fold fold -> target.wear(at, fold.ticks(), Look.FOLDED);
                case RuneOutcome.Heal ignored -> target.wear(at, MENDS_TICKS, Look.MENDED);
                case RuneOutcome.Bless ignored -> target.wear(at, MENDS_TICKS, Look.MENDED);
                case RuneOutcome.PourBack ignored ->
                {
                    if (user != null)
                        user.wear(at + 2, MENDS_TICKS, Look.MENDED);
                }
                case RuneOutcome.Push push ->
                {
                    var away = target.at.subtract(from.x, target.at.y, from.z);
                    if (away.lengthSqr() > 1.0E-4)
                    {
                        var pushed = target.at.add(away.normalize().scale(Math.min(PUSH_MOST, PUSH_LEAST + push.strength())));
                        target.walk(at, new Vec3(Math.min(9, Math.max(0, pushed.x)), 0, Math.min(5, Math.max(0, pushed.z))), 6);
                    }
                }
                case RuneOutcome.FoldAround ignored ->
                {
                }
                // The chain draws its links together once all are struck
                case RuneOutcome.Gather ignored ->
                {
                }
                case RuneOutcome.Strip ignored ->
                {
                }
                case RuneOutcome.Cleanse ignored ->
                {
                }
                // An addon's effect has no look in a scene of its own
                case RuneOutcome.Custom ignored ->
                {
                }
            }
        }
    }

    static @Nullable Look look(RuneOutcome.Status status)
    {
        return switch (status)
        {
            case BLEEDING -> Look.BLEEDING;
            case STILLED, SLOWNESS -> Look.STILLED;
            case PINNED -> Look.PINNED;
            case RADIANT -> Look.RADIANT;
            case ABSORPTION, REGENERATION, SPEED, HASTE -> Look.MENDED;
            case HUNGER -> null;
        };
    }
}
