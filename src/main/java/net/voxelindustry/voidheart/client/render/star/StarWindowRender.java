package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import org.jspecify.annotations.Nullable;

/**
 * The star a nursery opens onto, seen in a window of a screen from right over its glass, north upward. The window is a piece of that glass, so an eye that
 * moves sees the star shift against the dark as it would through the mouth.
 */
public final class StarWindowRender extends PictureInPictureRenderer<StarWindowRender.State>
{
    /** How high over the glass the eye stands, in blocks. */
    private static final float EYE_HIGH = 6;

    /** What is shown in one window, following its star from when it is first looked at. */
    public static final class Window
    {
        private final StarMouthRender.Shown seen = new StarMouthRender.Shown();

        /**
         * @param driftX    how far from over its middle the eye stands, east and south, in blocks
         * @param blockSize how many screen units a block of the glass takes
         */
        public State look(KindlingLanceTile lance, float partialTicks, float driftX, float driftZ, float blockSize, int x0, int y0, int x1, int y1)
        {
            double time = GameClock.exact(lance.getLevel().getGameTime(), partialTicks);
            seen.follow(lance.look(), lance.isBeaming(), lance::pouring, lance::pouringWidth, time);
            float flareAge = lance.flaredAt() == Long.MIN_VALUE ? -1 : Math.max(0, (float) (time - lance.flaredAt()));
            var view = new MouthView(seen, lance.look(), lance.starOwner(), time, new Vec3(driftX, EYE_HIGH, driftZ), flareAge, 0);
            return new State(view, blockSize, x0, y0, x1, y1, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, null));
        }
    }

    public record State(MouthView view, float blockSize, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState
    {
        @Override
        public float scale()
        {
            return blockSize;
        }

        @Override
        public @Nullable ScreenRectangle scissorArea()
        {
            return null;
        }
    }

    @Override
    public Class<State> getRenderStateClass()
    {
        return State.class;
    }

    @Override
    protected String getTextureLabel()
    {
        return "voidheart star";
    }

    @Override
    protected float getTranslateY(int height, int guiScale)
    {
        return height / 2F;
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        // The glass faces the viewer, south down the screen
        poseStack.rotate(Axis.XP.rotationDegrees(-90));
        state.view().under(poseStack, collector, (state.x1() - state.x0()) / state.blockSize() / 2, (state.y1() - state.y0()) / state.blockSize() / 2, true);
    }
}
