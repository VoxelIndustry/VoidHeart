package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryMotion;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.rune.complex.GravingSpread;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.underway.KeyDefence;
import net.voxelindustry.voidheart.common.content.underway.KeyMotion;
import net.voxelindustry.voidheart.common.energy.pearl.HangingPearlTile;
import net.voxelindustry.voidheart.common.energy.pearl.PearlTremor;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstranceWithering;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything a scene shows at one tick.
 *
 * @param reaches  how far things reach, drawn on the ground
 * @param links    lines between two points, with what runs along them
 * @param outlines boxes drawn by their edges
 * @param labels   words pinned to points of the scene, drawn over the stage
 * @param clicks   right clicks landing just now
 * @param actors   what its own renderer draws
 * @param keys     Underway keys at work
 * @param creatures creatures of the game, drawn by their own renderers
 * @param spells   runes at work, drawn in glyphs of the script
 * @param particles every particle alive just now
 * @param complexes rune complexes lying on the scene's faces, or shown by a tablet
 * @param seeThroughs points the blocks before them fade to show
 * @param pearls   Collapsing Rubrum Pearls on their chains
 * @param cradles  Crystal Cradles with what grows in them
 * @param lenses   pearls pressing essence onto a vessel
 * @param strikes  heads of an Armed glebe striking
 * @param thickets briars a root head threw up
 * @param pots     potted cuttings
 * @param nurseries nurseries with what hangs in their mouths
 * @param conquest tables, portals, lines and perches of conquest
 * @param beam     how formed the beam is, 0 when there is none to draw
 * @param forming  whether the beam is coming or going, which it draws differently
 * @param warm     ticks since the altar's void began warming, 0 when it does not show
 * @param cool     ticks left of the void's shrinking, 0 unless it is shrinking
 * @param rings    the armillary's rings, null when the scene has none
 */
