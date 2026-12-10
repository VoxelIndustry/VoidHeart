package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a creature with the body its design and seed lay out, baked once per design and kept until the client changes level, each form painted on its
 * own sheet.
 */
public class AbominationRender extends MobRenderer<Abomination, AbominationRenderState, AbominationModel>
{
    private static final Map<FrameForm, Identifier> TEXTURES = new EnumMap<>(FrameForm.class);

    static
    {
        for (var form : FrameForm.values())
            TEXTURES.put(form, Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/" + form.getSerializedName() + ".png"));
    }

    /** Bodies baked so far, by packed design and seed. */
    private static final Map<Key, AbominationModel> MODELS = new HashMap<>();

    private record Key(int design, long seed)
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
    }

    public static AbominationModel model(AbominationDesign design)
    {
        return MODELS.computeIfAbsent(new Key(design.pack(), design.seed()), key -> AbominationModel.of(design));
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
        return texture(state.design == null ? FrameForm.FLESH : state.design.form());
    }

    public static Identifier texture(FrameForm form)
    {
        return TEXTURES.get(form);
    }
}
