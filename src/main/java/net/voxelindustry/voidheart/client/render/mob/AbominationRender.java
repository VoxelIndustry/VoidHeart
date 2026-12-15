package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.Wounds;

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

    public static final RenderType ICHOR_GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/ichor_glow.png"));
    /** Ichor's gold, and how its veins pulse: ticks a beat, and the share of the glow left at its lowest. */
    private static final int   ICHOR_COLOR = 0xF2C24E;
    private static final float PULSE_TICKS = 70;
    private static final float PULSE_FLOOR = 0.35F;

    /** Bodies baked so far, by packed design and seed. */
    private static final Map<Key, AbominationModel> MODELS = new HashMap<>();

    private record Key(int design, long parts, long seed)
    {
    }

    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> MODELS.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(MODELS::clear));
    }

    public AbominationRender(EntityRendererProvider.Context context, FrameSize size)
    {
        super(context, model(new AbominationDesign(size, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 0)), switch (size)
        {
            case SMALL -> 0.4F;
            case MEDIUM -> 0.6F;
            case LARGE -> 0.9F;
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (!state.isInvisible && state.design != null && state.design.blood() == BloodTier.ICHOR)
                    submitGlow(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
            }
        });
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (state.design == null)
                    return;
                if (state.wounds > 0)
                    coloredCutoutModelCopyLayerRender(getParentModel(), wounds(state.design.form())[state.wounds], poseStack, collector, lightCoords,
                            state, -1, 1);
                if (state.patched > 0 && state.design.form() == FrameForm.METAL)
                    coloredCutoutModelCopyLayerRender(getParentModel(), PATCHES[state.patched], poseStack, collector, lightCoords, state, -1, 2);
            }
        });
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

    public static AbominationModel model(AbominationDesign design)
    {
        return MODELS.computeIfAbsent(new Key(design.pack(), design.partBits(), design.seed()), key -> AbominationModel.of(design));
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
        state.design = abomination.design();
        state.attackTime = abomination.getSwingAnimation(partialTicks);
        state.wingSpread = abomination.wingSpread(partialTicks);
        state.ramming = abomination.isRamming();
        state.wounds = Wounds.stage(abomination.getHealth(), abomination.getMaxHealth());
        state.patched = abomination.patched();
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

    public static Identifier texture(FrameForm form, BloodTier blood)
    {
        return skins(form).get(blood);
    }
}
