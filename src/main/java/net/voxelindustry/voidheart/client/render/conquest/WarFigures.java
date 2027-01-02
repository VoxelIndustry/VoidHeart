package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;

import java.util.HashMap;
import java.util.Map;

/** Draws whatever moves on a war's land: soldiers, watchfires, banners, sparks and the light along the front. */
final class WarFigures
{
    /** Further than this from the table, in blocks, nobody could make a soldier out. */
    private static final double SEEN_FROM       = 20;
    private static final float  STRIDE          = 2.6F;
    private static final float  BOB             = 0.18F;
    private static final float  LUNGE           = 0.9F;
    private static final float  LUNGE_EVERY     = 26;
    private static final float  FRONT_TALL      = 2.6F;
    private static final float  FRONT_ALPHA     = 0.85F;
    private static final float  FRONT_WIDE      = 2.5F;
    private static final float  FRONT_SPILL     = 0.3F;
    private static final int    FRONT           = 0xA860FF;
    private static final int    ALARM           = 0xFF5C90;
    private static final int    FIRE_LOW        = 0xFF7A22;
    private static final int    FIRE_HIGH       = 0xFFD060;
    private static final int    FIRE_GLOW       = 0xFF8A30;
    private static final float  FIRE_RADIUS     = 6;
    private static final float  FIRE_ALPHA      = 0.34F;
    private static final int    SPARK           = 0xFFC060;
    private static final int    SPARK_OURS      = 0xD8A0FF;
    private static final int    GLINT_GLOW      = 0xA860FF;
    private static final float  GLINT_ALPHA     = 0.3F;
    private static final int    PORTAL_GLOW     = 0x3FE0B8;
    private static final float  WATCH_A_STAGE   = 0.16F;
    private static final int    CLOTH           = 0xC23A2B;
    private static final int    WOOD            = 0x4A3524;
    private static final int    RAZED_FIRES     = 4;
    private static final int    RIMED           = 0xCFE6FA;
    private static final float  RIMED_SHARE     = 0.62F;
    private static final int    RAISED          = 0xFFD98A;
    private static final float  HANGS           = 1.6F;
    private static final float  CHAMPION_GROWN  = 1.35F;
    private static final int    CHAMPION_LIGHT  = 0xFFF6DA;
    private static final float  CHAMPION_LIT    = 0.6F;

    private static final Map<String, WarShapes.Shape> SHAPES = new HashMap<>();

    private final WarScene     scene;
    private final WarLand      land;
    private final WarSight     sight;
    private final WarBrush     brush;
    private final float        time;
    private final float        partial;
    private final float        presence;

    WarFigures(WarScene scene, WarLand land, WarBrush brush, float time, float partial, float presence)
    {
        this.scene = scene;
        this.land = land;
        this.sight = scene.sight();
        this.brush = brush;
        this.time = time;
        this.partial = partial;
        this.presence = presence;
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector)
    {
        boolean near = brush.away() < SEEN_FROM;
        collector.submitCustomGeometry(poseStack, WarPipelines.FIGURES, (pose, buffer) ->
        {
            if (near)
            {
                for (var squad : scene.troops.squads())
                    for (var body : squad)
                        body(pose, buffer, body);
                for (var body : scene.troops.falling())
                    body(pose, buffer, body);
                for (var spark : scene.troops.sparks())
                    brush.cube(pose, buffer, spark.x + spark.speedX * partial, spark.y + spark.speedY * partial, spark.z + spark.speedZ * partial, 0.5F,
                            spark.ours ? SPARK_OURS : SPARK);
            }
            fires(pose, buffer);
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, this::front);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> halos(pose, buffer, near));
    }

    private void body(PoseStack.Pose pose, VertexConsumer buffer, WarTroops.Body body)
    {
        float there = body.there(partial) * presence;
        if (there <= 0)
            return;
        int stands = land.plan.owner((int) body.x, (int) body.z);
        var rite = stands < 0 ? null : scene.look(stands, partial);
        // Under a shroud there is nothing of anybody but their eyes
        if (rite != null && rite.aid() == Aid.VOID && rite.over(0.5F) >= 1)
            return;
        var shape = SHAPES.computeIfAbsent(body.kind + body.size, key -> WarShapes.of(body.kind, body.army, body.size));
        float turn = body.wasTurn + (body.turn - body.wasTurn) * partial;
        float sin = (float) Math.sin(turn);
        float cos = (float) Math.cos(turn);
        float stride = Math.abs((float) Math.sin(body.walked * STRIDE + body.own * 6)) * (body.x != body.wasX || body.z != body.wasZ ? BOB : 0);
        float forward = body.fighting ? lunge(body) : 0;
        float x = body.wasX + (body.x - body.wasX) * partial + sin * forward;
        float z = body.wasZ + (body.z - body.wasZ) * partial + cos * forward;
        float y = body.wasY + (body.y - body.wasY) * partial + stride + shape.hovers() * (1 + 0.12F * (float) Math.sin(time * 0.2F + body.own * 9));
        y -= (1 - there) * (body.size + 2);
        float grown = body.champion ? CHAMPION_GROWN : 1;
        int tint = body.champion ? CHAMPION_LIGHT : RAISED;
        float tinted = body.champion ? CHAMPION_LIT * there : body.raised && body.fallen == 0 ? 1 - there : 0;
        if (rite != null && rite.aid() == Aid.STILLNESS)
        {
            tint = RIMED;
            tinted = RIMED_SHARE * rite.over(0.5F);
        }
        else if (rite != null && rite.aid() == Aid.CONTRAVOID && Rent.gapes(land.rent((int) body.x, (int) body.z), rite.spread()))
            y += HANGS + 0.4F * (float) Math.sin(time * 0.1F + body.own * 9);
        for (var box : shape.boxes())
            brush.box(pose, buffer, tinted <= 0 || box.glows() ? box : box.tinted(tint, tinted), x, y, z, sin, cos, grown);
    }

