package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BipedArms;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.Wounds;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.abomination.graven.HideRules;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a creature with the body its design and seed lay out, baked once per design and kept until the client changes level, each form painted on its
 * own sheet and each bottled blood with its veins over it.
 * <p>
 * Ichor's veins glow: an {@code eyes} pass over the whole body whose texture is clear but for the veins. {@code eyes} blends translucent in 26.3, so the
 * pulse goes in the alpha and the gold stays whole, over the sheet's own gold veins so a dim beat never greys them. One more model pass a creature of Ichor.
 */
public class AbominationRender extends MobRenderer<Abomination, AbominationRenderState, AbominationModel>
{
    // A form's skins lie in its own namespace: <path>.png for the maker's blood, <path>_<blood>.png for the others, and wounds/<path>_<stage>.png
    private static final Map<FrameForm, Map<BloodTier, Identifier>> TEXTURES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<FrameForm, Identifier[]>               WOUNDS   = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Identifier[]                               PATCHES  = new Identifier[Wounds.DEEPEST + 1];

    private static Map<BloodTier, Identifier> skins(FrameForm form)
    {
        return TEXTURES.computeIfAbsent(form, key ->
        {
            var byBlood = new EnumMap<BloodTier, Identifier>(BloodTier.class);
            for (var blood : BloodTier.values())
                byBlood.put(blood, key.texture(key.id().getPath() + (blood == BloodTier.MAKER ? "" : "_" + blood.getSerializedName()) + ".png"));
            return byBlood;
        });
    }

    private static Identifier[] wounds(FrameForm form)
    {
        return WOUNDS.computeIfAbsent(form, key ->
        {
            var stages = new Identifier[Wounds.DEEPEST + 1];
            for (int stage = 1; stage <= Wounds.DEEPEST; stage++)
                stages[stage] = key.texture("wounds/" + key.id().getPath() + "_" + stage + ".png");
            return stages;
        });
    }

    static
    {
        for (int stage = 1; stage <= Wounds.DEEPEST; stage++)
            PATCHES[stage] = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/wounds/metal_patched_" + stage + ".png");
    }

    /** A Wraith's eyes, a dim violet deep in their sockets, lit whatever its blood and out of phase too. */
    private static final RenderType WRAITH_EYES = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/wraith_glow.png"));
    /** In blocks, how far to its side a Wraith slips as a blow goes through it. */
    private static final double SLIP_SHIFT = 0.7;

    public static final RenderType ICHOR_GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/ichor_glow.png"));
    /** Ichor's gold, and how its veins pulse: ticks a beat, and the share of the glow left at its lowest. */
    private static final int   ICHOR_COLOR = 0xF2C24E;
    private static final float PULSE_TICKS = 70;
    private static final float PULSE_FLOOR = 0.35F;

    /**
     * A Graven Mark's cuts in the hide, one sheet per mark so marks never share a cut, and their glow, white so each takes its element's colour. The glow is
     * an {@code eyes} pass like Ichor's, so its unlit texels are clear and it breathes through its alpha, slower and fainter than Ichor's veins.
     */
    private static final Identifier[] GRAVEN      = new Identifier[HideRules.room(FrameSize.LARGE)];
    private static final RenderType[] GRAVEN_GLOW = new RenderType[GRAVEN.length];
    private static final float        GRAVEN_BREATH_TICKS = 110;
    private static final float        GRAVEN_FLOOR        = 0.45F;
    private static final float        GRAVEN_PEAK         = 0.9F;

    static
    {
        for (int mark = 0; mark < GRAVEN.length; mark++)
        {
            GRAVEN[mark] = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graven/graven_" + (mark + 1) + ".png");
            GRAVEN_GLOW[mark] = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graven/graven_glow_" + (mark + 1) + ".png"));
        }
    }

    /** Bodies baked so far, by packed design and seed. */
    private static final Map<Key, AbominationModel> MODELS = new HashMap<>();

    private record Key(int design, long parts, long seed, long graft)
    {
    }