public record SceneFrame(List<ShownBlock> blocks, List<ShownBlock> ghosts, List<Lit> highlights, List<ShownItem> items,
                         List<ShownReach> reaches, List<ShownLink> links, List<ShownOutline> outlines, List<ShownLabel> labels, List<ShownClick> clicks, List<ShownActor> actors,
                         List<ShownKey> keys, List<ShownCreature> creatures, List<ShownSpell> spells, List<ShownParticle> particles,
                         List<ShownComplex> complexes, List<ShownSeeThrough> seeThroughs, List<ShownPearl> pearls, List<ShownCradle> cradles, List<Scene.Lens> lenses,
                         List<ShownStrike> strikes, List<ShownThicket> thickets, List<Scene.Pot> pots, List<ShownNursery> nurseries, List<ShownFlower> flowers, List<ShownConquest> conquest, float beam, boolean forming, int warm, int cool, @Nullable ShownRings rings)
{
    private static final float APPEAR_TICKS    = 10;
    private static final float GHOST_FADE      = 12;
    private static final float FLASH_TICKS     = 24;
    private static final float BEAM_TICKS      = 45;
    private static final int   COOL_TICKS      = 60;
    private static final float REACH_TICKS     = 24;
    private static final float LINK_TICKS      = 14;
    private static final float FADE_TICKS      = 8;
    private static final float CLICK_TICKS     = 22;
    private static final float PORTAL_OPEN_TICKS  = 45;
    private static final float PORTAL_CLOSE_TICKS = 30;
    public static final int    DEATH_TICKS       = 20;
    // Long enough for the slowest wind-up, a Centurion's sweep
    private static final float STRIKE_LEAD       = 16;
    private static final float STRIKE_FOLLOW     = 8;
    private static final float SETTLE_TICKS      = 6;
    // As LivingEntity's walk animation: its speed is four times the blocks walked in a tick, at most 1
    private static final float WALK_SPEED_SCALE  = 4;
    // How long a ward or a hole takes to open, as RuneWard's glyphs first reach its edge
    private static final float FIELD_OPEN_TICKS  = 10;
    // A line's glyphs light from its start to its end in this long, as a beam's leap does
    private static final float LINE_RUN_TICKS    = 3;
    // As ComplexRender's ghost: mostly there, wavering a little
    private static final float GHOST_COMPLEX_ALPHA = 0.85F;
    private static final float GHOST_WAVER         = 0.2F;
    private static final float GHOST_WAVER_SPEED   = 0.25F;
    // Longer than a message takes along the longest edge of a scene, and its glyphs' light after
    private static final float FIRING_SHOWN_TICKS  = 100;
    // A scene's pearls fall into step with their choir faster than the minute the game takes, since it shows hours in seconds
    private static final float CHOIR_SYNC_TICKS    = 40;
    // Longer than any strike of a glebe's head takes to land and wilt, which its renderer ends itself
    private static final float STRIKE_SHOWN_TICKS  = 40;
    // As a cradle's pool eases toward its supply
    private static final float POOL_TICKS          = 20;

    /** A nursery at this tick, which tells what it was at any tick before too, since what a mouth shows follows on from what it showed. */
    public record ShownNursery(Scene.Nursery nursery, SceneTimeline timeline, float ticks)
    {
        public int from()
        {
            return nursery.from().resolve(timeline);
        }

        /** What hangs in its mouth, or null for nothing. */
        public @Nullable StarLook look(float at)
        {
            if (at < nursery.seeded().resolve(timeline))
                return null;
            boolean lit = at >= nursery.lights().resolve(timeline);
            List<StarLook.Stain> stains = List.of();
            for (var stained : nursery.stains())
            {
                if (at >= stained.at().resolve(timeline))
                    stains = stained.stains();
            }
            return new StarLook(lit, lit ? 1 : level(nursery.kindled(), at), level(nursery.heat(), at), level(nursery.weight(), at), level(nursery.voice(), at), 0,
                    1, level(nursery.trembles(), at), stains);
        }

        private float level(List<Scene.Change> changes, float at)
        {
            return SceneFrame.level(changes, timeline, at);
        }

        public boolean beams(float at)
        {
            return nursery.beams().stream().anyMatch(beam -> lasts(beam.from(), beam.to(), at));
        }

        public EssenceType pouring(int corner, float at)
        {
            var feed = feed(corner, at);
            return feed == null ? EssenceRegistry.EMPTY : feed.essence();
        }

        public int width(int corner, float at)
        {
            var feed = feed(corner, at);
            return feed == null ? 0 : feed.width();
        }

        /** Ticks since it last flared, negative for never. */
        public float sinceFlare()
        {
            float since = -1;
            for (var flare : nursery.flares())
            {
                if (ticks >= flare.resolve(timeline))
                    since = ticks - flare.resolve(timeline);
            }
            return since;
        }

        private Scene.@Nullable Feed feed(int corner, float at)
        {
            for (var feed : nursery.feeds())
            {
                if (feed.corner() == corner && lasts(feed.from(), feed.to(), at))
                    return feed;
            }
            return null;
        }

        private boolean lasts(Scene.Moment from, Scene.Moment to, float at)
        {
            return at >= from.resolve(timeline) && at < to.resolve(timeline);
        }
    }

    /**
     * A Monstrance as its renderer needs it.
     *
     * @param grafted whether a graft is on its stem, and {@code struck} for how many ticks that has been struck, or below 0
     * @param spun    for how long its rings have turned, which they do ever slower as they knit
     * @param withers for how long it has withered, in ticks, or below 0
     */
    public record ShownFlower(Scene.Flower flower, float age, boolean grafted, float struck, float dull, float open, float knit, float fed, float spun, float withers)
    {
    }

    /** Something of conquest at this tick, which tells what it was at any tick before too, as much of it follows on from that. */
    public record ShownConquest(ConquestCue cue, SceneTimeline timeline, float ticks)
    {
        /** Ticks since a moment, below 0 before it. */
        public float since(Scene.Moment moment)
        {
            return ticks - moment.resolve(timeline);
        }

        public float level(List<Scene.Change> changes)
        {
            return SceneFrame.level(changes, timeline, ticks);
        }

        public @Nullable ShownCreature creature(Scene.Creature creature)
        {
            return SceneFrame.creature(creature, timeline, ticks);
        }

        /** How visible something is between two moments, fading in and out over some ticks. */
        public float between(Scene.Moment from, Scene.Moment to, float over)
        {
            return Math.clamp(Math.min(since(from), -since(to)) / over, 0, 1);
        }
    }

    /** A Changeling's strain at a moment, and how long since its mood turned. */
    public record ShownWalked(ChangelingGraft graft, float ticks)
    {
    }

    /** @param age ticks since its head let go */
    public record ShownStrike(Scene.Strike strike, float age)
    {
    }

    /**
     * @param age  ticks since it rose
     * @param left ticks before it falls apart
     */
    public record ShownThicket(Scene.Thicket thicket, float age, float left)
    {
    }

    /**
     * A pearl as its renderer needs it.
     *
     * @param share     how far it has grown, from 0 to 1
     * @param choirSeed the seed of the pearl its choir keeps pace with, its own while alone
     * @param sync      how far it has fallen into step with its choir, from 0 to 1
     * @param units     superfluid wound about it, in the game's units
     * @param draw      how far its rings have unspooled into a tesseract, from 0 to 1, or negative while they aren't
     */
    public record ShownPearl(BlockPos pos, float appear, float share, boolean fed, long seed, long choirSeed, float sync, double units, float draw,
                             @Nullable Vec3 drawTo, List<ShownPour> pours)
    {
    }

    /**
     * @param shown   how far the stream has formed or faded, from 0 to 1
     * @param forming true while it pours
     */
    public record ShownPour(BlockPos cradle, float shown, boolean forming)
    {
    }

    /**
     * A cradle as its renderer needs it.
     *
     * @param held  shards' worth laid in it, grown or not
     * @param grown shards' worth grown into its bundle
     * @param pool  how full the pool of what feeds it stands, from 0 to 1
     */
    public record ShownCradle(BlockPos pos, CrystalKind kind, double held, double grown, boolean draining, CrystalCradleTile.Source source, float pool)
    {
    }

    /**
     * @param appear how far along its arrival it is, 1 when it has settled. For a ghost, how visible it is
     */
    public record ShownBlock(BlockPos pos, BlockState state, float appear)
    {
    }

    public record Lit(BlockPos pos, float strength)
    {
    }

    public record ShownItem(ItemStack stack, double x, double y, double z)
    {
    }

    /**
     * @param radius how far it has spread by now, @param full how far it will
     */
    public record ShownReach(Vec3 center, float radius, float full, float alpha, int rgb, boolean dome)
    {
    }

    /**
     * @param formation how far the rings have risen, from 0 to 1
     * @param angles    each ring's turn, in radians
     * @param warmth    how lit the inner ring is
     * @param falter    how badly the rings stutter, from 0 to 1
     * @param portal    how open the portal is, from 0 to 1
     */
    public record ShownRings(float formation, float[] angles, float warmth, float falter, float portal)
    {
    }

    /**
     * @param growth how much of the way from start to end it has reached
     * @param age    ticks since it appeared, which its pulses run on so that jumping to a step always shows the same thing
     */
    public record ShownLink(Vec3 start, Vec3 end, float growth, float alpha, float age, int rgb, Scene.Flow flow)
    {
    }

    public record ShownOutline(Vec3 min, Vec3 max, float alpha, int rgb)
    {
    }

    public record ShownLabel(Vec3 at, Component text, float alpha)
    {
    }

    /**
     * @param progress from 0 as the click lands to 1 as its mark is gone
     */
    public record ShownClick(Vec3 pos, boolean sneak, float progress)
    {
    }

    /**
     * @param appear  how far along its arrival it is, 1 when it has settled
     * @param working ticks since it began to work, negative while it only stands there
     */
    public record ShownActor(BlockPos pos, Scene.Role role, float appear, float working, @Nullable Vec3 target, int rgb, float amount)
    {
    }

    /** Turn in degrees; rise, light and flare from 0 to 1. */
    public record ShownKey(BlockPos pos, float age, float turn, float rise, float[] light, float[] flare, int keyHits)
    {
    }

    /**
     * @param strike ticks since the blow it deals landed, negative while it winds up, NaN when it deals none
     * @param dying  ticks since it fell, negative while it stands
     */
    public record ShownCreature(EntityType<?> type, Vec3 pos, float yaw, float walked, float walkSpeed, float strike, float dying, float age,
                                Map<EquipmentSlot, ItemStack> gear, List<ShownLook> looks, @Nullable AbominationDesign body, @Nullable ShownWalked strain)
    {
        public ShownCreature at(Vec3 other)
        {
            return new ShownCreature(type, other, yaw, walked, walkSpeed, strike, dying, age, gear, looks, body, strain);
        }

        public boolean wears(Scene.Look look)
        {
            return looks.stream().anyMatch(shown -> shown.look() == look);
        }
    }

    /**
     * @param strength how fully it shows, fading in as it comes and out as it goes
     * @param age      ticks since it began
     */
    public record ShownLook(Scene.Look look, float strength, float age)
    {
    }

    /**
     * @param progress how far along it is, from 0 to 1: a bolt's flight, a line's run, a burst's or a mark's burning out, a field's opening
     * @param alpha    how visible it is
     * @param age      ticks since it began, which what flickers runs on so that a held scene stays still
     */
    public record ShownSpell(Scene.Shape shape, Vec3 start, Vec3 end, float progress, float alpha, float age, float size, int rgb, int glyph)
    {
        /** Where a bolt is now. */
        public Vec3 at()
        {
            return start.lerp(end, progress);
        }
    }

    /**
     * @param amount how far the blocks before it have faded, 1 when fully
     */
    public record ShownSeeThrough(Vec3 focus, float radius, float amount)
    {
    }

    /**
     * A complex as it stands at this tick.
     *
     * @param alpha   how visible it is, a ghost's wavering as the game's does
     * @param spread  how far each rune has spread since it was laid, null once all have
     * @param firings each act still lighting it, with ticks since it began
     */
    public record ShownComplex(LaidComplex complex, float alpha, boolean ghost, float @Nullable [] spread, List<ShownFiring> firings)
    {
    }

    public record ShownFiring(int node, float age)
    {
    }

    /**
     * @param frame which of the sprite's pictures it shows: a frame of the atlas, or a slice of an item's picture, counted on past the last for what the item becomes
     * @param size  half the side of its square, in blocks
     */
    public record ShownParticle(SceneEmitter.Sprite sprite, int frame, double x, double y, double z, float size, float alpha, int rgb)
    {
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }

    /**
     * How visible something is that fades in after it comes and out before it goes, 0 outside of its time.
     */
    static float presence(float since, float left)
    {
        return since < 0 || left <= 0 ? 0 : Math.min(1, Math.min(since, left) / FADE_TICKS);
    }

    /**
     * A highlight points something out once, rising and falling a single time however long its step lasts.
     */
    static float flash(float since)
    {
        return since <= 0 || since >= FLASH_TICKS ? 0 : (float) Math.sin(since / FLASH_TICKS * Math.PI);
    }

    public static SceneFrame of(Scene scene, SceneTimeline timeline, float ticks)
    {
        var blocks = new LinkedHashMap<BlockPos, ShownBlock>();
        var ghosts = new ArrayList<ShownBlock>();
        var highlights = new ArrayList<Lit>();
        var items = new ArrayList<ShownItem>();
        var reaches = new ArrayList<ShownReach>();
        var links = new ArrayList<ShownLink>();
        var outlines = new ArrayList<ShownOutline>();
        var labels = new ArrayList<ShownLabel>();
        var clicks = new ArrayList<ShownClick>();
        var actors = new ArrayList<ShownActor>();
        var keys = new ArrayList<ShownKey>();
        var creatures = new ArrayList<ShownCreature>();
        var spells = new ArrayList<ShownSpell>();
        var particles = new ArrayList<ShownParticle>();
        var complexes = new ArrayList<ShownComplex>();
        var seeThroughs = new ArrayList<ShownSeeThrough>();
        var pearls = new ArrayList<ShownPearl>();
        var cradles = new ArrayList<ShownCradle>();
        var lenses = new ArrayList<Scene.Lens>();
        var strikes = new ArrayList<ShownStrike>();
        var thickets = new ArrayList<ShownThicket>();
        var pots = new ArrayList<Scene.Pot>();
        var nurseries = new ArrayList<ShownNursery>();
        var flowers = new ArrayList<ShownFlower>();
        var conquest = new ArrayList<ShownConquest>();

        for (int index = 0; index < scene.cues().size(); index++)
        {
            switch (scene.cues().get(index))
            {
                case Scene.Place place ->
                {
                    float since = ticks - place.at().resolve(timeline);
                    if (since < 0)
                        continue;
                    var standing = blocks.get(place.pos());
                    float appear = standing != null ? standing.appear() : Math.min(1, since / APPEAR_TICKS);
                    blocks.put(place.pos(), new ShownBlock(place.pos(), place.state(), appear));
                }
                case Scene.Clear clear ->
                {
                    if (ticks >= clear.at().resolve(timeline))
                        blocks.remove(clear.pos());
                }
                case Scene.Ghost ghost ->
                {
                    float since = ticks - ghost.from().resolve(timeline);
                    float left = ghost.to().resolve(timeline) - ticks;
                    if (since >= 0 && left > 0)
                        ghosts.add(new ShownBlock(ghost.pos(), ghost.state(), Math.min(1, Math.min(since, left) / GHOST_FADE)));
                }
                case Scene.Highlight highlight ->
                {
                    float strength = flash(ticks - highlight.from().resolve(timeline));
                    if (strength > 0 && ticks < highlight.to().resolve(timeline))
                        highlights.add(new Lit(highlight.pos(), strength));
                }
                case Scene.Flight flight ->
                {
                    float since = ticks - flight.from().resolve(timeline);
                    if (since < 0 || ticks >= flight.gone().resolve(timeline))
                        continue;
                    float t = flight.travel() <= 0 ? 1 : Math.min(1, since / flight.travel());
                    double eased = ease(t);
                    items.add(new ShownItem(flight.stack(),
                            flight.start().x + (flight.end().x - flight.start().x) * eased,
                            flight.start().y + (flight.end().y - flight.start().y) * eased,
                            flight.start().z + (flight.end().z - flight.start().z) * eased));
                }
                case Scene.Reach reach ->
                {
                    float since = ticks - reach.from().resolve(timeline);
                    float alpha = presence(since, reach.to().resolve(timeline) - ticks);
                    if (alpha > 0)
                        reaches.add(new ShownReach(reach.center(), reach.radius() * ease(Math.min(1, since / REACH_TICKS)), reach.radius(), alpha, reach.rgb(), reach.dome()));
                }
                case Scene.Link link ->
                {
                    float since = ticks - link.from().resolve(timeline);
                    float left = link.to().resolve(timeline) - ticks;
                    if (since >= 0 && left > 0)
                        links.add(new ShownLink(link.start(), link.end(), ease(Math.min(1, since / LINK_TICKS)), Math.min(1, left / FADE_TICKS), since, link.rgb(), link.flow()));
                }
                case Scene.Outline outline ->
                {
                    float alpha = presence(ticks - outline.from().resolve(timeline), outline.to().resolve(timeline) - ticks);
                    if (alpha > 0)
                        outlines.add(new ShownOutline(outline.min(), outline.max(), alpha, outline.rgb()));
                }
                case Scene.Label label ->
                {
                    float alpha = presence(ticks - label.from().resolve(timeline), label.to().resolve(timeline) - ticks);
                    if (alpha > 0)
                        labels.add(new ShownLabel(label.at(), label.text(), alpha));
                }
                case Scene.Actor actor ->
                {
                    float since = ticks - actor.from().resolve(timeline);
                    if (since < 0 || ticks >= actor.to().resolve(timeline))
                        continue;
                    float working = ticks - actor.works().resolve(timeline);
                    actors.add(new ShownActor(actor.pos(), actor.role(), Math.min(1, since / APPEAR_TICKS), working < 0 ? -1 : working, actor.target(), actor.rgb(), actor.amount()));
                }
                case Scene.Key key ->
                {
                    if (ticks >= key.from().resolve(timeline) && ticks < key.to().resolve(timeline))
                        keys.add(key(key, timeline, ticks));
                }
                case Scene.Creature creature ->
                {
                    var shown = creature(creature, timeline, ticks);
                    if (shown != null)
                        creatures.add(shown);
                }
                case Scene.Spell spell ->
                {
                    var shown = spell(spell, timeline, ticks);
                    if (shown != null)
                        spells.add(shown);
                }
                case Scene.Particles let ->
                {
                    int from = let.from().resolve(timeline);
                    // Its place in the script tells one emitter's specks from another's, and stays the same on every frame
                    let.emitter().shown(index, ticks - from, (float) let.to().resolve(timeline) - from, particles);
                }
                case Scene.Click click ->
                {
                    float since = ticks - click.at().resolve(timeline);
                    if (since >= 0 && since < CLICK_TICKS)
                        clicks.add(new ShownClick(click.pos(), click.sneak(), since / CLICK_TICKS));
                }
                case Scene.Complex complex ->
                {
                    int ends = complex.to().resolve(timeline);
                    // A laid complex followed at once by another, as when a rune is keyed, stays whole to the end rather than fade out and back
                    boolean replaced = !complex.ghost() && scene.cues().stream().anyMatch(other -> other != complex && other instanceof Scene.Complex next
                            && !next.ghost() && next.from().resolve(timeline) == ends);
                    var shown = complex(complex, timeline, ticks, replaced);
                    if (shown != null)
                        complexes.add(shown);
                }
                case Scene.SeeThrough through ->
                {
                    float amount = presence(ticks - through.from().resolve(timeline), through.to().resolve(timeline) - ticks);
                    if (amount > 0)
                        seeThroughs.add(new ShownSeeThrough(through.focus(), through.radius(), amount));
                }
                case Scene.Pearl pearl ->
                {
                    var shown = pearl(pearl, timeline, ticks);
                    if (shown != null)
                        pearls.add(shown);
                }
                case Scene.Lens lens ->
                {
                    if (ticks >= lens.from().resolve(timeline) && ticks < lens.to().resolve(timeline))
                        lenses.add(lens);
                }
                case Scene.Nursery nursery ->
                {
                    if (ticks >= nursery.from().resolve(timeline) && ticks < nursery.to().resolve(timeline))
                        nurseries.add(new ShownNursery(nursery, timeline, ticks));
                }
                case Scene.Flower flower ->
                {
                    if (ticks >= flower.from().resolve(timeline) && ticks < flower.to().resolve(timeline))
                        flowers.add(flower(flower, timeline, ticks));
                }
                case ConquestCue cue ->
                {
                    if (ticks >= cue.from().resolve(timeline) && ticks < cue.to().resolve(timeline))
                        conquest.add(new ShownConquest(cue, timeline, ticks));
                }
                case Scene.Strike strike ->
                {
                    float age = ticks - strike.at().resolve(timeline);
                    if (age >= 0 && age < STRIKE_SHOWN_TICKS)
                        strikes.add(new ShownStrike(strike, age));
                }
                case Scene.Thicket thicket ->
                {
                    float age = ticks - thicket.from().resolve(timeline);
                    float left = thicket.to().resolve(timeline) - ticks;
                    if (age >= 0 && left > 0)
                        thickets.add(new ShownThicket(thicket, age, left));
                }
                case Scene.Pot pot ->
                {
                    if (ticks >= pot.from().resolve(timeline) && ticks < pot.to().resolve(timeline))
                        pots.add(pot);
                }
                case Scene.Cradle cradle ->
                {
                    var shown = cradle(cradle, timeline, ticks);
                    if (shown != null)
                        cradles.add(shown);
                }
            }
        }

        float beam = 0;
        boolean forming = true;
        if (scene.beam() != null)
        {
            float since = ticks - scene.beam().forms().resolve(timeline);
            float after = ticks - scene.beam().dissolves().resolve(timeline);
            forming = after < 0;
            if (since >= 0)
                beam = forming ? Math.min(1, since / BEAM_TICKS) : Math.max(0, 1 - after / BEAM_TICKS);
        }

        int warm = 0;
        int cool = 0;
        if (scene.voidCube() != null)
        {
            int since = (int) (ticks - scene.voidCube().warms().resolve(timeline));
            int after = (int) (ticks - scene.voidCube().cools().resolve(timeline));
            if (since >= 0 && after < COOL_TICKS)
            {
                warm = Math.max(1, since);
                cool = after >= 0 ? COOL_TICKS - after : 0;
            }
        }

        var rings = scene.rings() == null ? null : rings(scene.rings(), timeline, ticks);
        return new SceneFrame(List.copyOf(blocks.values()), ghosts, highlights, items, reaches, links, outlines, labels, clicks, actors, keys, creatures, spells, particles, complexes, seeThroughs, pearls, cradles, lenses, strikes, thickets, pots, nurseries, flowers, conquest, beam, forming, warm, cool,
                rings);
    }

    /**
     * Where a level stands at this tick: each change takes it on from where the ones before left it, and before the first it is 0.
     */
    static float level(List<Scene.Change> changes, SceneTimeline timeline, float ticks)
    {
        float level = 0;
        for (var change : changes)
        {
            int from = change.from().resolve(timeline);
            if (ticks < from)
                break;
            int to = change.to().resolve(timeline);
            float t = to <= from ? 1 : Math.min(1, (ticks - from) / (to - from));
            level = Mth.lerp(t, level, change.level());
        }
        return level;
    }

    static ShownFlower flower(Scene.Flower flower, SceneTimeline timeline, float ticks)
    {
        int from = flower.from().resolve(timeline);
        float struck = -1, fed = 0, spun = 0;
        for (var blow : flower.blows())
            if (ticks >= blow.resolve(timeline))
                struck = ticks - blow.resolve(timeline);
        for (var feeds : flower.fed())
            fed = Math.max(fed, presence(ticks - feeds.from().resolve(timeline), feeds.to().resolve(timeline) - ticks));
        for (int at = from; at < ticks; at++)
            spun += Math.min(1, ticks - at) * (level(flower.opened(), timeline, at) == 0 ? 1 : Math.max(0, 1 - level(flower.knit(), timeline, at)));
        int withers = flower.withers().resolve(timeline);
        boolean stands = ticks < withers || MonstranceWithering.crumbled(flower.petals().size(), ticks - withers) <= 0;
        return new ShownFlower(flower, ticks - from, ticks >= flower.grafted().resolve(timeline) && stands, struck, level(flower.dulled(), timeline, ticks),
                level(flower.opened(), timeline, ticks), level(flower.knit(), timeline, ticks), fed, spun, ticks < withers ? -1 : ticks - withers);
    }

    static @Nullable ShownWalked walked(Scene.@Nullable Walked walked, SceneTimeline timeline, float ticks, float since)
    {
        if (walked == null)
            return null;
        var from = ChangelingGraft.Mood.WALKING;
        var mood = from;
        float turned = since;
        for (var turn : walked.turns())
        {
            float into = ticks - turn.at().resolve(timeline);
            if (into < 0)
                break;
            from = mood;
            mood = turn.mood();
            turned = into;
        }
        return mood == ChangelingGraft.Mood.CUT && turned >= ChangelingRules.FALL_TICKS ? null
                : new ShownWalked(new ChangelingGraft(walked.strain(), walked.seed(), from, mood, 0), turned);
    }

    static @Nullable ShownPearl pearl(Scene.Pearl pearl, SceneTimeline timeline, float ticks)
    {
        float since = ticks - pearl.from().resolve(timeline);
        if (since < 0 || ticks >= pearl.to().resolve(timeline))
            return null;

        float share = level(pearl.growth(), timeline, ticks);
        boolean fed = ticks >= pearl.fed().resolve(timeline) && ticks < pearl.starves().resolve(timeline) && share < 1;
        long seed = PearlTremor.seedOf(pearl.pos().asLong());
        long choirSeed = pearl.choir() == null ? seed : PearlTremor.seedOf(pearl.choir().asLong());
        float joined = ticks - pearl.joins().resolve(timeline);
        float sync = pearl.choir() == null || joined < 0 ? 0 : Math.min(1, joined / CHOIR_SYNC_TICKS);

        double units = level(pearl.rings(), timeline, ticks) * (double) SuperfluidBalance.PEARL_CAPACITY;
        float drawing = (ticks - pearl.draws().resolve(timeline)) / HangingPearlTile.DRAW_TICKS;
        float draw = drawing >= 0 && drawing < 1 ? drawing : -1;

        var pours = new ArrayList<ShownPour>();
        for (var pour : pearl.pours())
        {
            float poured = ticks - pour.starts().resolve(timeline);
            float stopped = ticks - pour.stops().resolve(timeline);
            if (poured < 0)
                continue;
            if (stopped < 0)
                pours.add(new ShownPour(pour.cradle(), Math.min(1, poured / CrystalCradleTile.POUR_FORM_TICKS), true));
            else if (stopped < CrystalCradleTile.POUR_FORM_TICKS)
                pours.add(new ShownPour(pour.cradle(), 1 - stopped / CrystalCradleTile.POUR_FORM_TICKS, false));
        }
        return new ShownPearl(pearl.pos(), Math.min(1, since / APPEAR_TICKS), share, fed, seed, choirSeed, sync, units, draw, pearl.drawTo(), pours);
    }

    static @Nullable ShownCradle cradle(Scene.Cradle cradle, SceneTimeline timeline, float ticks)
    {
        if (ticks < cradle.from().resolve(timeline) || ticks >= cradle.to().resolve(timeline))
            return null;
        double held = level(cradle.held(), timeline, ticks);
        double grown = Math.min(held, level(cradle.grown(), timeline, ticks));
        // A pour takes the bundle down as it goes, so what it holds is what is left of what grew
        boolean draining = cradle.source() == CrystalCradleTile.Source.POURING && ticks >= cradle.feeds().resolve(timeline);
        float fed = ticks - cradle.feeds().resolve(timeline);
        float stopped = ticks - cradle.stops().resolve(timeline);
        float pool = draining || fed < 0 ? 0 : stopped < 0 ? Math.min(1, fed / POOL_TICKS) : Math.max(0, 1 - stopped / POOL_TICKS);
        return new ShownCradle(cradle.pos(), cradle.kind(), held, grown, draining, cradle.source(), pool);
    }

    /** Played from the moment the key is set in, as the rings are, since the key carries its turn, posts and panes from tick to tick. */
    static ShownKey key(Scene.Key script, SceneTimeline timeline, float ticks)
    {
        int from = script.from().resolve(timeline);
        int charges = script.charges().resolve(timeline);
        int charged = script.charged().resolve(timeline);
        var blowsAt = script.blows().stream().mapToInt(blow -> blow.at().resolve(timeline)).toArray();
        var reformsAt = script.reforms().stream().mapToInt(reform -> reform.resolve(timeline)).toArray();

        var defence = new KeyDefence();
        float turn = 0;
        float rise = 0;
        var light = new float[KeyDefence.PANES];
        var struck = new int[KeyDefence.PANES];
        java.util.Arrays.fill(struck, Integer.MIN_VALUE / 2);
        float previousTurn = 0;
        float previousRise = 0;
        var previousLight = new float[KeyDefence.PANES];
        int nextBlow = 0;
        int nextReform = 0;

        int last = (int) Math.floor(ticks) + 1;
        for (int tick = from; tick <= last; tick++)
        {
            previousTurn = turn;
            previousRise = rise;
            System.arraycopy(light, 0, previousLight, 0, light.length);

            // A reform and a blow on one tick: the shield comes back first, so the blow takes a pane
            for (; nextReform < reformsAt.length && reformsAt[nextReform] <= tick; nextReform++)
                defence = new KeyDefence(KeyDefence.ALL_PANES, defence.keyHits(), 0);
            for (; nextBlow < blowsAt.length && blowsAt[nextBlow] <= tick; nextBlow++)
            {
                var blow = script.blows().get(nextBlow).from();
                double dx = blow.x - script.pos().getX();
                double dz = blow.z - script.pos().getZ();
                int pane = defence.paneFor(dx, dz);
                defence.hit(dx, dz);
                if (pane >= 0)
                    struck[pane] = blowsAt[nextBlow];
            }

            boolean up = defence.isShielded() && tick < charged;
            float charge = charged <= charges ? 1 : (tick - charges) / (float) (charged - charges);
            turn += KeyMotion.turnSpeed(Mth.clamp(charge, 0, 1));
            rise = KeyMotion.rise(rise, up);
            for (int pane = 0; pane < light.length; pane++)
                light[pane] = KeyMotion.paneLight(light[pane], KeyMotion.lit(up, rise, defence.panes(), pane));
        }

        float partial = Mth.clamp(ticks - (last - 1), 0, 1);
        var shownLight = new float[light.length];
        var shownFlare = new float[light.length];
        for (int pane = 0; pane < light.length; pane++)
        {
            shownLight[pane] = Mth.lerp(partial, previousLight[pane], light[pane]);
            float sinceStruck = ticks - struck[pane];
            shownFlare[pane] = sinceStruck < 0 ? 0 : Mth.clamp(1 - sinceStruck / KeyMotion.FLARE_TICKS, 0, 1);
        }
        return new ShownKey(script.pos(), ticks - from, Mth.lerp(partial, previousTurn, turn), Mth.lerp(partial, previousRise, rise), shownLight, shownFlare,
                defence.keyHits());
    }

    static @Nullable ShownCreature creature(Scene.Creature script, SceneTimeline timeline, float ticks)
    {
        float since = ticks - script.from().resolve(timeline);
        int falls = script.falls().resolve(timeline);
        if (since < 0 || falls != Integer.MAX_VALUE && ticks >= falls + DEATH_TICKS)
            return null;

        var pos = script.start();
        float walked = 0;
        // The leg walked last, how fast its walk animation ran, and how long ago it ended: negative while it is still under way
        Vec3 path = Vec3.ZERO;
        float walking = 0;
        float sinceArrived = since;
        for (var leg : script.legs())
        {
            float into = ticks - leg.at().resolve(timeline);
            if (into < 0)
                break;
            int walk = Math.max(1, leg.walk());
            path = leg.to().subtract(pos);
            walking = Math.min(1, (float) path.length() / walk * WALK_SPEED_SCALE);
            // The speed runs down to nothing as it stops, and the walk runs on by what that speed covers
            float stopping = Math.clamp(into - walk, 0, SETTLE_TICKS);
            walked += Math.min(into, walk) * walking + walking * (stopping - stopping * stopping / (2 * SETTLE_TICKS));
            pos = pos.lerp(leg.to(), Math.min(1, into / walk));
            sinceArrived = into - walk;
        }

        float settled = Math.clamp(sinceArrived / SETTLE_TICKS, 0, 1);
        float facing = yaw(script.faces().subtract(pos));
        float yaw = Mth.rotLerp(settled * settled * (3 - 2 * settled), path.lengthSqr() > 1.0E-6 ? yaw(path) : facing, facing);

        float strike = Float.NaN;
        for (var blow : script.blows())
        {
            float to = ticks - blow.resolve(timeline);
            if (to >= -STRIKE_LEAD && to < STRIKE_FOLLOW)
            {
                strike = to;
                break;
            }
        }
        float dying = falls == Integer.MAX_VALUE || ticks < falls ? -1 : ticks - falls;
        float walkSpeed = sinceArrived < 0 ? walking : walking * (1 - Math.min(1, sinceArrived / SETTLE_TICKS));
        var looks = new ArrayList<ShownLook>();
        for (var bout : script.bouts())
        {
            float into = ticks - bout.from().resolve(timeline);
            float left = bout.to().resolve(timeline) - ticks;
            if (into < 0 || left <= 0)
                continue;
            if (bout.look() == Scene.Look.UNSEEN)
                return null;
            // A blow's flash is there at once and gone at once, as the game's is
            float strength = bout.look() == Scene.Look.HURT ? 1 : presence(into, left);
            looks.add(new ShownLook(bout.look(), Math.max(strength, 0.01F), into));
        }
        // Held where it stands: nothing stilled, pinned or folded walks on
        if (looks.stream().anyMatch(look -> look.look() == Scene.Look.PINNED || look.look() == Scene.Look.FOLDED))
            walkSpeed = 0;
        return new ShownCreature(script.type(), pos, yaw, walked, walkSpeed, strike, dying, since, script.gear(), looks, script.body(),
                walked(script.walked(), timeline, ticks, since));
    }

    /**
     * A rune's working at this tick, null outside of its time. A bolt is gone as it lands; a line, a burst and a mark burn out over their time; a field opens,
     * holds and fades.
     */
    static @Nullable ShownSpell spell(Scene.Spell script, SceneTimeline timeline, float ticks)
    {
        int from = script.from().resolve(timeline);
        int to = script.to().resolve(timeline);
        float since = ticks - from;
        float left = to - ticks;
        if (since < 0 || left <= 0)
            return null;

        float span = Math.max(1, to - from);
        float through = Math.min(1, since / span);
        float progress;
        float alpha;
        switch (script.shape())
        {
            case BOLT ->
            {
                progress = through;
                alpha = 1;
            }
            case LINE ->
            {
                progress = Math.min(1, since / LINE_RUN_TICKS);
                alpha = 1 - through;
            }
            case BURST, MARK, SEAL ->
            {
                progress = through;
                alpha = 1 - through * through;
            }
            case WARD, HOLE ->
            {
                progress = ease(Math.min(1, since / FIELD_OPEN_TICKS));
                alpha = presence(since, left);
            }
            default -> throw new IllegalStateException();
        }
        return new ShownSpell(script.shape(), script.start(), script.end(), progress, alpha, since, script.size(), script.rgb(), script.glyph());
    }

    /**
     * A complex at this tick, null outside of its time: a ghost wavers, a laid one spreads out from its first rune, and each act lights it for a while.
     */
    static @Nullable ShownComplex complex(Scene.Complex script, SceneTimeline timeline, float ticks, boolean replaced)
    {
        float since = ticks - script.from().resolve(timeline);
        float left = script.to().resolve(timeline) - ticks;
        if (since < 0 || left <= 0)
            return null;

        float alpha = script.ghost() ? GHOST_COMPLEX_ALPHA * (1 - GHOST_WAVER + GHOST_WAVER * Mth.sin(ticks * GHOST_WAVER_SPEED)) * presence(since, left)
                                     : replaced ? 1 : Math.min(1, left / FADE_TICKS);
        float[] spread = null;
        int laid = script.laid().resolve(timeline);
        int nodes = script.complex().nodes().size();
        if (!script.ghost() && laid != Integer.MAX_VALUE && ticks - laid < GravingSpread.done(nodes))
        {
            spread = new float[nodes];
            for (int node = 0; node < nodes; node++)
                spread[node] = GravingSpread.progress(node, Math.max(0, ticks - laid));
        }
        var firings = new ArrayList<ShownFiring>();
        for (var firing : script.firings())
        {
            float age = ticks - firing.at().resolve(timeline);
            if (age >= 0 && age < FIRING_SHOWN_TICKS && firing.node() < nodes)
                firings.add(new ShownFiring(firing.node(), age));
        }
        return new ShownComplex(script.complex(), alpha, script.ghost(), spread, List.copyOf(firings));
    }

    /** The game's yaw: 0 looks south, 90 west. */
    static float yaw(Vec3 direction)
    {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    /**
     * The rings carry their speed from tick to tick as a real armillary's do, so they are played from the start up to the tick asked for.
     * That is a few thousand steps of arithmetic at most, cheaper than any block the scene draws.
     */
    static ShownRings rings(Scene.Rings script, SceneTimeline timeline, float ticks)
    {
        int rises = script.rises().resolve(timeline);
        int falters = script.falters().resolve(timeline);
        int closes = script.closes().resolve(timeline);
        var spinAt = new int[script.spins().size()];
        for (int index = 0; index < spinAt.length; index++)
            spinAt[index] = script.spins().get(index).at().resolve(timeline);

        float formation = 0;
        float spin = ArmillaryMotion.STEADY_SPIN;
        float warmth = 1;
        var angles = new float[ArmillaryMotion.RINGS];
        var previous = new float[ArmillaryMotion.RINGS];
        float previousFormation = 0;
        float previousWarmth = warmth;

        int last = (int) Math.floor(ticks) + 1;
        for (int tick = 0; tick <= last; tick++)
        {
            float wantedSpin = ArmillaryMotion.STEADY_SPIN;
            float wantedWarmth = 1;
            for (int index = 0; index < spinAt.length && spinAt[index] <= tick; index++)
            {
                wantedSpin = script.spins().get(index).spin();
                wantedWarmth = script.spins().get(index).warmth();
            }

            previousFormation = formation;
            previousWarmth = warmth;
            System.arraycopy(angles, 0, previous, 0, angles.length);

            formation = ArmillaryMotion.form(formation, tick >= rises);
            spin = ArmillaryMotion.easeSpin(spin, ArmillaryMotion.faltering(wantedSpin, falter(tick, falters, closes)));
            warmth = ArmillaryMotion.warm(warmth, wantedWarmth);
            for (int ring = 0; ring < angles.length; ring++)
                angles[ring] += ArmillaryMotion.ringSpeed(ring) * spin * formation;
        }

        float partial = ticks - (last - 1);
        var shown = new float[angles.length];
        for (int ring = 0; ring < angles.length; ring++)
            shown[ring] = previous[ring] + (angles[ring] - previous[ring]) * partial;

        float opened = Math.clamp((ticks - script.opens().resolve(timeline)) / PORTAL_OPEN_TICKS, 0, 1);
        float closing = Math.clamp((ticks - closes) / PORTAL_CLOSE_TICKS, 0, 1);
        return new ShownRings(previousFormation + (formation - previousFormation) * partial, shown, previousWarmth + (warmth - previousWarmth) * partial,
                falter(ticks, falters, closes), Math.min(opened, 1 - closing));
    }

    /**
     * Worsening from the moment the connection starts to fail until it closes, then gone, since the rings go back to scanning.
     */
    static float falter(float ticks, int falters, int closes)
    {
        if (ticks < falters || ticks >= closes)
            return 0;
        return Math.clamp((ticks - falters) / Math.max(1, closes - falters), 0, 1);
    }
}
