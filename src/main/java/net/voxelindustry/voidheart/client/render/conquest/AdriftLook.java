package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads.Front;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Looking at a world adrift, which brings it nearer and tells what it is, and a blow at it, which gives it to the nearest portal that waits for one or,
 * struck sneaking, sends it off for good.
 */
public final class AdriftLook
{
    private static final double REACH        = 5;
    /** How far past its rim a globe still counts as looked at, in radii, and once it is, so that it isn't lost as it moves. */
    private static final double TAKEN_WITHIN = 1.05;
    private static final double KEPT_WITHIN  = 1.35;
    private static final double RISING       = 0.35;

    private static final int   FULL_BRIGHT = 0xF000F0;
    /** Blocks before the eye the lines are written at, nearer than any globe comes, so that none hides them. */
    private static final float TEXT_AWAY   = 0.5F;
    private static final float TEXT_SCALE  = TEXT_AWAY / 195;
    private static final float TEXT_GAP    = 0.05F;
    /** Whole text is drawn before its backing, which then has to lie behind it. */
    private static final float BACKING_BEHIND = 2;
    private static final int   LINE_HEIGHT = 11;
    private static final int   ACCOUNT_WIDE = 170;
    private static final int   MARGIN      = 4;
    private static final int   NAME_COLOR  = 0xF6F0E2;
    private static final int   RICH_COLOR  = 0xD8CDB4;
    private static final int   HINT_COLOR  = 0x9C8CB8;
    private static final int   BACKING     = 0x100A1C;
    private static final int   BACKING_ALPHA = 150;

    private static @Nullable Looked looked;

    private record Looked(BlockPos anchor, OculusFootprint footprint, AdriftScene scene, AdriftGlobe globe, FrontScene fronts)
    {
    }

    private AdriftLook()
    {
    }

    /** Finds which world the player looks at, over every table given. */
    static void look(Minecraft client, WarTables.Adrifts tables, double seconds)
    {
        var player = client.player;
        var was = looked;
        looked = null;
        if (player == null)
            return;
        var eye = player.getEyePosition();
        var look = player.getViewVector(1);
        var hit = client.hitResult;
        double[] nearest = { hit == null || hit.getType() == HitResult.Type.MISS ? REACH : Math.min(REACH, hit.getLocation().distanceTo(eye)) };
        tables.each((anchor, footprint, scene, fronts) ->
        {
            for (var globe : scene.globes())
            {
                if (globe.leaving() || globe.there(1) < 1)
                    continue;
                boolean kept = was != null && was.globe == globe;
                double radius = AdriftScene.radius(footprint, globe) * (kept ? KEPT_WITHIN : TAKEN_WITHIN);
                double away = meets(eye, look, AdriftScene.middle(footprint, globe, eye, seconds, 1), radius);
                if (away >= nearest[0])
                    continue;
                nearest[0] = away;
                looked = new Looked(anchor, footprint, scene, globe, fronts);
            }
        });
    }

    /** How far along a look first meets a ball, or infinitely far where it doesn't. */
    static double meets(Vec3 eye, Vec3 look, Vec3 middle, double radius)
    {
        var to = middle.subtract(eye);
        double along = to.dot(look);
        double within = radius * radius - (to.lengthSqr() - along * along);
        return within < 0 || along < 0 ? Double.POSITIVE_INFINITY : Math.max(0, along - Math.sqrt(within));
    }

    static @Nullable AdriftGlobe at(AdriftScene scene)
    {
        return looked != null && looked.scene == scene ? looked.globe : null;
    }

    public static boolean isAiming()
    {
        return looked != null;
    }

    /**
     * Has a portal open onto the world looked at, or sends it off, once it has come near. One a war is on for has the table turned to that.
     *
     * @return whether the blow was at one, which must then not reach the world behind
     */
    public static boolean strike()
    {
        var player = Minecraft.getInstance().player;
        if (looked == null || player == null || player.isSpectator())
            return false;
        if (looked.scene.yours() && looked.globe.near())
        {
            boolean fought = looked.fronts.on(looked.globe.number) != null;
            if (fought && player.isShiftKeyDown())
                return true;
            if (!player.isShiftKeyDown())
            {
                ClientPlayNetworking.send(new AdriftPayloads.Give(looked.anchor, looked.globe.number));
                return true;
            }
            var way = player.getViewVector(1);
            looked.scene.letGo(looked.globe, new Vec3(way.x, Math.max(way.y, 0) + RISING, way.z).normalize());
            ClientPlayNetworking.send(new AdriftPayloads.LetGo(looked.anchor, looked.globe.number));
            looked = null;
        }
        return true;
    }

    static void clear()
    {
        looked = null;
    }

    private record Row(FormattedCharSequence text, int color)
    {
    }

