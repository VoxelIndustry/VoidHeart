package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BlessingRules;
import org.joml.Vector3f;

import java.util.ArrayList;

/**
 * What a player's blessing hangs over a creature: a small halo as a Nuncio's own, two eggs in the creature's hide turning on their threads, which drop to
 * either side of it as it dies and break where the two get up. Those keep the threads alone, a few bare ones standing over their heads, so they are told
 * from foes of their kind. About 150 faces a creature blessed, and 40 a twin, through the Nuncio's own sheet.
 */
public final class BlessingRender
{
    private static final float  PX = LumpRender.PX;
    /** How far off anybody is it still shows, in blocks. */
    private static final double SEEN = 64;
    /** How far over a head it hangs, how far its eggs do from its middle and how much more over a wide creature, in blocks, and how far it is tilted, in blocks from its middle to its edge. */
    private static final float  OVER = 0.5F, OUT = 0.34F, WIDER = 0.35F, TILTS = 0.1F;
    /** How long it takes to turn once round, to swell and to shrivel once its time is out, in ticks. */
    private static final float  TURNS = 100, SWELLS = 16, SHRIVELS = 24;
    /** The size of its eggs, of a Nuncio's three. */
    private static final int    SIZE = 1;
    /** Bare threads between the eggs, how far out and how far up their ends are, in pixels, and how thick all of them are, half through. */
    private static final int    BARE = 3;
    private static final float  BARE_OUT = 3.4F, BARE_UP = 2.4F, THICK = 0.5F;
    /** A twin's: how many, how far out and up, how much of a creature's height the rise over its head is, and how long they take to go at the end, in ticks. */
    private static final int    CROWN = 5;
    private static final float  CROWN_OUT = 3.2F, CROWN_UP = 3.4F, CROWN_OVER = 0.12F, GOES = 30;
    /** How many ticks after it died its eggs reach the ground, and how far to either side. */
    private static final float  LANDS = 14, APART = 0.45F;

    private BlessingRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(BlessingRender::collectSubmits);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        var state = context.levelState();
        var camera = state.cameraRenderState.pos;
        float partialTicks = state.worldPartialTicks;
        for (var entity : level.entitiesForRendering())
        {
            if (!(entity instanceof LivingEntity living) || living.isInvisible() || living.distanceToSqr(camera) > SEEN * SEEN)
                continue;
            var laid = living.getAttached(Blessing.LAID);
            boolean lent = laid == null && Blessing.lent(living);
            if (laid == null && !lent)
                continue;
            var at = living.getPosition(partialTicks);
            var pose = context.poseStack();
            pose.pushPose();
            pose.setIdentity();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(at.x, at.y + living.getBbHeight(), at.z));
            if (lent)
                crown(context, pose, living, partialTicks, light);
            else
                halo(context, pose, level, living, laid, partialTicks, light);
            pose.popPose();
        }
    }

    private static void halo(LevelRenderContext context, PoseStack pose, ClientLevel level, LivingEntity living, Blessing.Laid laid, float partialTicks, int light)
    {
        float left = laid.until() - level.getGameTime() - partialTicks, age = level.getGameTime() - laid.from() + partialTicks;
        float died = living.deathTime > 0 ? living.deathTime + partialTicks : 0;
        float grown = died > 0 ? 1 : Mth.smoothstep(Math.clamp(age / SWELLS, 0, 1)) * Mth.smoothstep(Math.clamp(left / SHRIVELS, 0, 1));
        if (grown <= 0 || died > LANDS)
            return;
        var shell = PetalTextures.shell(level, BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).toString());
        var collector = context.submitNodeCollector();
        float over = living.getBbHeight() + OVER, out = (OUT + Math.min(1.4F, living.getBbWidth()) * WIDER) * grown, turned = age / TURNS * Mth.TWO_PI;
        float falls = died / LANDS;
        var middle = new Vector3f(0, over / PX, 0);
        var ends = new ArrayList<Vector3f>();
        for (int egg = 0; egg < 2; egg++)
        {
            float round = turned + egg * Mth.PI;
            var at = new Vector3f(Mth.sin(round) * out, over + Mth.cos(round) * TILTS * grown, Mth.cos(round) * out);
            if (died > 0)
            {
                var aside = Vec3.directionFromRotation(0, living.getYRot() + 90).scale(egg == 0 ? APART : -APART);
                at.lerp(new Vector3f((float) aside.x, at.y, (float) aside.z), falls);
                at.y = Mth.lerp(falls * falls, at.y, NuncioShape.tall(SIZE) * PX);
            }
            else
                ends.add(new Vector3f(at).div(PX).add(0, NuncioShape.tall(SIZE) * grown * 0.6F, 0));
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.rotate(Axis.YP.rotation(round));
            if (died > 0)
                pose.rotate(Axis.XP.rotation(died * 0.21F));
            pose.scale(grown, grown, grown);
            NuncioRender.egg(pose, collector, shell, SIZE, true, -1, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if (died > 0)
            return;
        for (int bare = 0; bare < BARE; bare++)
            ends.add(bare(middle, turned + 0.9F + bare * 2.3F, BARE_OUT * grown, BARE_UP * grown));
        NuncioRender.threads(pose, collector, middle, ends, THICK, light);
    }

    private static void crown(LevelRenderContext context, PoseStack pose, LivingEntity living, float partialTicks, int light)
    {
        float stands = Mth.smoothstep(Math.clamp((Blessing.left(living) - partialTicks) / GOES, 0, 1)) * Math.min(1, (living.tickCount + partialTicks) / 6);
        if (stands <= 0)
            return;
        var middle = new Vector3f(0, (living.getBbHeight() * (1 + CROWN_OVER) + 0.06F) / PX, 0);
        var ends = new ArrayList<Vector3f>();
        for (int thread = 0; thread < CROWN; thread++)
            ends.add(bare(middle, -living.getPreciseBodyRotation(partialTicks) * Mth.DEG_TO_RAD + thread * Mth.TWO_PI / CROWN, CROWN_OUT * stands,
                    (CROWN_UP + (thread & 1) * 1.2F) * stands));
        NuncioRender.threads(pose, context.submitNodeCollector(), middle, ends, THICK, light);
    }

    private static Vector3f bare(Vector3f middle, float round, float out, float up)
    {
        return new Vector3f(Mth.sin(round) * out, up, Mth.cos(round) * out).add(middle);
    }
}
