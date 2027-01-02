package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.SceneFrame.ShownConquest;
import net.voxelindustry.voidheart.client.scene.StagedWar;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a research scene's table with a Dominion Lens in it as {@link WarTables} draws one in the world. Its opaque parts are drawn before the scene's
 * blocks and what is seen through over them, straight onto the scene's picture. What a war shows follows from tick to tick, so it is played again from its
 * start whenever the scene goes back.
 */
public final class TableStage implements AutoCloseable
{
    /** How far back the eye is put, in blocks, since a stage has no perspective. */
    private static final float EYE_AWAY = 400;
    /** How near whoever looks at it is taken to be, so that all of it shows. */
    private static final float SEEN_AT  = 6;
    private static final float WAKES = 45, RISES = 24, COMES = 40, NEARS = 10, NEARER = 0.25F;
    private static final int   TOLD_EVERY = 10;
    private static final double LAND_OVER = 0.3;
    private static final float TICKS_A_SECOND = 20;

    private record Land(GpuBufferSlice floor, @Nullable GpuBufferSlice uniform)
    {
    }

    private ConquestCue.@Nullable Table table;
    private OculusFootprint            footprint;
    private @Nullable GpuBuffer        floor;
    private List<AdriftGlobe>          globes = List.of();
    private @Nullable WarGround        ground;
    private @Nullable WarScene         war;
    private @Nullable LandPlace        place;
    private int                        played;

    private @Nullable DynamicGpuDataStorageMapped<WarTables.TableData> ubos;
    private @Nullable DynamicTexture                                   blank;
    private @Nullable Land                                             land;
    private GpuBuffer                                                  indices;
    private IndexType                                                  indexType = IndexType.SHORT;

    /** Readies all of it. No render pass may be open. Nothing is shown of it for null. */
    public void prepare(Matrix4fc stage, Vector3f toViewer, @Nullable ShownConquest shown)
    {
        land = null;
        if (shown == null)
        {
            forget();
            return;
        }
        var cue = (ConquestCue.Table) shown.cue();
        if (!cue.equals(table))
            take(cue);
        if (ubos == null)
        {
            ubos = new DynamicGpuDataStorageMapped<>("Conquest stage UBO", WarTables.TABLE_UBO, GpuBuffer.USAGE_UNIFORM, 4);
            blank = WarTables.blank();
        }
        ubos.endFrame();

        float seconds = shown.ticks() / TICKS_A_SECOND;
        float presence = Math.clamp(shown.since(cue.from()) / WAKES, 0, 1);
        var corner = OculusRenderer.surface(footprint);
        var modelView = new Matrix4f(stage).translate(corner.toVector3f());
        var eye = new Vec3(toViewer).scale(EYE_AWAY);
        var data = new WarTables.TableData(modelView, 0, 0, 1, 1, presence, seconds, 0, 0, eye, 0, cue.calls(), shown.level(cue.called()), WarLean.Lit.NONE, new float[4],
                new float[0][], new float[0][], null);
        var under = ubos.writeData(data);
        int quads = Math.max(footprint.size(), globes(stage, eye, shown, presence, seconds));
        GpuBufferSlice uniform = null;
        if (cue.war() != null && follow(cue.war(), shown))
        {
            var lies = war.ground.land();
            var landing = lies.plan.territory(lies.plan.landing());
            float partial = Mth.frac(shown.ticks());
            uniform = ubos.writeData(new WarTables.TableData(modelView, place.x(), place.z(), place.cell(), lies.span, risen(shown), seconds, landing.x(), landing.z(), eye,
                    war.storm(partial), 0, 0, WarLean.Lit.NONE, war.morning.uniform(partial), war.fields, war.rites, war.pose(partial)));
            quads = Math.max(quads, Math.max(war.ground.rootQuads(), Math.max(war.ground.meshQuads(), war.ground.mistQuads())));
        }
        land = new Land(under, uniform);
        var sequence = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices = sequence.getBuffer(quads * 6);
        indexType = sequence.type();
    }

    /** Where a world adrift hangs, for whoever points at it. */
    public static Vec3 worldAt(BlockPos corner, int side, int place)
    {
        var footprint = footprint(corner, side);
        return OculusRenderer.surface(footprint).add(AdriftPlaces.at(footprint, place, 0));
    }

    /** About where the middle of a territory lies over a table that shows its world. */
    public static Vec3 landAt(BlockPos corner, int side, WorldPlan plan, int territory)
    {
        float lowX = plan.span(), lowZ = plan.span(), highX = 0, highZ = 0;
        for (int x = 0; x < plan.span(); x++)
            for (int z = 0; z < plan.span(); z++)
                if (plan.owner(x, z) >= 0)
                {
                    lowX = Math.min(lowX, x);
                    lowZ = Math.min(lowZ, z);
                    highX = Math.max(highX, x + 1);
                    highZ = Math.max(highZ, z + 1);
                }
        var footprint = footprint(corner, side);
        var place = LandPlace.of(footprint, lowX, lowZ, highX, highZ);
        var middle = plan.territory(territory);
        return OculusRenderer.surface(footprint).add(place.x() + (middle.x() + 0.5) * place.cell(), LAND_OVER, place.z() + (middle.z() + 0.5) * place.cell());
    }

    private static OculusFootprint footprint(BlockPos corner, int side)
    {
        var blocks = new ArrayList<BlockPos>();
        for (int x = 0; x < side; x++)
            for (int z = 0; z < side; z++)
                blocks.add(corner.offset(x, 0, z));
        return OculusFootprint.of(blocks);
    }

