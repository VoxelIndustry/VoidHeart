package net.voxelindustry.voidheart.client.render.star;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.star.StarBrush.Frame;
import net.voxelindustry.voidheart.common.content.star.litany.FangStrikePayload;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.client.render.star.StarBrush.PIXEL;

/**
 * A Stellar Fang's strike: a small cross of its star's light that opens and breaks up a frame a tick, facing the eye, and a few embers thrown on the way the
 * fang went. Cutouts at full light, about 32 quads for the {@value #LASTS} ticks each lasts.
 */
public final class FangStrikeRender
{
    private static final RenderType CROSS  = RenderTypes.entityCutout(StarBrush.texture("fang_strike"));
    private static final RenderType EMBERS = RenderTypes.entityCutout(StarBrush.texture("star_plasma"));

    private static final int    FRAMES      = 5;
    private static final int    LASTS       = 7;
    private static final float  CROSS_COOLS = 0.09F;
    /** How far toward the eye the cross stands from where the fang went in, so its foe's body doesn't cut it. */
    private static final double OFF         = 0.35;

    private static final int    EMBERS_LEAST = 4;
    private static final int    EMBERS_MORE  = 3;
    private static final double EMBER_SPEED  = 0.2;
    private static final double EMBER_ALONG  = 0.14;
    private static final double EMBER_FALLS  = 0.018;
    private static final float  EMBER_SHADE  = 0.85F;
    private static final float  EMBER_COOLS  = 0.1F;

    private record Strike(FangStrikePayload payload, long start, int seed)
    {
    }

    private static final List<Strike> STRIKES = new ArrayList<>();
    private static int                struck;

    private FangStrikeRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(FangStrikePayload.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null)
                STRIKES.add(new Strike(payload, level.getGameTime(), struck++));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(FangStrikeRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            var level = client.level;
            if (level == null)
                STRIKES.clear();
            else
                STRIKES.removeIf(strike -> level.getGameTime() - strike.start >= LASTS || level.getGameTime() < strike.start);
        });
    }

    public static void clear()
    {
        STRIKES.clear();
    }

    /** How many are being drawn, for game tests. */
    public static int shown()
    {
        return STRIKES.size();
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (STRIKES.isEmpty() || level == null)
            return;
        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var eye = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        for (var strike : List.copyOf(STRIKES))
        {
            float age = Math.max(0, level.getGameTime() - strike.start + partialTicks);
            float heat = strike.payload.heat();
            var at = strike.payload.at().subtract(eye);
            if (age < FRAMES)
            {
                var facing = Frame.facing(at.scale(-1));
                var middle = at.add(facing.ahead().scale(Math.min(OFF, at.length() / 2)));
                context.submitNodeCollector().submitCustomGeometry(poseStack, CROSS,
                        (pose, buffer) -> StellarFangRender.cross(pose, buffer, middle, facing, (int) age, heat, 1 - (int) age * CROSS_COOLS));
            }
            context.submitNodeCollector().submitCustomGeometry(poseStack, EMBERS, (pose, buffer) ->
            {
                int embers = EMBERS_LEAST + (int) (StarBrush.chance(0, strike.seed, 1) * EMBERS_MORE);
                for (int ember = 0; ember < embers; ember++)
                {
                    if (age >= LASTS - 2 * StarBrush.chance(ember, strike.seed, 2))
                        continue;
                    double angle = (ember + StarBrush.chance(ember, strike.seed, 3)) / embers * Mth.TWO_PI, rise = StarBrush.chance(ember, strike.seed, 4) * 1.4 - 0.5;
                    var way = new Vec3(Math.cos(angle), rise, Math.sin(angle)).normalize().scale(EMBER_SPEED * (0.6 + 0.4 * StarBrush.chance(ember, strike.seed, 5)))
                            .add(strike.payload.way().normalize().scale(EMBER_ALONG));
                    var place = at.add(way.scale(age)).add(0, -EMBER_FALLS * age * age, 0);
                    int side = age < 2 && ember % 2 == 0 ? 2 : 1;
                    StarBrush.cube(buffer, pose, place, UPRIGHT, -side * PIXEL / 2, -side * PIXEL / 2, -side * PIXEL / 2, side * PIXEL,
                            StarColors.shade(EMBER_SHADE - EMBER_COOLS * (int) age, heat), ember);
                }
            });
        }
    }

    private static final Frame UPRIGHT = new Frame(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1));
}