    /** Graft growths baked so far, by the same keys; empty for a body growing none. */
    private static final Map<Key, java.util.Optional<AbominationModel>> GROWTHS = new HashMap<>();
    /** The graft sheet, its growth region painted pale so a strain's feed tints it, and the veins a root graft shows under the hide. */
    public static final Identifier GRAFT_SHEET = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graft/growth.png");
    public static final Identifier ROOT_VEINS  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graft/root_veins.png");
    /** In flesh the growth is sinew and knotted meat of its own colours, and the veins stand dark and raised against the red hide. */
    public static final Identifier GRAFT_SHEET_FLESH = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graft/growth_flesh.png");
    public static final Identifier ROOT_VEINS_FLESH  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/graft/root_veins_flesh.png");
    /** How much of its strain's colour a flesh graft keeps, washed toward white so the meat's own colour leads. */
    private static final float FLESH_TINT_WASH = 0.7F;
    /** How far a root graft's veins are washed toward white from their strain's colour. */
    private static final float VEIN_WASH = 0.55F;

    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) ->
        {
            MODELS.clear();
            GROWTHS.clear();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            MODELS.clear();
            GROWTHS.clear();
        }));
    }

    private final ItemModelResolver itemModelResolver;

    public AbominationRender(EntityRendererProvider.Context context, FrameSize size)
    {
        super(context, model(new AbominationDesign(size, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 0)), switch (size)
        {
            case SMALL -> 0.4F;
            case MEDIUM -> 0.6F;
            case LARGE -> 0.9F;
        });
        itemModelResolver = context.getItemModelResolver();
        // Only an upright body ever holds anything
        // What an upright Wraith holds goes out of phase with it
        addLayer(new ItemInHandLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (state.presence > 0.6F)
                    super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
            }
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible || state.design == null)
                    return;
                submitEyes(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
                if (state.design.blood() == BloodTier.ICHOR)
                    submitGlow(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
            }
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                // Out of phase it is only the shape of itself, its hide too faint to bear marks
                if (state.design == null || state.presence < 1)
                    return;
                if (state.wounds > 0)
                    coloredCutoutModelCopyLayerRender(getParentModel(), wounds(state.design.form())[state.wounds], poseStack, collector, lightCoords,
                            state, -1, 1);
                if (state.patched > 0 && state.design.form() == FrameForm.METAL)
                    coloredCutoutModelCopyLayerRender(getParentModel(), PATCHES[state.patched], poseStack, collector, lightCoords, state, -1, 2);
            }
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (!state.isInvisible)
                    submitGraft(getParentModel(), state, poseStack, collector, lightCoords);
            }
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (state.design == null || state.isInvisible || state.presence < 1)
                    return;
                // The cuts over the wounds, then their glow over the cuts
                for (int mark = 0; mark < state.graven.length && mark < GRAVEN.length; mark++)
                    coloredCutoutModelCopyLayerRender(getParentModel(), GRAVEN[mark], poseStack, collector, lightCoords, state, -1, 3);
                submitGravenGlow(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
            }
        });
    }

    /** Lights a Wraith's eyes on a body already posed; nothing for any other form. */
    public static void submitEyes(AbominationModel model, AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                  int outlineColor)
    {
        if (state.design != null && state.design.form() == FrameForm.WRAITH)
            collector.order(1).submitModel(model, state, poseStack, WRAITH_EYES, lightCoords, OverlayTexture.NO_OVERLAY, -1, null, outlineColor);
    }

    /** Lays Ichor's glowing veins over a body already posed, pulsing on its own beat. */
    public static void submitGlow(AbominationModel model, AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                  int outlineColor)
    {
        float phase = state.design == null ? 0 : (state.design.seed() & 0xFF) / 255F;
        float beat = 0.5F + 0.5F * Mth.sin((state.ageInTicks / PULSE_TICKS + phase) * Mth.TWO_PI);
        float alpha = PULSE_FLOOR + (1 - PULSE_FLOOR) * beat * beat;
        collector.order(1).submitModel(model, state, poseStack, ICHOR_GLOW, lightCoords, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(alpha * 255), ICHOR_COLOR), null, outlineColor);
    }

    /** Lights the grooves of each Graven Mark cut into a body already posed, in its element's colour. */
    public static void submitGravenGlow(AbominationModel model, AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                    int outlineColor)
    {
        float phase = state.design == null ? 0 : ((state.design.seed() >> 8) & 0xFF) / 255F;
        for (int mark = 0; mark < state.graven.length && mark < GRAVEN.length; mark++)
        {
            // Each mark breathes a third of a beat after the one before
            float beat = 0.5F + 0.5F * Mth.sin((state.ageInTicks / GRAVEN_BREATH_TICKS + phase + mark / 3F) * Mth.TWO_PI);
            float alpha = GRAVEN_FLOOR + (GRAVEN_PEAK - GRAVEN_FLOOR) * beat;
            collector.order(4).submitModel(model, state, poseStack, GRAVEN_GLOW[mark], lightCoords, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(alpha * 255), state.graven[mark]), null, outlineColor);
        }
    }

    /** The colour of each mark cut into the creature's hide, by its element. */
    public static int[] gravenColours(Abomination abomination)
    {
        var marks = GravenHide.shown(abomination);
        var colours = new int[marks.size()];
        for (int i = 0; i < colours.length; i++)
            colours[i] = marks.get(i).single(GlyphRole.ELEMENT).map(RuneCasting::rgb).orElse(0xFFFFFF);
        return colours;
    }

    public static AbominationModel model(AbominationDesign design)
    {
        return MODELS.computeIfAbsent(key(design), key -> AbominationModel.of(design));
    }

    /** The growth of the design's graft, or null for a body growing none. */
    public static @org.jspecify.annotations.Nullable AbominationModel growth(AbominationDesign design)
    {
        if (design.graft() == null)
            return null;
        return GROWTHS.computeIfAbsent(key(design), key -> java.util.Optional.ofNullable(AbominationModel.growthOf(design))).orElse(null);
    }

    private static Key key(AbominationDesign design)
    {
        return new Key(design.pack(), design.partBits(), design.seed(), design.graftBits());
    }

    /** Draws a graft's growth over a body already posed, tinted by its strain's feed, and a root graft's veins under its hide. */
    public static void submitGraft(AbominationModel body, AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords)
    {
        submitGraft(body, state, poseStack, collector, lightCoords, net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(state, 0),
                0xFFFFFFFF, state.outlineColor);
    }

    /**
     * Draws a graft's growth and veins over a body posed outside a living thing's renderer, as in a jar, a cabbage or the organ's knitting: with the
     * overlay given, every tint darkened by the shade, as the body is.
     */
    public static void submitGraft(AbominationModel body, AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                   int overlayCoords, int shade, int outlineColor)
    {
        var graft = state.design == null ? null : state.design.graft();
        if (graft == null)
            return;
        boolean flesh = state.design.form().kind() == net.voxelindustry.voidheart.common.content.abomination.BuiltInForm.FLESH;
        int fed = net.voxelindustry.voidheart.client.glebe.GlebeTints.feed(graft.expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.FEED));
        int tint = ARGB.multiply(flesh ? ARGB.srgbLerp(FLESH_TINT_WASH, fed, 0xFFFFFFFF) : fed, shade);
        // Veins show pale through the hide, their strain's colour washed toward white so they read on any skin
        if (graft.expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.HABIT) == net.voxelindustry.voidheart.common.content.glebe.Allele.ROOT)
            collector.order(5).submitModel(body, state, poseStack, RenderTypes.entityCutout(flesh ? ROOT_VEINS_FLESH : ROOT_VEINS), lightCoords,
                    overlayCoords, flesh ? shade : ARGB.multiply(ARGB.srgbLerp(VEIN_WASH, tint, 0xFFFFFFFF), shade), null, outlineColor);
        var growth = growth(state.design);
        if (growth != null)
            collector.order(5).submitModel(growth, state, poseStack, RenderTypes.entityCutout(flesh ? GRAFT_SHEET_FLESH : GRAFT_SHEET), lightCoords,
                    overlayCoords, tint, null, outlineColor);
    }

    @Override
    public AbominationRenderState createRenderState()
    {
        return new AbominationRenderState();
    }

    @Override
    public void extractRenderState(Abomination abomination, AbominationRenderState state, float partialTicks)
    {
        super.extractRenderState(abomination, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(abomination, state, itemModelResolver, partialTicks);
        state.design = abomination.design();
        boolean bow = BipedArms.isBow(abomination.getMainHandItem());
        state.attackTime = abomination.getSwingAnimation(partialTicks);
        state.guarding = abomination.isUsingItem() && abomination.getUsedItemHand() == InteractionHand.OFF_HAND;
        // A foe too near to shoot is struck with the bow, or met with the shield
        state.aiming = bow && !state.guarding && state.attackTime <= 0 && (abomination.isUsingItem() || abomination.isAggressive());
        state.ready = abomination.isAggressive() && !bow && !abomination.getMainHandItem().isEmpty();
        state.wingSpread = abomination.wingSpread(partialTicks);
        state.ramming = abomination.isRamming();
        state.bellow = abomination.bellow(partialTicks);
        state.wounds = Wounds.stage(abomination.getHealth(), abomination.getMaxHealth());
        state.patched = abomination.patched();
        state.presence = abomination.wraith().presence(partialTicks);
        state.slip = abomination.wraith().shift(partialTicks);
        state.graven = gravenColours(abomination);
        state.bristle = abomination.hurtTime <= 0 || abomination.hurtDuration <= 0 ? 0
                : Math.clamp((abomination.hurtTime - partialTicks) / abomination.hurtDuration, 0, 1);
    }

    @Override
    public void submit(AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        // Each submission carries the model it was handed, so the next creature's body never poses this one's
        if (state.design != null)
            model = model(state.design);
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(AbominationRenderState state)
    {
        return state.design == null ? texture(FrameForm.FLESH, BloodTier.MAKER) : texture(state.design.form(), state.design.blood());
    }

    @Override
    protected @Nullable RenderType getRenderType(AbominationRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing)
    {
        return state.presence < 1 && isBodyVisible ? RenderTypes.entityTranslucentCull(getTextureLocation(state))
                : super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
    }

    @Override
    protected int getModelTint(AbominationRenderState state)
    {
        return state.presence < 1 ? ARGB.white(Mth.floor(state.presence * 255)) : super.getModelTint(state);
    }

    @Override
    protected float getShadowRadius(AbominationRenderState state)
    {
        return super.getShadowRadius(state) * state.presence;
    }

    @Override
    public Vec3 getRenderOffset(AbominationRenderState state)
    {
        if (state.slip == 0)
            return super.getRenderOffset(state);
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        return super.getRenderOffset(state).add(Mth.cos(yaw) * state.slip * SLIP_SHIFT, 0, Mth.sin(yaw) * state.slip * SLIP_SHIFT);
    }

    public static Identifier texture(FrameForm form, BloodTier blood)
    {
        return skins(form).get(blood);
    }
}