    /** Forward and back in a few ticks every second or so, each at a time of its own. */
    private float lunge(WarTroops.Body body)
    {
        float into = (time + body.own * 97) % (LUNGE_EVERY * (0.7F + 0.6F * body.own));
        return into > 7 ? 0 : (float) Math.sin(into / 7 * Math.PI) * LUNGE;
    }

    private boolean burns(int territory)
    {
        var field = sight.fields().get(territory);
        var watch = land.watches[territory];
        if (field.held() || sight.alarm() == Alarm.UNAWARE || land.water[land.cell(watch[0], watch[1])])
            return false;
        return land.plan.territory(territory).site() != Site.NONE || WarLand.chance(territory, 5, 1) < sight.alarm().ordinal() * WATCH_A_STAGE;
    }

    private boolean under(int territory, Aid aid)
    {
        var rite = scene.look(territory, partial);
        return rite != null && rite.aid() == aid && rite.over(0.4F) >= 1;
    }

    /** Whether a shroud hides what stands there or a rent has swallowed it. */
    private boolean gone(int territory)
    {
        return under(territory, Aid.VOID) || under(territory, Aid.CONTRAVOID);
    }

    private void fires(PoseStack.Pose pose, VertexConsumer buffer)
    {
        for (var territory : land.plan.territories())
        {
            int index = territory.index();
            var watch = land.watches[index];
            float x = watch[0] + 0.5F;
            float z = watch[1] + 0.5F;
            float foot = land.top(watch[0], watch[1]);
            if (gone(index))
                continue;
            boolean lit = !under(index, Aid.STILLNESS);
            if (burns(index))
            {
                brush.box(pose, buffer, new WarShapes.Box(0, 0, 0, 1, 2, 1, WOOD, false), x, foot, z, 0, 1, presence);
                if (lit)
                    flame(pose, buffer, x, foot + 2 * presence, z, index, presence);
                if (sight.alarm().compareTo(Alarm.MUSTERED) >= 0 && (territory.site() == Site.CITY || territory.site() == Site.CAPITAL))
                    banner(pose, buffer, x + 1.5F, foot, z + 0.5F, index);
            }
            if (lit && sight.fields().get(index).razed())
                for (int fire = 0; fire < RAZED_FIRES; fire++)
                {
                    int atX = territory.x() + (int) (WarLand.chance(index, 61, fire) * 7) - 3;
                    int atZ = territory.z() + (int) (WarLand.chance(index, 62, fire) * 7) - 3;
                    if (land.top(atX, atZ) >= 0)
                        flame(pose, buffer, atX + 0.5F, land.top(atX, atZ), atZ + 0.5F, index * 7 + fire, presence);
                }
        }
    }

    private void flame(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int which, float grown)
    {
        int flicker = (int) (time / 3) + which * 5;
        float tall = 0.5F + 0.5F * Math.floorMod(flicker * 7, 3);
        brush.box(pose, buffer, new WarShapes.Box(0, 0, 0, 1, 1, 1, FIRE_LOW, true), x, y, z, 0, 1, grown);
        brush.box(pose, buffer, new WarShapes.Box((flicker & 1) * 0.5F - 0.25F, 1, (flicker >> 1 & 1) * 0.5F - 0.25F, 0.5F, tall, 0.5F, FIRE_HIGH, true), x, y, z, 0,
                1, grown);
    }

