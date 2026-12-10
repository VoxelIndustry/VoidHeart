package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.VigilFigureModel;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern.Echo;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferPattern;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;

import java.util.Arrays;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A pilgrim: the hooded figure of the coast's pale halls at the height of a tall door, its eleven runes in two staggered columns down its chest and robe,
 * each breaking dark in turn, the dark under its hood lit while it acts and its left hand raised at whom it acts on. Its emblem is drawn in a pass of its
 * own: the Weeper's veil over its hood, the Ferryman's oar in its right hand, swung through its sweep by {@link FerrymanPattern#oarAt}, and the
 * Lamplighter's lantern hanging from its right hand, its flame glowing in a pass of its own, the Tallyman's ledger and the Almoner's purse hanging the same,
 * a mark on each glowing as its hood does.
 * Dying, it comes apart through the figure's mask.
 */
public class PilgrimRender extends EntityRenderer<Pilgrim, PilgrimRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_vigil.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_vigil_glow.png");
    private static final Identifier MASK    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_vigil_mask.png");
    private static final Identifier VEIL    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/weeper_veil.png");
    private static final Identifier OAR     = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/ferryman_oar.png");
    private static final Identifier LANTERN = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/lamplighter_lantern.png");
    private static final Identifier LEDGER  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/tallyman_ledger.png");
    private static final Identifier PURSE   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/almoner_purse.png");
    private static final Identifier CENSER  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/thurifer_censer.png");

    private static final RenderType BODY_TYPE      = RenderTypes.entityCutoutDissolve(TEXTURE, MASK);
    private static final RenderType GLOW_TYPE      = RenderTypes.eyes(GLOW);
    /** A broken rune: its glyph and halo drawn as soot over the robe, taking the world's light. */
    private static final RenderType DARK_RUNE_TYPE = RenderTypes.entityTranslucent(GLOW);
    private static final RenderType VEIL_TYPE      = RenderTypes.entityTranslucent(VEIL);
    /** The oar is solid and comes apart with the figure. */
    private static final RenderType OAR_TYPE       = RenderTypes.entityCutoutDissolve(OAR, MASK);
    /** The lantern's cage is solid like the oar; its flame is only ever drawn glowing. */
    private static final RenderType LANTERN_TYPE       = RenderTypes.entityCutoutDissolve(LANTERN, MASK);
    private static final RenderType LANTERN_LIGHT_TYPE = RenderTypes.eyes(LANTERN);
    /** The ledger is solid like the oar; the tallies on its cover are only ever drawn glowing. */
    private static final RenderType LEDGER_TYPE        = RenderTypes.entityCutoutDissolve(LEDGER, MASK);
    private static final RenderType LEDGER_LIGHT_TYPE  = RenderTypes.eyes(LEDGER);
    /** The purse is solid like the oar; the sigil stitched on it is only ever drawn glowing. */
    private static final RenderType PURSE_TYPE         = RenderTypes.entityCutoutDissolve(PURSE, MASK);
    private static final RenderType PURSE_LIGHT_TYPE   = RenderTypes.eyes(PURSE);
    private static final RenderType CENSER_TYPE        = RenderTypes.entityCutoutDissolve(CENSER, MASK);
    private static final RenderType CENSER_LIGHT_TYPE  = RenderTypes.eyes(CENSER);
    /** The Precentor's echoes of the others' gifts, from pale copies of their sheets: see-through and lit whatever the hall's light. */
    private static final RenderType VEIL_ECHO_TYPE     = RenderTypes.entityTranslucentEmissive(echo("veil"));
    private static final RenderType OAR_ECHO_TYPE      = RenderTypes.entityTranslucentEmissive(echo("oar"));
    private static final RenderType PURSE_ECHO_TYPE    = RenderTypes.entityTranslucentEmissive(echo("purse"));
    private static final RenderType CENSER_ECHO_TYPE   = RenderTypes.entityTranslucentEmissive(echo("censer"));

    /** How much taller than the figure's own size it stands: 3.5 blocks from hem to the point of its hood. */
    public static final float SCALE       = 1.26F;
    private static final float MODEL_UNITS = 16;
    private static final float SHADOW     = 0.9F;
    /** How far it bobs as it hangs, in blocks, and how fast. */
    private static final float BOB        = 0.06F;
    private static final float BOB_RATE   = 0.05F;

    /**
     * Its runes, x, y and z on the figure, two staggered columns down the front of chest and robe: on the chest just before the cloth, clear of the
     * collar and of the tops of the robe's strips, and lower down before the strips, further out as they flare.
     */
    private static final float[][] RUNE_SLOTS = {
            { -1.6F, 5.5F, -2.56F }, { 1.6F, 7.4F, -2.56F }, { -1.6F, 9.3F, -2.56F }, { 1.6F, 11, -2.56F }, { -1.6F, 12.6F, -2.56F },
            { 1.6F, 15.5F, strand(15.5F) }, { -1.6F, 17.8F, strand(17.8F) }, { 1.6F, 20.2F, strand(20.2F) }, { -1.6F, 22.5F, strand(22.5F) },
            { 1.6F, 24.8F, strand(24.8F) }, { -1.6F, 27, strand(27) }
    };
    private static final float     RUNE_SIZE  = 0.42F;
    /** Half a rune's height on the figure. */
    public static final float      RUNE_HALF  = 8 * RUNE_SIZE;
    /** Which rune breaks at each break, so they don't go out down the robe in a row. */
    public static final int[]      BREAK_ORDER = { 5, 1, 8, 3, 10, 0, 6, 2, 9, 4, 7 };

    // A whole rune's slow uneven breathing
    private static final float RUNE_LEVEL      = 0.8F;
    private static final float RUNE_PULSE      = 0.2F;
    private static final float RUNE_PULSE_RATE = 0.07F;
    private static final float RUNE_PHASE      = 1.7F;
    // A breaking rune flares, then gutters out over a few flickers and stays dark
    private static final float FLARE_TICKS   = 3;
    private static final float GUTTER_TICKS  = 14;
    private static final float FLICKER_RATE  = 2.3F;
    private static final int   SOOT          = 0x0B0709;
    private static final float SOOT_ALPHA    = 0.9F;

    // The hood: dark while it sleeps, a faint glow awake and lit full while it acts, flickering
    private static final float HOOD_AWAKE        = 0.3F;
    private static final float HOOD_FLICKER      = 0.14F;
    private static final float HOOD_FLICKER_FAST = 0.83F;
    private static final float HOOD_FLICKER_SLOW = 0.29F;

    // The lantern's flame: steady and a little dim at rest, flaring while it acts, always flickering
    private static final float LANTERN_REST         = 0.65F;
    /** How much brighter the ledger's tallies and the purse's sigil glow than the hood, so they read at rest. */
    private static final float LEDGER_GLOW          = 1.6F;
    private static final float LANTERN_FLICKER      = 0.18F;
    private static final float LANTERN_FLICKER_FAST = 1.13F;
    private static final float LANTERN_FLICKER_SLOW = 0.37F;

    // The raised hand: up over a few ticks, held until its move takes effect, then lowered
    private static final float RAISE_TICKS = 10;
    private static final float LOWER_TICKS = 10;
    /** How far ahead it looks with nobody to point at, in blocks. */
    private static final float LOOK_AHEAD  = 6;
    /** How far its oar may reach out of its box, in blocks. */
    private static final float OAR_CULL    = 5;

    // The Precentor's cue: its staff lifted through the telegraph and struck down at the cue, then the echo of a gift pale in its hand in the staff's place
    private static final float LIFT_FROM    = 2;
    private static final float STRIKE_TICKS = 2;
    private static final float LIFT_HIGH    = 6;
    private static final float ECHO_ALPHA   = 0.6F;

    public static class State extends EntityRenderState
    {
        final VigilFigureModel.Pose  pose       = new VigilFigureModel.Pose();
        final VigilFigureModel.State bodyState  = new VigilFigureModel.State(pose, VigilFigureModel.Pass.BODY);
        /** A pose and state of its own for each rune, as each is set up only when drawn, after all are submitted. */
        final VigilFigureModel.State[] runeStates = new VigilFigureModel.State[PilgrimRunes.RUNES];
        final VigilFigureModel.State hoodState  = new VigilFigureModel.State(pose, VigilFigureModel.Pass.HOOD);
        final VigilFigureModel.State emblemState = new VigilFigureModel.State(pose, VigilFigureModel.Pass.EMBLEM);
        final VigilFigureModel.State emblemLightState = new VigilFigureModel.State(pose, VigilFigureModel.Pass.EMBLEM_LIGHT);
        /** The Precentor's echo of the Weeper's veil, over its hood while it may hold another's gift in its hand. */
        final VigilFigureModel.Pose  veilPose       = new VigilFigureModel.Pose();
        final VigilFigureModel.State echoVeilState  = new VigilFigureModel.State(veilPose, VigilFigureModel.Pass.EMBLEM);
        final float[] oar = new float[2];
        boolean precentor;
        /** How fully the Precentor's echo shows, 0 to 1, and whether it wears the veil's. */
        float   echo;
        boolean echoVeil;
        float   yaw;
        float   hood;
        float   lantern;
        float   dissolve;
        boolean hurt;
        /** For each break in turn, how long ago it broke, or -1 for a rune still whole. */
        final float[] sinceBroke = new float[PilgrimRunes.RUNES];

        State()
        {
            for (int slot = 0; slot < PilgrimRunes.RUNES; slot++)
            {
                var rune = new VigilFigureModel.Pose();
                rune.rune = slot;
                rune.runeX = RUNE_SLOTS[slot][0];
                rune.runeY = RUNE_SLOTS[slot][1];
                rune.runeZ = RUNE_SLOTS[slot][2];
                rune.runeScale = RUNE_SIZE;
                runeStates[slot] = new VigilFigureModel.State(rune, VigilFigureModel.Pass.RUNE);
            }
        }
    }

    private final VigilFigureModel model;

    public PilgrimRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new VigilFigureModel(context.bakeLayer(VigilFigureModel.LAYER));
        shadowRadius = SHADOW;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Pilgrim pilgrim, float partialTicks)
    {
        // Its raised arm reaches well out of its box, and an oar further, high over it and round it as it sweeps; the Precentor's echo of it too
        if (pilgrim.kind() == ShoresPilgrim.FERRYMAN || pilgrim.kind() == ShoresPilgrim.PRECENTOR)
            return super.getBoundingBoxForCulling(pilgrim, partialTicks).inflate(OAR_CULL, OAR_CULL, OAR_CULL);
        return super.getBoundingBoxForCulling(pilgrim, partialTicks).inflate(1.5, 0.5, 1.5);
    }

    @Override
    public void extractRenderState(Pilgrim pilgrim, State state, float partialTicks)
    {
        super.extractRenderState(pilgrim, state, partialTicks);
        var pose = state.pose;
        float time = pilgrim.tickCount + partialTicks;
        state.yaw = Mth.rotLerp(partialTicks, pilgrim.yBodyRotO, pilgrim.yBodyRot);
        pose.time = time;
        pose.phase = pilgrim.getId() * 0.37F;
        pose.leader = pilgrim.kind() == ShoresPilgrim.PRECENTOR;
        pose.emblem = switch (pilgrim.kind())
        {
            case WEEPER -> VigilFigureModel.Emblem.VEIL;
            case FERRYMAN -> VigilFigureModel.Emblem.OAR;
            case LAMPLIGHTER -> VigilFigureModel.Emblem.LANTERN;
            case TALLYMAN -> VigilFigureModel.Emblem.LEDGER;
            case ALMONER -> VigilFigureModel.Emblem.PURSE;
            case THURIFER -> VigilFigureModel.Emblem.CENSER;
            default -> VigilFigureModel.Emblem.NONE;
        };

        // Where it looks and points, in the model's frame: whom its hand is raised at, or ahead of it at the height of its hood
        float radians = state.yaw * Mth.DEG_TO_RAD;
        float cos = Mth.cos(radians);
        float sin = Mth.sin(radians);
        float units = MODEL_UNITS / SCALE;
        var aimed = pilgrim.aimedAt();
        double dx, dy, dz;
        if (aimed != null)
        {
            var eye = aimed.getEyePosition(partialTicks);
            var at = pilgrim.getPosition(partialTicks);
            dx = eye.x - at.x;
            dy = eye.y - at.y;
            dz = eye.z - at.z;
        }
        else
        {
            dx = -sin * LOOK_AHEAD;
            dy = pilgrim.getBbHeight() * 0.6;
            dz = cos * LOOK_AHEAD;
        }
        pose.targetX = (float) (dx * cos + dz * sin) * units;
        pose.targetY = VigilFigureModel.HEM_Y - (float) dy * units;
        pose.targetZ = (float) (dx * sin - dz * cos) * units;
        float flat = Mth.sqrt(pose.targetX * pose.targetX + pose.targetZ * pose.targetZ);
        pose.headYaw = 0;
        pose.headPitch = (float) Mth.atan2(pose.targetY - VigilFigureModel.NECK_Y, flat);

        // Through a move's telegraph the hood lights, and its left hand rises unless the move shows itself another way
        float acting = 0;
        float age = pilgrim.moveAge() + partialTicks;
        byte move = pilgrim.move();
        if (move != Pilgrim.RESTING)
            acting = smooth(age / RAISE_TICKS) * (1 - smooth((age - Pilgrim.TELEGRAPH) / LOWER_TICKS));
        pose.raise = move != Pilgrim.RESTING && pilgrim.pointsWhile(move) ? acting : 0;
        state.hood = pilgrim.isAwake() ? HOOD_AWAKE + (1 - HOOD_AWAKE) * acting : 0;
        state.lantern = LANTERN_REST + (1 - LANTERN_REST) * acting;
        state.precentor = pilgrim instanceof Precentor;
        state.echo = 0;
        state.echoVeil = false;
        pose.batonLift = 0;
        pose.batonAway = false;
        pose.swing = 0;
        if (pilgrim instanceof Precentor precentor)
            extractEcho(precentor, state, move, age, partialTicks);
        else if (pose.emblem == VigilFigureModel.Emblem.OAR)
        {
            if (move == Ferryman.SWEEP)
                FerrymanPattern.oarAt(age, Ferryman.swings(pilgrim.broken()), state.oar);
            else
            {
                state.oar[0] = FerrymanPattern.REST_BEARING;
                state.oar[1] = FerrymanPattern.REST_LEAN;
            }
            pose.oarBearing = state.oar[0];
            pose.oarLean = state.oar[1];
        }
        int hymn = Thurifer.hymnStep(move);
        if (pilgrim.kind() == ShoresPilgrim.THURIFER && hymn >= 0)
            pose.swing = ThuriferPattern.swing(age - Pilgrim.TELEGRAPH, hymn);

        for (int order = 0; order < PilgrimRunes.RUNES; order++)
            state.sinceBroke[order] = pilgrim.sinceBroke(order, partialTicks);
        state.dissolve = pilgrim.deathTime > 0 ? Math.min(1, (pilgrim.deathTime + partialTicks) / Pilgrim.DEATH_TICKS) : 0;
        state.hurt = pilgrim.hurtTime > 0 && pilgrim.deathTime == 0;
    }

    /**
     * The Precentor lifts its staff through a move's telegraph and strikes it down at its cue; then, unless it echoes the Weeper alone, it puts its staff
     * away and holds the gift of the one it echoes pale in its hand, swung as that one swings it, and wears the veil's echo if it echoes the Weeper.
     */
    private static void extractEcho(Precentor precentor, State state, byte move, float age, float partialTicks)
    {
        var pose = state.pose;
        if (move != Pilgrim.RESTING)
            pose.batonLift = batonLift(age);
        float shown = precentor.echoShown(partialTicks);
        byte echoed = precentor.shownMove();
        var first = PrecentorPattern.first(echoed);
        if (shown <= 0 || first == null)
            return;
        var second = PrecentorPattern.second(echoed);
        state.echo = shown;
        state.echoVeil = first.whose() == ShoresPilgrim.WEEPER || second != null && second.whose() == ShoresPilgrim.WEEPER;
        var hand = handEmblem(first);
        if (hand == VigilFigureModel.Emblem.NONE && second != null)
            hand = handEmblem(second);
        pose.emblem = hand;
        pose.batonAway = hand != VigilFigureModel.Emblem.NONE;
        if (state.echoVeil)
        {
            var veil = state.veilPose;
            veil.emblem = VigilFigureModel.Emblem.VEIL;
            veil.time = pose.time;
            veil.phase = pose.phase;
            veil.headYaw = pose.headYaw;
            veil.headPitch = pose.headPitch;
            veil.headTilt = pose.headTilt;
        }

        // Its echoed oar and censer swing as their own pilgrims swing them while the move lasts, and hang at rest as they fade
        int step = PrecentorPattern.echoStep(echoed, PilgrimRunes.step(precentor.broken()));
        boolean live = move == echoed;
        if (hand == VigilFigureModel.Emblem.OAR)
        {
            if (live && PrecentorPattern.does(echoed, Echo.OAR))
                FerrymanPattern.oarAt(age, Ferryman.swingsAt(step), state.oar);
            else
            {
                state.oar[0] = FerrymanPattern.REST_BEARING;
                state.oar[1] = FerrymanPattern.REST_LEAN;
            }
            pose.oarBearing = state.oar[0];
            pose.oarLean = state.oar[1];
        }
        if (hand == VigilFigureModel.Emblem.CENSER && live)
            pose.swing = ThuriferPattern.swing(age - Pilgrim.TELEGRAPH, step);
    }

    /** What it holds in its hand echoing that move, or nothing for the Weeper's, which it wears. */
    private static VigilFigureModel.Emblem handEmblem(Echo echo)
    {
        return switch (echo)
        {
            case OAR, CURRENT -> VigilFigureModel.Emblem.OAR;
            case FLING -> VigilFigureModel.Emblem.PURSE;
            case HYMN -> VigilFigureModel.Emblem.CENSER;
            case WEEP, VEIL -> VigilFigureModel.Emblem.NONE;
        };
    }

    /** How high its staff is lifted that far into a move: up through the telegraph, then struck down at the cue. */
    private static float batonLift(float age)
    {
        float cue = Precentor.CUE;
        if (age >= cue)
            return 0;
        float rise = smooth((age - LIFT_FROM) / (cue - STRIKE_TICKS - LIFT_FROM));
        float fall = Mth.clamp((cue - age) / STRIKE_TICKS, 0, 1);
        return LIFT_HIGH * rise * fall;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var pose = state.pose;
        float time = pose.time;
        float alive = 1 - state.dissolve;
        int overlay = OverlayTexture.pack(0, state.hurt);

        poseStack.pushPose();
        poseStack.translate(0, Mth.sin(time * BOB_RATE + pose.phase) * BOB, 0);
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -VigilFigureModel.HEM_Y / MODEL_UNITS, 0);

        collector.submitModel(model, state.bodyState, poseStack, BODY_TYPE, state.lightCoords, overlay, ARGB.white(alive), null, 0);
        if (state.precentor)
            submitEcho(state, collector, poseStack, alive);
        else if (pose.emblem != VigilFigureModel.Emblem.NONE && alive > 0)
        {
            var type = switch (pose.emblem)
            {
                case OAR -> OAR_TYPE;
                case LANTERN -> LANTERN_TYPE;
                case LEDGER -> LEDGER_TYPE;
                case PURSE -> PURSE_TYPE;
                case CENSER -> CENSER_TYPE;
                default -> VEIL_TYPE;
            };
            collector.submitModel(model, state.emblemState, poseStack, type, state.lightCoords, overlay, ARGB.white(alive), null, 0);
        }

        var glowing = collector.order(1);
        submitRunes(state, glowing, collector, poseStack, alive);
        // The lantern's flame and the censer's embers flicker, brighter while it acts; the Precentor's echoes have no light of their own
        if ((pose.emblem == VigilFigureModel.Emblem.LANTERN || pose.emblem == VigilFigureModel.Emblem.CENSER) && !state.precentor && alive > 0)
        {
            float flicker = Mth.sin(time * LANTERN_FLICKER_FAST + pose.phase) * Mth.sin(time * LANTERN_FLICKER_SLOW + 1);
            float light = Mth.clamp(state.lantern * (1 - LANTERN_FLICKER / 2 + flicker * LANTERN_FLICKER), 0, 1) * alive;
            glowing.submitModel(model, state.emblemLightState, poseStack,
                    pose.emblem == VigilFigureModel.Emblem.CENSER ? CENSER_LIGHT_TYPE : LANTERN_LIGHT_TYPE, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    ARGB.white(light), null, 0);
        }
        // The ledger's tallies and the purse's sigil glow as the hood does: faint awake, full while it acts
        if ((pose.emblem == VigilFigureModel.Emblem.LEDGER || pose.emblem == VigilFigureModel.Emblem.PURSE) && !state.precentor && state.hood > 0 && alive > 0)
            glowing.submitModel(model, state.emblemLightState, poseStack, pose.emblem == VigilFigureModel.Emblem.PURSE ? PURSE_LIGHT_TYPE : LEDGER_LIGHT_TYPE,
                    LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.white(Math.min(1, state.hood * LEDGER_GLOW) * alive), null, 0);
        if (state.hood > 0 && alive > 0)
        {
            float flicker = Mth.sin(time * HOOD_FLICKER_FAST + pose.phase) * Mth.sin(time * HOOD_FLICKER_SLOW);
            float hood = Mth.clamp(state.hood * (1 - HOOD_FLICKER / 2 + flicker * HOOD_FLICKER), 0, 1) * alive;
            glowing.submitModel(model, state.hoodState, poseStack, GLOW_TYPE, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.white(hood), null, 0);
        }
        poseStack.popPose();
    }

    /** The Precentor's echo of a gift, pale in its hand, and of the veil over its hood. */
    private void submitEcho(State state, SubmitNodeCollector collector, PoseStack poseStack, float alive)
    {
        float echo = state.echo * alive;
        if (echo <= 0)
            return;
        int tint = ARGB.white(ECHO_ALPHA * echo);
        var type = switch (state.pose.emblem)
        {
            case OAR -> OAR_ECHO_TYPE;
            case PURSE -> PURSE_ECHO_TYPE;
            case CENSER -> CENSER_ECHO_TYPE;
            default -> null;
        };
        if (type != null)
            collector.submitModel(model, state.emblemState, poseStack, type, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint, null, 0);
        if (state.echoVeil)
            collector.submitModel(model, state.echoVeilState, poseStack, VEIL_ECHO_TYPE, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint, null, 0);
    }

    private void submitRunes(State state, OrderedSubmitNodeCollector glowing, SubmitNodeCollector collector, PoseStack poseStack, float alive)
    {
        var pose = state.pose;
        // Which slot each break put out, and how long ago
        float[] slotBroke = new float[PilgrimRunes.RUNES];
        Arrays.fill(slotBroke, -1);
        for (int order = 0; order < PilgrimRunes.RUNES; order++)
            slotBroke[BREAK_ORDER[order]] = state.sinceBroke[order];

        for (int slot = 0; slot < PilgrimRunes.RUNES; slot++)
        {
            var runeState = state.runeStates[slot];
            float since = slotBroke[slot];
            float glow;
            if (since < 0)
                glow = RUNE_LEVEL + RUNE_PULSE * Mth.sin(pose.time * RUNE_PULSE_RATE + slot * RUNE_PHASE);
            else if (since < FLARE_TICKS)
                glow = 1;
            else if (since < FLARE_TICKS + GUTTER_TICKS)
            {
                float left = 1 - (since - FLARE_TICKS) / GUTTER_TICKS;
                glow = left * (0.6F + 0.4F * Mth.sin(since * FLICKER_RATE));
            }
            else
                glow = 0;
            if (since >= FLARE_TICKS)
                collector.submitModel(model, runeState, poseStack, DARK_RUNE_TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(SOOT_ALPHA * alive * 255), SOOT), null, 0);
            if (glow > 0 && alive > 0)
                glowing.submitModel(model, runeState, poseStack, GLOW_TYPE, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        ARGB.white(Mth.clamp(glow, 0, 1) * alive), null, 0);
        }
    }

    private static Identifier echo(String gift)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/precentor_echo_" + gift + ".png");
    }

    /** Where a rune sits on the figure, x, y and z in its model's units. */
    public static float[] runeSlot(int slot)
    {
        return RUNE_SLOTS[slot];
    }

    /** How far before the figure a rune lies over the robe's strips at that height, clear of their flare and sway. */
    private static float strand(float y)
    {
        return -3.75F - 0.05F * (y - 15);
    }

    private static float smooth(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
