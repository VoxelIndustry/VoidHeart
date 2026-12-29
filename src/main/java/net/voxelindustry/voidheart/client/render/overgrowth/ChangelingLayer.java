package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.sheep.SheepFurModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.PigVariant;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.glebe.GraftedStem;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Changeling: its host asleep on its feet, head hanging and eyes shut under pale roots, and the plant rooted in its nape doing the looking for it. The
 * host keeps its own model and hide; over them go a skin of roots, the strain's stem, and a bud that turns where the creature really looks.
 */
public final class ChangelingLayer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M>
{
    /**
     * Where a host is rooted, in its model's pixels, half its back's width and how far that runs on behind, how far back its stem bends, and how far its
     * head hangs, in degrees. On its knees it is tipped ahead so
     * many degrees over a point so far behind its middle, and lowered so many pixels. Lain down in an Espalier's arm it is
     * sunk onto its legs by so many.
     */
    enum Host
    {
        COW(0, 2.5F, -5, 6, 15, 0, 42, 21, 7, 0, 10),
        SHEEP(0, 6.5F, -5, 4, 13, 0, 42, 21, 7, 0, 10),
        PIG(0, 10.5F, -5, 5, 13, 0, 32, 17, 7, 0, 4),
        VILLAGER(0, 2, 3, 4, 10, 3.5F, 34, 8, 0, 8, 10),
        ZOMBIE(0, 2, 2, 4, 10, 3.5F, 34, 8, 0, 8, 10);

        final float x, y, z, half, behind, back, droop, tipped, over, lowered, sunk;

        Host(float x, float y, float z, float half, float behind, float back, float droop, float tipped, float over, float lowered, float sunk)
        {
            this.sunk = sunk;
            this.tipped = tipped;
            this.over = over;
            this.lowered = lowered;
            this.x = x;
            this.y = y;
            this.z = z;
            this.half = half;
            this.behind = behind;
            this.back = back;
            this.droop = droop;
        }

        static @Nullable Host of(EntityType<?> type)
        {
            return HOSTS.get(type);
        }

        boolean upright()
        {
            return this == VILLAGER || this == ZOMBIE;
        }
    }

    private static final Map<EntityType<?>, Host> HOSTS = Map.of(EntityTypes.COW, Host.COW, EntityTypes.SHEEP, Host.SHEEP, EntityTypes.PIG, Host.PIG,
            EntityTypes.VILLAGER, Host.VILLAGER, EntityTypes.ZOMBIE, Host.ZOMBIE);

    /** What a Changeling's graft is drawn from, and where the creature really looks, its own head having been let hang, and whether it is an Espalier's crown. */
    record Look(Host host, ChangelingGraft graft, float yaw, float pitch, ChangelingMotion motion, float sway, boolean crown)
    {
    }