    private void banner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int which)
    {
        brush.box(pose, buffer, new WarShapes.Box(0, 0, 0, 0.5F, 9, 0.5F, WOOD, false), x, y, z, 0, 1, presence);
        for (int fold = 0; fold < 4; fold++)
        {
            float sway = (float) Math.round(2 * Math.sin(time * 0.12F + which - fold * 0.9F)) / 4;
            brush.box(pose, buffer, new WarShapes.Box(0.75F + fold, 6.5F - fold * 0.25F, sway * (fold + 1) / 3, 1, 2.5F - fold * 0.25F, 0.5F, CLOTH, false), x, y, z,
                    0, 1, presence);
        }
    }

    private void front(PoseStack.Pose pose, VertexConsumer buffer)
    {
        for (int cell = 0; cell < land.span * land.span; cell++)
        {
            int x = cell % land.span;
            int z = cell / land.span;
            int owner = land.plan.owner(x, z);
            if (owner < 0)
                continue;
            edge(pose, buffer, x, z, 1, 0);
            edge(pose, buffer, x, z, 0, 1);
        }
    }

    /** The light where one side's land ends, standing on the edge between a cell and the one a step on, and spilling over the ground on both sides of it. */
    private void edge(PoseStack.Pose pose, VertexConsumer buffer, int x, int z, int stepX, int stepZ)
    {
        int owner = land.plan.owner(x, z);
        int other = land.plan.owner(x + stepX, z + stepZ);
        if (other < 0 || other == owner)
            return;
        float meets = Math.abs(scene.fields[owner][1] - scene.fields[other][1]) * (1 - scene.morning.over(x + stepX, z + stepZ, partial));
        float alarm = owner == land.plan.landing() || other == land.plan.landing() ? scene.storm(partial) : 0;
        meets = Math.max(meets, alarm);
        if (meets < 0.02F)
            return;
        float alpha = FRONT_ALPHA * meets * presence * (0.8F + 0.2F * (float) Math.sin(time * 0.11F + (x + z) * 0.55F));
        int color = ARGB.srgbLerp(alarm, 0xFF000000 | FRONT, 0xFF000000 | ALARM) & 0xFFFFFF;
        int gone = GlowDraw.color(color, 0);
        float foot = Math.max(land.top(x, z), land.top(x + stepX, z + stepZ)) + 0.1F;
        float fromX = x + stepX;
        float fromZ = z + stepZ;
        float toX = fromX + stepZ;
        float toZ = fromZ + stepX;
        sheet(pose, buffer, fromX, fromZ, toX, toZ, foot, 0, 0, FRONT_TALL, GlowDraw.color(color, alpha), gone);
        int spill = GlowDraw.color(color, FRONT_SPILL * meets * presence);
        sheet(pose, buffer, fromX, fromZ, toX, toZ, foot, stepX * FRONT_WIDE, stepZ * FRONT_WIDE, 0, spill, gone);
        sheet(pose, buffer, fromX, fromZ, toX, toZ, foot, -stepX * FRONT_WIDE, -stepZ * FRONT_WIDE, 0, spill, gone);
    }

    private void sheet(PoseStack.Pose pose, VertexConsumer buffer, float fromX, float fromZ, float toX, float toZ, float foot, float outX, float outZ,
            float up, int near, int far)
    {
        GlowDraw.vertex(buffer, pose, brush.at(fromX, foot, fromZ), near);
        GlowDraw.vertex(buffer, pose, brush.at(toX, foot, toZ), near);
        GlowDraw.vertex(buffer, pose, brush.at(toX + outX, foot + up, toZ + outZ), far);
        GlowDraw.vertex(buffer, pose, brush.at(fromX + outX, foot + up, fromZ + outZ), far);
    }

    private void halos(PoseStack.Pose pose, VertexConsumer buffer, boolean near)
    {
        float cell = brush.place.cell();
        for (var territory : land.plan.territories())
        {
            if (gone(territory.index()) || under(territory.index(), Aid.STILLNESS))
                continue;
            var watch = land.watches[territory.index()];
            float flicker = 0.85F + 0.15F * (float) Math.sin(time * 0.7F + territory.index() * 3);
            if (burns(territory.index()))
                GlowDraw.softDot(buffer, pose, brush.at(watch[0] + 0.5F, land.top(watch[0], watch[1]) + 3.5F, watch[1] + 0.5F), FIRE_RADIUS * cell, FIRE_GLOW,
                        FIRE_ALPHA * flicker * presence);
            if (sight.fields().get(territory.index()).razed())
                GlowDraw.softDot(buffer, pose, brush.at(territory.x() + 0.5F, land.top(territory.x(), territory.z()) + 3, territory.z() + 0.5F),
                        2 * FIRE_RADIUS * cell, FIRE_GLOW,
                        FIRE_ALPHA * flicker * presence);
        }
        GlowDraw.softDot(buffer, pose, brush.at(land.portal[0], land.portal[1] + 3, land.portal[2]), 9 * cell, PORTAL_GLOW, 0.3F * presence);
        if (!near)
            return;
        for (var squad : scene.troops.squads())
            for (var body : squad)
                if (body.army && body.size > 1)
                    GlowDraw.softDot(buffer, pose, brush.at(body.x + (float) Math.sin(body.turn) * body.size * 0.5F, body.y + body.size * 0.6F,
                            body.z + (float) Math.cos(body.turn) * body.size * 0.5F),
                            body.size * 0.6F * cell, GLINT_GLOW, GLINT_ALPHA * presence);
        for (var spark : scene.troops.sparks())
            GlowDraw.softDot(buffer, pose, brush.at(spark.x, spark.y, spark.z), 2.5F * cell, spark.ours ? GLINT_GLOW : FIRE_GLOW,
                    0.4F * (1 - (float) spark.age / spark.life));
    }
}
