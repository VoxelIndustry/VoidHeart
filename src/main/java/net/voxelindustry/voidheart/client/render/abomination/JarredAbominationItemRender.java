package net.voxelindustry.voidheart.client.render.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The creature in a filled glass jar: its own body, shrunk to stand on the jar's floor, stirring in the hand and on the ground. Inventory slots keep what
 * they first drew, so there it stands still. The jar itself is the item's plain model, drawn over it.
 */
public class JarredAbominationItemRender implements SpecialModelRenderer<AbominationDesign>
{
    /** The room inside the glass, in blocks: what the body is shrunk to fit. */
    private static final float ROOM_WIDTH  = 0.52F;
    private static final float ROOM_HEIGHT = 0.6F;
    /** The jar's floor, a pixel of glass. */
    private static final float FLOOR       = 1 / 16F;
    /** Turned to look out of the faces an inventory shows, the north and east. */
    private static final float FACING      = -45;

    // Stirring: a slow shuffle, a turning head and a sway
    private static final float SHUFFLE_RATE  = 0.12F;
    private static final float SHUFFLE_SPEED = 0.18F;
    private static final float HEAD_TURN     = 25;
    private static final float HEAD_RATE     = 0.05F;
    private static final float SWAY          = 6;
    private static final float SWAY_RATE     = 0.035F;

    @Override
    public void submit(@Nullable AbominationDesign design, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords,
                       boolean hasFoil, int outlineColor)
    {
        if (design != null)
            submitInJar(design, poseStack, collector, lightCoords, overlayCoords, outlineColor, FACING, 1);
    }

    /**
     * A body standing on the floor of a jar whose model spans the block from the pose's origin, stirring, turned this many degrees and grown to this
     * share of its full size about its feet.
     */
    public static void submitInJar(AbominationDesign design, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords,
                                   int outlineColor, float turn, float grown)
    {
        var dimensions = Abomination.dimensionsOf(design);
        float scale = Math.min(ROOM_WIDTH / dimensions.width(), ROOM_HEIGHT / dimensions.height()) * grown;

        // Geometry is built later in the frame, so each jar poses a state of its own
        var state = new AbominationRenderState();
        state.design = design;
        float age = Util.getMillis() / 50F + (design.seed() & 0xFF);
        state.ageInTicks = age;
        state.walkAnimationPos = age * SHUFFLE_RATE;
        state.walkAnimationSpeed = SHUFFLE_SPEED * (0.5F + 0.5F * Mth.sin(age * 0.02F));
        state.yRot = Mth.sin(age * HEAD_RATE) * HEAD_TURN;
        state.xRot = 0;
        state.attackTime = 0;

        var model = AbominationRender.model(design);
        poseStack.pushPose();
        poseStack.translate(0.5F, FLOOR, 0.5F);
        poseStack.scale(scale, scale, scale);
        poseStack.rotate(Axis.YP.rotationDegrees(turn + Mth.sin(age * SWAY_RATE) * SWAY));
        // As a living thing's renderer stands its model, feet on the floor
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, model.renderType(AbominationRender.texture(design.form(), design.blood())), lightCoords, overlayCoords,
                -1, null, outlineColor);
        AbominationRender.submitGraft(model, state, poseStack, collector, lightCoords, overlayCoords, 0xFFFFFFFF, outlineColor);
        AbominationRender.submitEyes(model, state, poseStack, collector, lightCoords, outlineColor);
        if (design.blood() == BloodTier.ICHOR)
            AbominationRender.submitGlow(model, state, poseStack, collector, lightCoords, outlineColor);
        poseStack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        for (var x = 0; x < 2; x++)
            for (var y = 0; y < 2; y++)
                for (var z = 0; z < 2; z++)
                    output.accept(new Vector3f(x == 0 ? 0.2F : 0.8F, y == 0 ? 0 : 0.75F, z == 0 ? 0.2F : 0.8F));
    }

    @Override
    public @Nullable AbominationDesign extractArgument(ItemStack stack)
    {
        var jarred = GlassJarItem.jarred(stack);
        return jarred == null ? null : jarred.design();
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<AbominationDesign>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<AbominationDesign> bake(SpecialModelRenderer.BakingContext context)
        {
            return new JarredAbominationItemRender();
        }

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }
    }
}