    public static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "voidheart:changeling");

    private static final float PX = 1 / 16F;
    private static final Identifier BUD      = texture("changeling_bud");
    private static final RenderType BUD_TYPE = RenderTypes.entityCutout(BUD);
    private static final RenderType WITHERED_TYPE = RenderTypes.entityCutout(texture("changeling_bud_withered"));
    private static final Map<Host, Identifier> ROOTS = new EnumMap<>(Host.class);
    private static final Identifier FLEECE_ROOTS = texture("changeling_sheep_fleece_roots");

    static
    {
        for (var host : Host.values())
            ROOTS.put(host, texture("changeling_" + name(host) + "_roots"));
    }

    private static final RenderType EYE_TYPE = RenderTypes.eyes(texture("changeling_bud_glow"));

    /** How far a sleeping head lolls to one side at most, in degrees. */
    private static final float LOLL = 16;

    /** How far its head swings with each step, in degrees, and how long after the step, in the walk's own measure. */
    private static final float NODS = 9, SWINGS = 12;
    private static final float LAGS = 1.6F;
    private static final float WALK = 0.6662F;
    /** How far a stem sways as it stands and as it walks, in degrees. */
    private static final float SWAYS = 2, SWAYS_WALKING = 7;
    /** How much of the sway what it yields swings by, against it, and how far a strike flings that, in degrees. */
    private static final float SWINGS_HUNG = -1.2F, FLUNG = 30;
    /** How far a slumped stem lies over, how much further as it falls, and how far down and out it then drops, in degrees and pixels. */
    private static final float SLUMPS = 66, FALLS = 34;
    private static final float DROPS_DOWN = 15, DROPS_OUT = 7;
    /** What a cut plant's living colours dull to before its withered ones take over, and what those start from. */
    private static final int DULLED = 0xFFB49A62, DARKENED = 0xFFA89678;
    /** How far a host's legs are folded on its knees, on all fours and upright, in radians. */
    private static final float FOLDS = 1.75F, FOLDS_UPRIGHT = 1.45F;
    /** How far legs are folded under one lying down, fore and hind, and lie out ahead of one sitting, in radians, and how far aside hind ones lie, in pixels. */
    private static final float LIES_FORE = 1.5F, LIES_HIND = -1.42F, SITS = -1.38F, SITS_APART = 0.24F, HAUNCHES = 1.5F;
    /** How much of its droop the head of one lying keeps, and how much larger its strain grows on it. */
    private static final float LIES_DROOP = 0.6F, THRIVES = 0.45F;
    /** How far a zombie's arms swing as it is walked, in radians, and hang ahead of it. */
    private static final float ARMS_SWING = 0.3F, ARMS_HANG = 0.08F;
    /** How much further out than its hide a sheep's fleece lies, and a breastplate than a zombie's shirt, in pixels. */
    private static final float FLEECE = 1.75F, BREASTPLATE = 1;

    /** How far off a bud's axis its petals are hinged, and how far ahead of where it turns, in pixels. */
    private static final float HINGE_OUT = 2.5F, HINGE_AHEAD = 0.5F;
    /** Over a villager's robe, which its own layers lay over it. */
    private static final int OVER_CLOTHES = 5;

    /** How far a bud may turn from the way its host faces, in degrees. */
    private static final float TURNS = 100;

    private final Host host;
    private final ChangelingBudModel bud;
    /** What a sheep's roots are laid over its fleece by, null for any other host. */
    private final @Nullable SheepFurModel fleece;

    private ChangelingLayer(RenderLayerParent<S, M> parent, Host host, ModelPart root, EntityModelSet models)
    {
        super(parent);
        this.host = host;
        fleece = host == Host.SHEEP ? new SheepFurModel(models.bakeLayer(ModelLayers.SHEEP_WOOL)) : null;
        bud = new ChangelingBudModel(root);
    }

    /** The layer for a kind of creature, or null for one no strain takes. */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static @Nullable ChangelingLayer<?, ?> of(EntityType<?> type, LivingEntityRenderer<?, ?, ?> renderer, ModelPart root, EntityModelSet models)
    {
        var host = Host.of(type);
        return host == null ? null : new ChangelingLayer(renderer, host, root, models);
    }

    /** Lets a Changeling's head hang, keeping where it really looks for its bud. */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTicks)
    {
        var host = Host.of(entity.getType());
        var graft = host == null || state.isBaby ? null : entity.getAttached(ChangelingGraft.GRAFT);
        if (graft == null)
        {
            state.setData(LOOK, null);
            SleepwalkerLook.extract(entity, state, host == null ? 0 : host.droop, partialTicks);
            return;
        }
        long now = entity.level().getGameTime();
        // What rides a creature is turned with it, but a tree lays its hosts as it likes
        if (graft.borne())
            state.bodyRot = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
        // The client's time may trail the server's a little
        hang(state, host, graft, (float) Math.max(GameClock.exact(now, partialTicks) - graft.since(), 0), GameClock.looping(now, partialTicks),
                entity.getVehicle() instanceof Espalier tree && tree.crowned(entity));
    }

    /** One in a picture, which is worked out from its time alone. */
    public static void stage(EntityType<?> type, LivingEntityRenderState state, ChangelingGraft graft, float ticks, float time)
    {
        var host = Host.of(type);
        if (host != null)
            hang(state, host, graft, ticks, time, false);
    }

    /** @param ticks since its mood turned, and {@code time} what it sways by */
    private static void hang(LivingEntityRenderState state, Host host, ChangelingGraft graft, float ticks, float time, boolean crown)
    {
        SleepwalkerLook.none(state);
        var motion = ChangelingMotion.of(graft.from(), graft.mood(), ticks);
        float step = state.walkAnimationPos * WALK - LAGS;
        float pace = Math.min(state.walkAnimationSpeed, 1);
        float sway = Mth.sin(time * 0.05F + graft.seed() % 64) * SWAYS + Mth.sin(step) * SWAYS_WALKING * pace;
        state.setData(LOOK, new Look(host, graft, state.yRot, state.xRot, motion, sway, crown));
        float hangs = 1 - motion.fall().woken();
        state.xRot = Mth.lerp(hangs, state.xRot, host.droop * Mth.lerp(motion.lies(), 1, LIES_DROOP) + spread(graft.seed(), 3) * 5 - host.tipped * motion.kneels() + Mth.sin(step * 2) * NODS * pace);
        state.yRot = Mth.lerp(hangs, state.yRot, spread(graft.seed(), 7) * LOLL + Mth.sin(step) * SWINGS * pace);
    }

    /** A sheep's head follows only its grazing, so where it hangs is told as that. */
    public static void graze(SheepRenderState state)
    {
        if (state.getData(LOOK) == null && SleepwalkerLook.hangs(state) == 0)
            return;
        state.headEatAngleScale = state.xRot * Mth.DEG_TO_RAD;
        state.headEatPositionScale = 0;
    }

    /** Tips a kneeling host ahead and lowers it, everything on it along, once it has been turned the way it faces. */
    public static void tip(LivingEntityRenderState state, PoseStack poseStack)
    {
        var look = state.getData(LOOK);
        if (look == null)
            SleepwalkerLook.lay(state, poseStack);
        if (look != null && look.motion.lies() > 0)
            poseStack.translate(0, -look.host.sunk * PX * look.motion.lies(), 0);
        if (look == null || look.motion.kneels() <= 0)
            return;
        var host = look.host;
        float kneels = look.motion.kneels();
        poseStack.translate(0, -host.lowered * PX * kneels, host.over * PX);
        poseStack.rotate(Axis.XP.rotationDegrees(-host.tipped * kneels));
        poseStack.translate(0, 0, -host.over * PX);
    }

    /** Folds the front legs of a host kneeling on all fours under it, its hind ones staying upright as it tips. */
    public static void foldOnAllFours(LivingEntityRenderState state, ModelPart rightFront, ModelPart leftFront, ModelPart rightHind, ModelPart leftHind)
    {
        var look = state.getData(LOOK);
        if (look != null && look.motion.lies() > 0)
        {
            float lies = look.motion.lies();
            rightFront.xRot = Mth.lerp(lies, rightFront.xRot, LIES_FORE);
            leftFront.xRot = Mth.lerp(lies, leftFront.xRot, LIES_FORE - 0.1F);
            for (var hind : new ModelPart[] { rightHind, leftHind })
            {
                hind.xRot = Mth.lerp(lies, hind.xRot, LIES_HIND);
                hind.x += Math.signum(hind.x) * HAUNCHES * lies;
                hind.y -= HAUNCHES * 0.4F * lies;
            }
        }
        if (look == null || look.motion.kneels() <= 0)
            return;
        float kneels = look.motion.kneels();
        rightFront.xRot = Mth.lerp(kneels, rightFront.xRot, FOLDS);
        leftFront.xRot = Mth.lerp(kneels, leftFront.xRot, FOLDS - 0.12F);
        for (var hind : new ModelPart[] { rightHind, leftHind })
            hind.xRot = Mth.lerp(kneels, hind.xRot, -look.host.tipped * Mth.DEG_TO_RAD);
    }

    /** Lays the legs of a host kneeling upright out behind it. */
    public static void foldUpright(LivingEntityRenderState state, ModelPart right, ModelPart left)
    {
        var look = state.getData(LOOK);
        if (look != null && look.motion.lies() > 0)
        {
            float lies = look.motion.lies();
            right.xRot = Mth.lerp(lies, right.xRot, SITS);
            left.xRot = Mth.lerp(lies, left.xRot, SITS + 0.12F);
            right.yRot = Mth.lerp(lies, right.yRot, SITS_APART);
            left.yRot = Mth.lerp(lies, left.yRot, -SITS_APART);
        }
        if (look == null || look.motion.kneels() <= 0)
            return;
        right.xRot = Mth.lerp(look.motion.kneels(), right.xRot, FOLDS_UPRIGHT);
        left.xRot = Mth.lerp(look.motion.kneels(), left.xRot, FOLDS_UPRIGHT);
    }

    /** Lets a sleeping zombie's arms hang at its sides, which come up before it again as it wakes. */
    public static void hangArms(LivingEntityRenderState state, ModelPart right, ModelPart left)
    {
        var look = state.getData(LOOK);
        if (look == null && SleepwalkerLook.hangs(state) == 0)
            return;
        float hangs = look == null ? SleepwalkerLook.hangs(state) : 1 - look.motion.fall().woken();
        float swings = Mth.sin(state.walkAnimationPos * WALK - LAGS) * ARMS_SWING * Math.min(state.walkAnimationSpeed, 1);
        float tipped = look == null ? 0 : look.host.tipped * look.motion.kneels() * Mth.DEG_TO_RAD;
        right.xRot = Mth.lerp(hangs, right.xRot, -ARMS_HANG - tipped + swings);
        left.xRot = Mth.lerp(hangs, left.xRot, -ARMS_HANG - tipped - swings);
        right.yRot = Mth.lerp(hangs, right.yRot, 0);
        left.yRot = Mth.lerp(hangs, left.yRot, 0);
    }

    /** From -1 to 1, the same for a seed each time. */
    private static float spread(int seed, int salt)
    {
        return (Mth.murmurHash3Mixer(seed * 31 + salt) & 0xFFFF) / 32767.5F - 1;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot)
    {
        var look = state.getData(LOOK);
        if (look == null && SleepwalkerLook.shut(state) && !state.isInvisible)
            shut(poseStack, collector, light, LivingEntityRenderer.getOverlayCoords(state, 0), state);
        if (look == null || state.isInvisible)
            return;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        var motion = look.motion;
        var fall = motion.fall();
        boolean withered = fall.browned() > 0.5F;
        int tint = withered ? ARGB.srgbLerp(fall.browned() * 2 - 1, DARKENED, -1) : ARGB.srgbLerp(fall.browned() * 2, -1, DULLED);
        var budType = withered ? WITHERED_TYPE : BUD_TYPE;
        boolean fleeced = fleece != null && state instanceof SheepRenderState sheep && !sheep.isSheared;
        if (fall.rooted() > 0)
        {
            roots(getParentModel(), state, ROOTS.get(host), poseStack, collector, light, overlay, fall.rooted(), tint);
            if (fleeced)
                roots(fleece, (SheepRenderState) state, FLEECE_ROOTS, poseStack, collector, light, overlay, fall.rooted(), tint);
        }
        if (fall.shut())
            shut(poseStack, collector, light, overlay, state);

        var graft = look.graft;
        var plant = ChangelingPlant.of(graft.strain(), graft.seed(), new GraftedStem.Perch(host.half + (fleeced ? FLEECE : 0), host.behind, host.back, host.upright()),
                withered);
        float side = spread(graft.seed(), 13) < 0 ? -1 : 1;
        poseStack.pushPose();
        boolean plated = host == Host.ZOMBIE && state instanceof HumanoidRenderState worn && !worn.chestEquipment.isEmpty();
        poseStack.translate(host.x * PX, (host.y - (fleeced ? FLEECE : 0)) * PX, (host.z + (plated ? BREASTPLATE : 0)) * PX);

        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(spread(graft.seed(), 11) * 30));
        if (host.upright())
            poseStack.rotate(Axis.XP.rotationDegrees(-75));
        // What is left of it shrinks back into the hide
        float left = 0.4F + 0.6F * fall.rooted();
        poseStack.scale(left, left, left);
        collector.submitModelPart(bud.collar, poseStack, budType, light, overlay, null, tint);
        poseStack.popPose();

        if (fall.rooted() > 0)
        {
            for (var piece : plant.hung)
            {
                if (piece.stays())
                    hung(poseStack, collector, piece, look.sway * SWINGS_HUNG, 0, fall.rooted(), light, overlay, tint);
            }
        }
        if (fall.rooted() > 0 && !plant.bed.isEmpty())
        {
            poseStack.pushPose();
            // A plant's up is a model's down, and its ahead a model's behind, but an upright host's back is a wall
            poseStack.rotate(Axis.XP.rotationDegrees(host.upright() ? 90 : 180));
            poseStack.scale(fall.rooted(), fall.rooted(), fall.rooted());
            plant(poseStack, collector, plant.bed, light, overlay, tint);
            poseStack.popPose();
        }

        // A crown's strain is the neck its tree's eye stands on, and is seen to grow of it only once it hangs down
        float shows = look.crown ? 1 - motion.lies() * (1 - motion.slump()) : 1;
        if (shows <= 0)
        {
            poseStack.popPose();
            return;
        }
        var manner = plant.manner;
        float leans = motion.leans() + ChangelingMotion.LUNGES * motion.strike() * (manner.lashes() - 1);
        float longer = (1 + manner.stretches() * motion.strike()) * (1 + THRIVES * motion.lies()) * shows;
        poseStack.translate(side * DROPS_OUT * PX * fall.dropped(), DROPS_DOWN * PX * fall.dropped(), 0);
        float rolls = side * (SLUMPS * motion.slump() + FALLS * fall.dropped()) + look.sway * manner.sways() * (1 - motion.slump());
        poseStack.rotate(Axis.ZP.rotationDegrees(rolls));
        poseStack.rotate(Axis.XP.rotationDegrees(leans));

        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(180));
        poseStack.scale(longer, longer, longer);
        plant(poseStack, collector, plant.stem, light, overlay, tint);
        poseStack.popPose();

        // Straight down whichever way the stem lies, but for how they swing, and flung as it strikes
        for (var piece : plant.hung)
        {
            if (piece.stays())
                continue;
            poseStack.pushPose();
            poseStack.translate(piece.at()[0] * (longer - 1) * PX, -piece.at()[1] * (longer - 1) * PX, -piece.at()[2] * (longer - 1) * PX);
            hung(poseStack, collector, piece, look.sway * SWINGS_HUNG - rolls, -leans + motion.strike() * FLUNG, 1, light, overlay, tint);
            poseStack.popPose();
        }

        poseStack.translate(plant.tip[0] * longer * PX, -plant.tip[1] * longer * PX, -plant.tip[2] * longer * PX);
        poseStack.rotate(Axis.YP.rotationDegrees(Mth.clamp(look.yaw, -TURNS, TURNS) * motion.looks()));
        poseStack.rotate(Axis.XP.rotationDegrees(look.pitch * motion.looks() + motion.pitch() - leans));
        poseStack.translate(0, 0, motion.drawn() * PX);
        poseStack.scale(shows, shows, shows);
        bud(poseStack, collector, budType, light, overlay, motion, tint);
        poseStack.popPose();
    }

    private static void plant(PoseStack poseStack, SubmitNodeCollector collector, List<ChangelingPlant.Quad> quads, int light, int overlay, int tint)
    {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TextureAtlas.LOCATION_BLOCKS),
                (pose, buffer) -> ChangelingPlant.draw(quads, pose, buffer, light, overlay, tint));
    }

    /** One piece of what a plant yields, turned about where it hangs from. */
    private static void hung(PoseStack poseStack, SubmitNodeCollector collector, ChangelingPlant.Hung piece, float rolls, float leans, float scale, int light, int overlay,
            int tint)
    {
        poseStack.pushPose();
        poseStack.translate(piece.at()[0] * PX, -piece.at()[1] * PX, -piece.at()[2] * PX);
        poseStack.rotate(Axis.XP.rotationDegrees(leans));
        poseStack.rotate(Axis.ZP.rotationDegrees(rolls));
        poseStack.rotate(Axis.XP.rotationDegrees(180));
        poseStack.scale(scale, scale, scale);
        plant(poseStack, collector, piece.quads(), light, overlay, tint);
        poseStack.popPose();
    }

    private void bud(PoseStack poseStack, SubmitNodeCollector collector, RenderType budType, int light, int overlay, ChangelingMotion motion, int tint)
    {
        collector.submitModelPart(bud.cup, poseStack, budType, light, overlay, null, tint);
        collector.submitModelPart(bud.eye, poseStack, budType, light, overlay, null, tint);
        if (motion.fall() == ChangelingMotion.Fall.NONE && motion.lies() == 0)
            collector.order(1).submitModelPart(bud.eye, poseStack, EYE_TYPE, light, overlay, null);
        for (int i = 0; i < 4; i++)
        {
            poseStack.pushPose();
            poseStack.rotate(Axis.ZP.rotationDegrees(i * 90));
            poseStack.translate(0, -HINGE_OUT * PX, -HINGE_AHEAD * PX);
            poseStack.rotate(Axis.XP.rotationDegrees(-(i == 0 ? motion.lid() : motion.petals())));
            collector.submitModelPart(i == 0 ? bud.lid : bud.petal, poseStack, budType, light, overlay, null, tint);
            poseStack.popPose();
        }
    }

    private static <T extends LivingEntityRenderState> void roots(EntityModel<? super T> model, T state, Identifier roots, PoseStack poseStack,
            SubmitNodeCollector collector, int light, int overlay, float left, int tint)
    {
        collector.order(OVER_CLOTHES).submitModel(model, state, poseStack, left < 1 ? RenderTypes.entityTranslucent(roots) : RenderTypes.entityCutout(roots), light,
                overlay, ARGB.color(Math.round(left * 255), tint), null, state.outlineColor);
    }

    private void shut(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, S state)
    {
        collector.order(OVER_CLOTHES).submitModel(getParentModel(), state, poseStack, RenderTypes.entityCutout(lids(state)), light, overlay, -1, null, state.outlineColor);
    }

    /** The lids shut over its eyes, in each kind of cow's and pig's own colours. */
    private Identifier lids(S state)
    {
        return switch (host)
        {
            case COW -> texture("changeling_cow_lids_" + (state instanceof CowRenderState cow && cow.variant != null
                    ? cow.variant.modelAndTexture().model().getSerializedName().toLowerCase(Locale.ROOT) : "normal"));
            case PIG -> texture("changeling_pig_lids_" + (state instanceof PigRenderState pig ? kind(pig) : "temperate"));
            case SHEEP, VILLAGER, ZOMBIE -> texture("changeling_" + name(host) + "_lids");
        };
    }

    /** A warm pig has a temperate one's model, so only its hide tells it. */
    private static String kind(PigRenderState pig)
    {
        if (pig.variant == null)
            return "temperate";
        var hide = pig.variant.modelAndTexture();
        return hide.model() == PigVariant.ModelType.COLD ? "cold" : hide.asset().id().getPath().endsWith("warm") ? "warm" : "temperate";
    }

    private static String name(Host host)
    {
        return host.name().toLowerCase(Locale.ROOT);
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/overgrowth/" + name + ".png");
    }
}
