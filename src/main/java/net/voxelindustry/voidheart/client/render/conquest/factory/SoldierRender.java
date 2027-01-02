package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;

import java.util.List;
import java.util.Set;

/** Draws a soldier as an abomination of its design, going from hanging limp to standing as it comes to itself. */
public class SoldierRender extends MobRenderer<Soldier, AbominationRenderState, AbominationModel>
{
    private static final AbominationDesign PLAIN = new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.GUARDIAN, 0);
    private static final float SHADOW = 0.55F;

    private final ItemModelResolver items;

    public SoldierRender(EntityRendererProvider.Context context)
    {
        super(context, AbominationRender.model(PLAIN), SHADOW);
        items = context.getItemModelResolver();
        addLayer(new ItemInHandLayer<>(this));
        addLayer(new RenderLayer<>(this)
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AbominationRenderState state, float yRot, float xRot)
            {
                if (state.isInvisible || state.design == null)
                    return;
                AbominationRender.submitEyes(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
                if (state.design.blood() == BloodTier.ICHOR)
                    AbominationRender.submitGlow(getParentModel(), state, poseStack, collector, lightCoords, state.outlineColor);
                AbominationRender.submitGraft(getParentModel(), state, poseStack, collector, lightCoords);
            }
        });
    }

    @Override
    public AbominationRenderState createRenderState()
    {
        return new AbominationRenderState();
    }

    @Override
    public void extractRenderState(Soldier soldier, AbominationRenderState state, float partialTicks)
    {
        super.extractRenderState(soldier, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(soldier, state, items, partialTicks);
        state.design = soldier.design();
        float limp = soldier.limp(partialTicks);
        state.hang = PressWork.eased(limp);
        state.presents = PressWork.eased(soldier.presents(partialTicks));
        state.stamps = soldier.stamps(partialTicks);
    }

    @Override
    public void submit(AbominationRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        // Each submission carries the model it was handed, so the next one's body never poses this one's
        if (state.design != null)
            model = AbominationRender.model(state.design);
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(AbominationRenderState state)
    {
        var design = state.design == null ? PLAIN : state.design;
        return AbominationRender.texture(design.form(), design.blood());
    }
}