    /** What is told of a world that threw an army back, by its side as there is no room for it under it. */
    private static List<Row> account(AdriftGlobe globe)
    {
        var lines = globe.account();
        if (lines.isEmpty())
            return List.of();
        var font = Minecraft.getInstance().font;
        var rows = new ArrayList<Row>();
        font.split(Component.translatable("voidheart.adrift.threw_back"), ACCOUNT_WIDE).forEach(text -> rows.add(new Row(text, NAME_COLOR)));
        for (var line : lines)
            font.split(line.text(), ACCOUNT_WIDE).forEach(text -> rows.add(new Row(text, line.tone().color)));
        return rows;
    }

    private static List<Row> rows(List<Component> lines)
    {
        var rows = new ArrayList<Row>();
        for (int line = 0; line < lines.size(); line++)
            rows.add(new Row(lines.get(line).getVisualOrderText(), line == 0 ? NAME_COLOR : line == 1 ? RICH_COLOR : HINT_COLOR));
        return rows;
    }

    /** @param front the war on for it, if any */
    static List<Component> lines(WorldSpec world, boolean yours, @Nullable Front front)
    {
        var lines = new ArrayList<Component>();
        lines.add(WarWords.name(world));
        if (front != null)
        {
            lines.add(WarWords.world(front.outcome(), front.alarm()).text());
            if (yours)
                lines.add(Component.translatable("voidheart.conquest.fronts.strike", Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage()));
            return lines;
        }
        lines.add(Component.translatable(world.people().builds() ? "voidheart.adrift.rich_cities" : "voidheart.adrift.rich",
                Component.translatable("voidheart.adrift.riches." + name(world.land()))));
        if (yours)
        {
            var options = Minecraft.getInstance().options;
            lines.add(Component.translatable("voidheart.adrift.give", options.keyAttack.getTranslatedKeyMessage()));
            lines.add(Component.translatable("voidheart.adrift.let_go", options.keyShift.getTranslatedKeyMessage(), options.keyAttack.getTranslatedKeyMessage()));
        }
        return lines;
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** The lines under each world that has come nearer, as it does. */
    static void submit(LevelRenderContext context, OculusFootprint footprint, AdriftScene scene, FrontScene fronts, float presence, double seconds, float partial)
    {
        var camera = context.levelState().cameraRenderState;
        for (var globe : scene.globes())
        {
            float shown = Math.clamp(globe.near(partial) * 2 - 1, 0, 1) * presence * globe.there(partial);
            if (shown <= 0.05F)
                continue;
            var at = camera.orientation.transformInverse(AdriftScene.middle(footprint, globe, camera.pos, seconds, partial).subtract(camera.pos).toVector3f());
            float out = AdriftScene.radius(footprint, globe) + TEXT_GAP;
            float below = out * TEXT_AWAY / -at.z / TEXT_SCALE;
            write(context, camera.orientation, new Vector3f(at).sub(0, out, 0), rows(lines(globe.world, scene.yours(), fronts.on(globe.number))), 0, true, shown);
            var account = account(globe);
            if (!account.isEmpty())
                write(context, camera.orientation, at.add(out, 0, 0), account, Math.min(-account.size() * LINE_HEIGHT / 2F, below - MARGIN * 2 - account.size() * LINE_HEIGHT), false, shown);
        }
    }

    /**
     * @param at  where from the eye, in its own axes, the rows are written, each about it or else from it on
     * @param top how far under it the first row stands, in the text's own pixels
     */
    private static void write(LevelRenderContext context, Quaternionf orientation, Vector3f at, List<Row> rows, float top, boolean centred, float shown)
    {
        if (at.z > -TEXT_AWAY)
            return;
        at.mul(TEXT_AWAY / -at.z);
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.rotate(orientation);
        poseStack.translate(at.x, at.y, at.z);
        poseStack.scale(TEXT_SCALE, TEXT_SCALE, TEXT_SCALE);
        poseStack.rotate(new Quaternionf().rotationX((float) Math.PI));
        poseStack.translate(0, top, 0);
        text(poseStack, context.submitNodeCollector(), rows, centred, shown);
        poseStack.popPose();
    }

    private static void text(PoseStack poseStack, SubmitNodeCollector collector, List<Row> rows, boolean centred, float shown)
    {
        var font = Minecraft.getInstance().font;
        float wide = rows.stream().mapToInt(row -> font.width(row.text)).max().orElse(0);
        float left = centred ? -wide / 2 : MARGIN;
        poseStack.pushPose();
        poseStack.translate(0, 0, BACKING_BEHIND);
        collector.order(-1).submitTextBackground(poseStack, left - MARGIN, -3, left + wide + MARGIN, rows.size() * LINE_HEIGHT,
                ARGB.color(Math.round(BACKING_ALPHA * shown), BACKING), Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT);
        poseStack.popPose();
        for (int row = 0; row < rows.size(); row++)
        {
            var text = rows.get(row).text;
            collector.submitText(poseStack, centred ? -font.width(text) / 2F : left, row * LINE_HEIGHT, text, false, Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT,
                    ARGB.color(Math.round(255 * shown), rows.get(row).color), 0, 0);
        }
    }
}