    private void take(ConquestCue.Table cue)
    {
        forget();
        table = cue;
        footprint = footprint(cue.corner(), cue.side());
        floor = WarTables.floor(footprint);
        globes = cue.globes().stream().map(globe -> new AdriftGlobe(globe.place(), new Adrift.Drifting(globe.place(), globe.world(), Past.NONE))).toList();
        if (cue.war() != null)
            ground = new WarGround(cue.war().plan().spec());
    }

    private float risen(ShownConquest shown)
    {
        return Math.clamp(shown.since(table.war().begins()) / RISES, 0, 1);
    }

    /** Plays the war on to now, from its start if that lies behind, and answers whether there is any land to show. */
    private boolean follow(ConquestCue.War told, ShownConquest shown)
    {
        var staged = new StagedWar(told, shown.timeline());
        int now = Mth.floor(shown.ticks());
        if (now < staged.begins() || ground.land() == null)
            return false;
        if (war == null || now < played)
        {
            if (war != null)
                war.close();
            played = staged.begins();
            war = new WarScene(0, ground, staged.at(played), staged.pace(played));
            place = LandPlace.of(footprint, ground.land().lowX, ground.land().lowZ, ground.land().highX, ground.land().highZ);
        }
        for (; played < now; played++)
        {
            if (played % TOLD_EVERY == 0)
            {
                war.hear(staged.at(played), staged.pace(played));
                war.hearHaul(staged.haul(played));
            }
            war.tick();
        }
        war.upload();
        war.ease(Mth.frac(shown.ticks()));
        return ground.ready() && !war.gone() && risen(shown) > 0;
    }

    private int globes(Matrix4fc stage, Vec3 eye, ShownConquest shown, float presence, float seconds)
    {
        int most = 1;
        for (int index = 0; index < globes.size(); index++)
        {
            var told = table.globes().get(index);
            var globe = globes.get(index);
            float since = shown.since(told.comes()), going = shown.since(told.leaves());
            float there = Math.clamp(going > 0 ? 1 - going / COMES : since / COMES, 0, 1), near = 0;
            for (var looked : told.nears())
                near = Math.max(near, shown.between(looked.from(), looked.to(), NEARS));
            globe.stand(there, near, going > 0 ? told.away() : null);
            var middle = globe.at(OculusRenderer.surface(footprint).add(AdriftPlaces.at(footprint, globe.place, seconds)), eye, 1);
            var modelView = new Matrix4f(stage).translate(middle.toVector3f());
            most = Math.max(most, AdriftRender.prepare(globe, modelView, eye, AdriftScene.radius(footprint, globe) * (1 + NEARER * globe.near(1)), AdriftRender.SKY_PIXEL,
                    globe.there(1) * presence, seconds));
        }
        return most;
    }

    /** What hides whatever lies behind it, drawn before the scene's blocks. */
    public void under(RenderPass pass)
    {
        if (land == null)
            return;
        quads(pass, WarPipelines.FLOOR, land.floor, floor, footprint.size(), () -> WarTables.textures(pass, blank, blank));
        if (land.uniform == null)
            return;
        Runnable textures = () -> WarTables.textures(pass, war.ground.cells(), war.chain());
        quads(pass, WarPipelines.LAND, land.uniform, war.ground.mesh(), war.ground.meshQuads(), textures);
        if (war.pulled() && war.ground.roots() != null)
            quads(pass, WarPipelines.ROOTS, land.uniform, war.ground.roots(), war.ground.rootQuads(), textures);
    }

    /** What is seen through, drawn over the scene's blocks. */
    public void over(RenderPass pass)
    {
        if (land == null)
            return;
        if (land.uniform != null)
            quads(pass, WarPipelines.MIST, land.uniform, war.ground.mist(), war.ground.mistQuads(), () ->
            {
            });
        if (!AdriftRender.idle())
            AdriftRender.draw(pass, indices, indexType);
    }

    private void quads(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniform, GpuBuffer vertices, int quads, Runnable textures)
    {
        WarTables.quads(pass, pipeline, uniform, vertices, quads, indices, indexType, textures);
    }

    /** Whoever stands on the land and whatever is over it, between the two. */
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, Vector3f toViewer, ShownConquest shown)
    {
        if (land == null || land.uniform == null)
            return;
        float partial = Mth.frac(shown.ticks());
        var eye = new Vector3f(toViewer).mul(EYE_AWAY);
        var pose = war.pose(partial);
        var brush = new WarBrush(place, OculusRenderer.surface(footprint).toVector3f().sub(eye), pose, SEEN_AT);
        float present = Math.clamp(risen(shown) * 3 - 2, 0, 1);
        poseStack.pushPose();
        poseStack.translate(eye.x, eye.y, eye.z);
        if (pose != null && present >= 1)
            new HaulFigures(war.ground, footprint, pose, brush, shown.ticks()).submit(poseStack, collector);
        new WarFigures(war, war.ground.land(), brush, shown.ticks(), partial, present).submit(poseStack, collector);
        if (present >= 1)
            new RiteFigures(war, brush, shown.ticks(), partial).submit(poseStack, collector);
        poseStack.popPose();
    }

    private void forget()
    {
        table = null;
        if (floor != null)
            floor.close();
        floor = null;
        globes.forEach(AdriftGlobe::close);
        globes = List.of();
        if (war != null)
            war.close();
        war = null;
        if (ground != null)
            ground.close();
        ground = null;
    }

    @Override
    public void close()
    {
        forget();
        if (ubos != null)
            ubos.close();
        if (blank != null)
            blank.close();
        ubos = null;
        blank = null;
    }
}
