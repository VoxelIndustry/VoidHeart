package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.daylight.Seam;
import net.voxelindustry.voidheart.client.render.conquest.daylight.SeamLight;
import net.voxelindustry.voidheart.client.render.conquest.last.LastStanding;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The wars shown on every Oculus Table round the player with a Dominion Lens in it. Each table's war is asked of the server while it is near; its land is
 * worked out here from the world's spec alone, and drawn with the terrain as the Oculus' own hologram is.
 */
public final class WarTables
{
    private static final int   FIELDS        = 64;
    static final int           TABLE_UBO     = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get()
            + FIELDS * 32 + 32 + HaulBend.WAYS * 4;
    private static final int   ASK_EVERY     = 10;
    private static final float WAKING_TICKS  = 45;
    private static final float ASLEEP_TICKS  = 20;
    private static final float TICKS_A_SECOND = 20;
    private static final float ADRIFT_TICKS  = 30;
    private static final float RISING_TICKS  = 24;
    /** How much larger the globe of a war grows while pointed at. */
    private static final float FRONT_NEARS   = 0.2F;
    /** How high over its table a land is met by a look, in cells. */
    private static final int   STANDS_OUT    = 12;

    private static final Map<BlockPos, Table>        TABLES      = new HashMap<>();
    private static final Map<WorldSpec, WarGround>   GROUNDS     = new HashMap<>();
    private static final List<Shown>                 FRAME       = new ArrayList<>();

    private static @Nullable DynamicGpuDataStorageMapped<TableData> tableUbos;
    private static @Nullable GpuBuffer                              indices;
    private static IndexType                                        indexType = IndexType.SHORT;
    private static @Nullable DynamicTexture                         blank;
    private static @Nullable ClientLevel                            lastLevel;
    private static long                                             ticks;

    private WarTables()
    {
    }

    private static final class Table
    {
        private OculusFootprint      footprint;
        private boolean              awake;
        private float                presence;
        private float                wasPresence;
        private @Nullable GpuBuffer  floor;
        private int                  floorQuads;
        private @Nullable OculusFootprint floored;
        private @Nullable WarScene   scene;
        private @Nullable LandPlace  place;
        private final AdriftScene    adrift = new AdriftScene();
        private float                adriftPresence;
        private float                wasAdriftPresence;
        private final FrontScene     fronts = new FrontScene();
        /** How far the land it was last turned to has come up. */
        private float                risen  = 1;
        private float                wasRisen = 1;
        private int                  daylight;
        private @Nullable Seam       seam;
        private final TableDark      dark   = new TableDark();

        private void close()
        {
            if (floor != null)
                floor.close();
            if (scene != null)
                scene.close();
            adrift.close();
            fronts.close();
        }

        private @Nullable LandPlace place()
        {
            if (place == null && scene != null && scene.ground.land() != null)
            {
                var land = scene.ground.land();
                place = LandPlace.of(footprint, land.lowX, land.lowZ, land.highX, land.highZ);
            }
            return place;
        }

        private float presence(float partial)
        {
            return wasPresence + (presence - wasPresence) * partial;
        }

        /** How much of its land is up, which comes up anew each time it is turned. */
        private float landPresence(float partial)
        {
            return presence(partial) * (wasRisen + (risen - wasRisen) * partial);
        }

        /** How much of the worlds adrift is there: none while a war is on. */
        private float adriftPresence(float partial)
        {
            return wasAdriftPresence + (adriftPresence - wasAdriftPresence) * partial;
        }

        private void floor()
        {
            if (footprint.equals(floored))
                return;
            if (floor != null)
                floor.close();
            floored = footprint;
            floorQuads = footprint.size();
            floor = WarTables.floor(footprint);
        }
    }

    /** The dark a table opens on, one quad a block. */
    static GpuBuffer floor(OculusFootprint footprint)
    {
        var vertices = new int[footprint.size() * Voxels.INTS_PER_QUAD];
        int at = 0;
        for (int cell = footprint.cells().nextSetBit(0); cell >= 0; cell = footprint.cells().nextSetBit(cell + 1))
        {
            int x = cell % footprint.width();
            int z = cell / footprint.width();
            for (int corner = 0; corner < 4; corner++)
            {
                vertices[at++] = x + (corner >= 2 ? 1 : 0) | z + (corner == 1 || corner == 2 ? 1 : 0) << 16 | 1 << 24;
                vertices[at++] = 0xFFFFFFFF;
            }
        }
        return WarGround.buffer(vertices, "Conquest floor");
    }

    private record Shown(Table table, GpuBufferSlice floor, GpuBufferSlice uniform)
    {
    }

    record TableData(Matrix4fc modelView, float x, float z, float cell, float span, float presence, float seconds, float landingX, float landingZ,
                             Vec3 eye, float storm, int callColour, float call, WarLean.Lit lit, float[] morning, float[][] fields, float[][] rites,
                             @Nullable HaulPose haul) implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            var std = Std140Builder.intoBuffer(buffer).putMat4f(modelView).putVec4(x, z, cell, span).putVec4(presence, seconds, landingX, landingZ)
                    .putVec4((float) eye.x, (float) eye.y, (float) eye.z, storm)
                    .putVec4((callColour >> 16 & 0xFF) / 255F, (callColour >> 8 & 0xFF) / 255F, (callColour & 0xFF) / 255F, call)
                    .putVec4(lit.now(), lit.light(), lit.was(), lit.left())
                    .putVec4((lit.edge() >> 16 & 0xFF) / 255F, (lit.edge() >> 8 & 0xFF) / 255F, (lit.edge() & 0xFF) / 255F, 1)
                    .putVec4(morning[0], morning[1], morning[2], morning[3]);
            put(std, fields);
            put(std, rites);
            put(std, haul);
        }

        private static void put(Std140Builder std, @Nullable HaulPose haul)
        {
            if (haul == null)
                std.putVec4(0, 0, 0, 0).putVec4(0, 0, 0, 0);
            else
                std.putVec4(haul.bent(), haul.lift(), haul.cracked(), haul.given()).putVec4(haul.bend().middleX, haul.bend().middleZ, haul.bend().mean, 0);
            for (int way = 0; way < HaulBend.WAYS; way += 4)
            {
                if (haul == null)
                    std.putVec4(0, 0, 0, 0);
                else
                    std.putVec4(haul.bend().reach[way], haul.bend().reach[way + 1], haul.bend().reach[way + 2], haul.bend().reach[way + 3]);
            }
        }

        private static void put(Std140Builder std, float[][] byTerritory)
        {
            for (int index = 0; index < FIELDS; index++)
            {
                if (index < byTerritory.length)
                    std.putVec4(byTerritory[index][0], byTerritory[index][1], byTerritory[index][2], byTerritory[index][3]);
                else
                    std.putVec4(0, 0, 0, 0);
            }
        }
    }

    public static void tick(Minecraft client)
    {
        if (client.level != lastLevel)
        {
            clear();
            lastLevel = client.level;
        }
        if (client.level == null || client.player == null)
            return;
        ticks++;
        var live = new HashSet<BlockPos>();
        OculusRenderer.forEachTable((anchor, footprint, view) ->
        {
            if (!view.dominion())
                return;
            live.add(anchor);
            var table = TABLES.computeIfAbsent(anchor, at -> new Table());
            if (!footprint.equals(table.footprint))
            {
                table.place = null;
                table.seam = Seam.table(footprint);
            }
            table.footprint = footprint;
            table.daylight = view.fronts().daylight();
            table.awake = !view.asleep();
        });
        AdriftLook.look(client, WarTables::eachAdrift, seconds(1));
        TABLES.entrySet().removeIf(entry ->
        {
            var table = entry.getValue();
            table.awake &= live.contains(entry.getKey());
            if (!live.contains(entry.getKey()))
                table.daylight = 0;
            table.wasPresence = table.presence;
            table.presence = Math.clamp(table.presence + (table.awake ? 1 / WAKING_TICKS : -1 / ASLEEP_TICKS), 0, 1);
            table.wasRisen = table.risen;
            if (table.scene == null || table.scene.ground.ready())
                table.risen = Math.min(1, table.risen + 1 / RISING_TICKS);
            var leaned = WarLean.current();
            boolean here = leaned != null && leaned.anchor().equals(entry.getKey());
            table.fronts.tick(here, here ? leaned.pointedFront() : DominionTable.DRIFT);
            if (table.scene != null)
            {
                table.scene.tick();
                if (table.scene.morning.turned())
                    sound(client, entry.getKey(), table.scene);
                var cue = table.scene.cue();
                if (cue != null)
                    sound(client, entry.getKey(), cue);
            }
            table.wasAdriftPresence = table.adriftPresence;
            var standing = LastStanding.get();
            table.adriftPresence = Math.clamp(table.adriftPresence + (table.awake && table.scene == null && !standing.waits() ? 1 : -1) / ADRIFT_TICKS, 0, 1);
            if (table.dark.tick(table.awake && table.scene == null && table.presence >= 1, standing.waits(), standing.nearness()))
                sound(client, middle(table), VoidHeartSounds.CONQUEST_LAST_DIMS);
            table.adrift.tick(AdriftLook.at(table.adrift), table.fronts);
            boolean gone = !live.contains(entry.getKey()) && table.presence <= 0;
            if (gone)
                table.close();
            return gone;
        });
        if (ticks % ASK_EVERY == 0 && ClientPlayNetworking.canSend(WarPayloads.Request.TYPE))
            TABLES.forEach((anchor, table) ->
            {
                if (table.awake && Vec3.atCenterOf(anchor).distanceToSqr(client.player.position()) <= WarPayloads.VIEWER_DISTANCE * WarPayloads.VIEWER_DISTANCE)
                    ask(anchor, table);
            });
        if (ticks % ASK_EVERY == 0)
            askChronicle();
        forgetGrounds();
    }

    private static void ask(BlockPos anchor, Table table)
    {
        var scene = table.scene;
        ClientPlayNetworking.send(new FrontPayloads.Request(anchor, table.fronts.mark()));
        ClientPlayNetworking.send(scene == null ? new WarPayloads.Request(anchor, 0, -1, List.of(), Optional.empty())
                : new WarPayloads.Request(anchor, scene.war, scene.sight().second(), scene.kept(), scene.haul()));
        if (scene == null)
            ClientPlayNetworking.send(new AdriftPayloads.Request(anchor, table.adrift.version()));
    }

    /** Turns a table to another war, or to the worlds adrift, and asks for what it shows then without waiting. */
    static void turn(BlockPos anchor, long to)
    {
        var table = TABLES.get(anchor);
        if (table == null)
            return;
        ClientPlayNetworking.send(new FrontPayloads.Turn(anchor, to));
        ask(anchor, table);
    }

    /** Whether the land of the war it was just turned to is still being worked out. */
    static boolean turning(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table != null && table.awake && table.scene != null && !table.scene.ground.ready();
    }

    static @Nullable FrontScene fronts(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null ? null : table.fronts;
    }

    private static void askChronicle()
    {
        var leaned = WarLean.current();
        var table = leaned == null ? null : TABLES.get(leaned.anchor());
        if (table != null && table.scene != null && ClientPlayNetworking.canSend(WarPayloads.ChronicleRequest.TYPE))
            ClientPlayNetworking.send(new WarPayloads.ChronicleRequest(leaned.anchor(), table.scene.war, table.scene.chronicle.heard()));
    }

    private static void forgetGrounds()
    {
        GROUNDS.entrySet().removeIf(entry ->
        {
            boolean used = TABLES.values().stream().anyMatch(table -> table.scene != null && table.scene.ground == entry.getValue());
            if (!used)
                entry.getValue().close();
            return !used;
        });
    }

    public static void receive(WarPayloads.Shown payload, ClientPlayNetworking.Context context)
    {
        var table = TABLES.get(payload.table());
        if (table == null)
            return;
        if (payload.sight().isEmpty())
        {
            change(table, null);
            return;
        }
        var sight = payload.sight().get();
        if (table.scene != null && table.scene.war == payload.war())
        {
            WarVoices.between(table.scene.sight(), sight, payload.pace()).forEach(heard -> sound(context.client(), payload.table(), voice(heard.voice()), heard.territory()));
            table.scene.hear(sight, payload.pace());
        }
        else
            change(table, new WarScene(payload.war(), GROUNDS.computeIfAbsent(sight.spec(), WarGround::new), sight, payload.pace()));
        table.scene.keep(payload.kept());
        table.scene.hearHaul(payload.haul());
        table.scene.eachPoured((aid, territory) -> sound(context.client(), payload.table(), VoidHeartSounds.rite(aid), territory));
    }

    private static void sound(Minecraft client, BlockPos anchor, WarScene scene)
    {
        var spread = spread(anchor);
        if (spread == null || client.level == null)
            return;
        var morning = scene.morning;
        var at = spread.world(morning.x(1), morning.y(1), morning.z(1));
        client.level.playLocalSound(at.x, at.y, at.z, morning.out() ? VoidHeartSounds.CONQUEST_MORNING : VoidHeartSounds.CONQUEST_MORNING_OUT, SoundSource.BLOCKS, 1, 1,
                false);
    }

    private static void sound(Minecraft client, BlockPos anchor, HaulFold.Cue cue)
    {
        var spread = spread(anchor);
        var pose = spread == null ? null : spread.scene().pose(1);
        if (pose == null || client.level == null)
            return;
        var at = spread.world(pose.bend().middleX, pose.lift(), pose.bend().middleZ);
        client.level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.haul(cue), SoundSource.BLOCKS, 1, 1, false);
        if (cue == HaulFold.Cue.PULL || cue == HaulFold.Cue.SLIP)
            client.level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.HAUL_GROAN, SoundSource.BLOCKS, 1, 1, false);
    }

    private static void sound(Minecraft client, BlockPos anchor, SoundEvent sound, int territory)
    {
        var at = standing(anchor, territory);
        if (at != null && client.level != null)
            client.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1, 1, false);
    }

    private static void sound(Minecraft client, Vec3 at, SoundEvent sound)
    {
        if (client.level != null)
            client.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1, 1, false);
    }

    private static SoundEvent voice(WarVoices.Voice voice)
    {
        return switch (voice)
        {
            case TAKEN -> VoidHeartSounds.CONQUEST_TAKEN;
            case LOST -> VoidHeartSounds.CONQUEST_LOST;
            case FALLEN -> VoidHeartSounds.CONQUEST_FALLEN;
        };
    }

    public static void receive(WarPayloads.Chronicled payload, ClientPlayNetworking.Context context)
    {
        var table = TABLES.get(payload.table());
        if (table == null || table.scene == null || table.scene.war != payload.war() || table.scene.chronicle.heard() != payload.from())
            return;
        table.scene.chronicle.hear(payload.lines());
        // There may be more than one packet holds
        askChronicle();
    }

    public static void receive(FrontPayloads.Shown payload, ClientPlayNetworking.Context context)
    {
        var table = TABLES.get(payload.table());
        if (table != null)
            table.fronts.hear(payload);
    }

    public static void receive(AdriftPayloads.Shown payload, ClientPlayNetworking.Context context)
    {
        var table = TABLES.get(payload.table());
        if (table == null)
            return;
        var came = table.adrift.hear(payload);
        var level = context.client().level;
        if (came == null || level == null)
            return;
        var at = AdriftScene.middle(table.footprint, came, context.player().getEyePosition(), seconds(1), 1);
        level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.ADRIFT_COMES, SoundSource.BLOCKS, 1, 1, false);
    }

    interface AdriftVisitor
    {
        void at(BlockPos anchor, OculusFootprint footprint, AdriftScene scene, FrontScene fronts);
    }

    interface Adrifts
    {
        void each(AdriftVisitor visitor);
    }

    private static void eachAdrift(AdriftVisitor visitor)
    {
        TABLES.forEach((anchor, table) ->
        {
            if (table.adriftPresence >= 1)
                visitor.at(anchor, table.footprint, table.adrift, table.fronts);
        });
    }

    private static float seconds(float partial)
    {
        return GameClock.looping(ticks, partial) / TICKS_A_SECOND;
    }

    private static void change(Table table, @Nullable WarScene scene)
    {
        if (table.scene != null)
            table.scene.close();
        table.scene = scene;
        table.place = null;
        if (scene != null && table.presence >= 1)
            table.risen = table.wasRisen = 0;
    }

    /** Uploads whatever is ready and writes this frame's uniforms. No render pass may be open. */
    public static void prepare(CameraRenderState camera)
    {
        FRAME.clear();
        AdriftRender.begin();
        if (TABLES.isEmpty())
            return;
        if (tableUbos == null)
        {
            tableUbos = new DynamicGpuDataStorageMapped<>("Conquest table UBO", TABLE_UBO, GpuBuffer.USAGE_UNIFORM, 4);
            blank = blank();
        }
        tableUbos.endFrame();
        float partial = camera.cameraEntityPartialTicks;
        float seconds = seconds(partial);
        int mostQuads = 0;
        for (var entry : TABLES.entrySet())
        {
            var table = entry.getValue();
            float presence = table.presence(partial);
            if (presence <= 0)
                continue;
            table.floor();
            mostQuads = Math.max(mostQuads, table.floorQuads);
            var corner = OculusRenderer.surface(table.footprint);
            var modelView = new Matrix4f(camera.viewRotationMatrix).translate(GlowDraw.relative(corner.x, corner.y, corner.z, camera.pos));
            var eye = camera.pos.subtract(corner);
            var data = new TableData(modelView, 0, 0, 1, 1, presence, seconds, table.footprint.width() / 2F, table.footprint.depth() / 2F, eye, table.dark.dark(partial),
                    table.adrift.callColour(), table.adrift.call() * table.adriftPresence, WarLean.Lit.NONE, table.dark.gold(table.footprint, eye, partial), new float[0][], new float[0][], null);
            if (table.adriftPresence(partial) > 0)
                mostQuads = Math.max(mostQuads, AdriftRender.prepare(table.footprint, table.adrift, table.adriftPresence(partial), camera, seconds, partial));
            var floor = tableUbos.writeData(data);
            var uniform = floor;
            if (table.scene != null)
            {
                table.scene.upload();
                var place = table.place();
                if (table.scene.ground.ready() && place != null)
                {
                    table.scene.ease(partial);
                    var land = table.scene.ground.land();
                    var landing = land.plan.territory(land.plan.landing());
                    data = new TableData(modelView, place.x(), place.z(), place.cell(), land.span, table.landPresence(partial), seconds, landing.x(), landing.z(), eye,
                            table.scene.storm(partial), 0, 0, WarLean.lit(entry.getKey(), partial), table.scene.morning.uniform(partial), table.scene.fields, table.scene.rites,
                            table.scene.pose(partial));
                    uniform = tableUbos.writeData(data);
                    mostQuads = Math.max(mostQuads, Math.max(table.scene.ground.rootQuads(), Math.max(table.scene.ground.meshQuads(), table.scene.ground.mistQuads())));
                }
            }
            FRAME.add(new Shown(table, floor, uniform));
            mostQuads = Math.max(mostQuads, prepareFronts(entry.getKey(), table, camera, seconds, partial));
        }
        if (FRAME.isEmpty())
            return;
        var sequence = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices = sequence.getBuffer(mostQuads * 6);
        indexType = sequence.type();
    }

    static DynamicTexture blank()
    {
        var blank = new DynamicTexture(() -> "Conquest blank", 1, 1, true);
        blank.getPixels().setPixel(0, 0, 0xFF000000);
        blank.upload();
        return blank;
    }

    /** Hangs the globes of its wars before whoever leans over it. */
    private static int prepareFronts(BlockPos anchor, Table table, CameraRenderState camera, float seconds, float partial)
    {
        var leaned = WarLean.current();
        if (leaned == null || !leaned.anchor().equals(anchor))
            return 0;
        var most = new int[1];
        leaned.eachHung((war, at, radius) ->
        {
            var globe = table.fronts.globe(war);
            if (globe != null)
                most[0] = Math.max(most[0], AdriftRender.prepareAhead(globe, at, (float) radius * (1 + FRONT_NEARS * globe.near(partial)), (float) radius / FrontRow.RADIUS,
                        globe.there(partial), camera, seconds));
        });
        return most[0];
    }

    public static void draw(RenderPass pass)
    {
        if (FRAME.isEmpty() || indices == null || blank == null)
            return;
        pass.pushDebugGroup(() -> "Conquest tables");
        for (var shown : FRAME)
            quads(pass, WarPipelines.FLOOR, shown.floor, shown.table.floor, shown.table.floorQuads, () -> textures(pass, blank, blank));
        eachLand(shown -> quads(pass, WarPipelines.LAND, shown.uniform, shown.table.scene.ground.mesh(), shown.table.scene.ground.meshQuads(),
                () -> textures(pass, shown.table.scene.ground.cells(), shown.table.scene.chain())));
        eachLand(shown ->
        {
            if (shown.table.scene.pulled() && shown.table.scene.ground.roots() != null)
                quads(pass, WarPipelines.ROOTS, shown.uniform, shown.table.scene.ground.roots(), shown.table.scene.ground.rootQuads(),
                        () -> textures(pass, shown.table.scene.ground.cells(), shown.table.scene.chain()));
        });
        eachLand(shown -> quads(pass, WarPipelines.MIST, shown.uniform, shown.table.scene.ground.mist(), shown.table.scene.ground.mistQuads(), () ->
        {
        }));
        if (!AdriftRender.idle())
            AdriftRender.draw(pass, indices, indexType);
        pass.popDebugGroup();
        FRAME.clear();
    }

    private static void eachLand(Consumer<Shown> draw)
    {
        for (var shown : FRAME)
            if (shown.table.scene != null && !shown.table.scene.gone() && shown.table.scene.ground.ready() && shown.table.scene.chain() != null)
                draw.accept(shown);
    }

    static void textures(RenderPass pass, DynamicTexture cells, DynamicTexture chain)
    {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        pass.setUniform(WarPipelines.CELLS_SAMPLER, cells.getTextureView(), sampler);
        pass.setUniform(WarPipelines.CHAIN_SAMPLER, chain.getTextureView(), sampler);
    }

    private static void quads(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniform, GpuBuffer vertices, int quads, Runnable textures)
    {
        quads(pass, pipeline, uniform, vertices, quads, indices, indexType, textures);
    }

    static void quads(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniform, GpuBuffer vertices, int quads, GpuBuffer indices, IndexType indexType, Runnable textures)
    {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform(WarPipelines.TABLE_UNIFORM, uniform);
        textures.run();
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(indices, indexType);
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var state = context.levelState();
        float partial = state.worldPartialTicks;
        for (var table : TABLES.values())
        {
            daylight(table, context, partial);
            if (table.adriftPresence(partial) > 0)
                AdriftLook.submit(context, table.footprint, table.adrift, table.fronts, table.adriftPresence(partial),
                        seconds(state.cameraRenderState.cameraEntityPartialTicks), state.cameraRenderState.cameraEntityPartialTicks);
            var place = table.place();
            if (table.scene == null || place == null || table.presence(partial) <= 0)
                continue;
            var corner = OculusRenderer.surface(table.footprint);
            var pose = table.scene.pose(partial);
            var brush = new WarBrush(place, GlowDraw.relative(corner.x, corner.y, corner.z, state.cameraRenderState.pos), pose);
            float time = GameClock.looping(ticks, partial);
            float presence = Math.clamp(table.landPresence(partial) * 3 - 2, 0, 1);
            if (pose != null && presence >= 1)
                new HaulFigures(table.scene.ground, table.footprint, pose, brush, time).submit(context.poseStack(), context.submitNodeCollector());
            if (pose != null && pose.gone())
                continue;
            new WarFigures(table.scene, table.scene.ground.land(), brush, time, partial, presence).submit(context.poseStack(), context.submitNodeCollector());
            if (presence >= 1)
                new MorningFigures(table.scene, brush, time, partial).submit(context.poseStack(), context.submitNodeCollector());
            if (presence >= 1)
                new RiteFigures(table.scene, brush, time, partial).submit(context.poseStack(), context.submitNodeCollector());
        }
    }

    private static void daylight(Table table, LevelRenderContext context, float partial)
    {
        float held = SeamLight.shown(table, table.daylight, GameClock.exact(ticks, partial)) * (1 - table.dark.dark(partial));
        if (held <= 0 || table.seam == null)
            return;
        var eye = context.levelState().cameraRenderState.pos;
        var footprint = table.footprint;
        var corner = GlowDraw.relative(footprint.minX(), footprint.y(), footprint.minZ(), eye);
        double away = new Vec3(footprint.centerX(), footprint.y(), footprint.centerZ()).distanceTo(eye);
        SeamLight.submit(context.poseStack(), context.submitNodeCollector(), table.seam, new Matrix4f().translation(corner), Betterment.LENS, held, GameClock.looping(ticks, partial), away);
    }

    /** A war's land as it lies on its table, whose corner is in the world. */
    record Spread(WarScene scene, WarLand land, LandPlace place, Vec3 corner)
    {
        Vec3 world(float x, float y, float z)
        {
            return corner.add(place.x() + x * place.cell(), y * place.cell(), place.z() + z * place.cell());
        }

        Vec3 cells(Vec3 world)
        {
            return world.subtract(corner).subtract(place.x(), 0, place.z()).scale(1 / place.cell());
        }
    }

    static @Nullable Spread spread(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        var place = table == null || !table.awake ? null : table.place();
        return place == null ? null : new Spread(table.scene, table.scene.ground.land(), place, OculusRenderer.surface(table.footprint));
    }

    /** Which table with a war on it a look falls on, on its land or on the table under that. */
    static @Nullable BlockPos aimed(Vec3 eye, Vec3 to)
    {
        for (var anchor : TABLES.keySet())
        {
            var spread = spread(anchor);
            if (spread == null)
                continue;
            var footprint = TABLES.get(anchor).footprint;
            var table = new AABB(footprint.minX(), footprint.y(), footprint.minZ(), footprint.minX() + footprint.width(),
                    spread.corner.y + STANDS_OUT * spread.place.cell(), footprint.minZ() + footprint.depth());
            if (table.contains(eye) || table.clip(eye, to).isPresent())
                return anchor;
        }
        return null;
    }

    /** Which table whose lights have gone out a look falls on. */
    static @Nullable BlockPos darkAimed(Vec3 eye, Vec3 to)
    {
        for (var entry : TABLES.entrySet())
        {
            var footprint = entry.getValue().footprint;
            if (entry.getValue().dark.out() && new AABB(footprint.minX(), footprint.y(), footprint.minZ(), footprint.minX() + footprint.width(),
                    OculusRenderer.surface(footprint).y, footprint.minZ() + footprint.depth()).clip(eye, to).isPresent())
                return entry.getKey();
        }
        return null;
    }

    private static Vec3 middle(Table table)
    {
        return OculusRenderer.surface(table.footprint).add(table.footprint.width() / 2D, 0, table.footprint.depth() / 2D);
    }

    /** The middle of a table's top, null once it is gone. */
    static @Nullable Vec3 middle(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null || !table.awake ? null : middle(table);
    }

    static void quench(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        if (table != null)
            table.dark.quench();
    }

    /** How dark the table anchored there has gone, for tests. */
    public static float dark(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null ? 0 : table.dark.dark(1);
    }

    /** Where the middle of a territory lies in the world on the table anchored there, or null while its land isn't shown. */
    public static @Nullable Vec3 standing(BlockPos anchor, int territory)
    {
        var spread = spread(anchor);
        if (spread == null)
            return null;
        var middle = spread.land.plan.territory(territory);
        return spread.world(middle.x() + 0.5F, Math.max(0, spread.land.top(middle.x(), middle.z())), middle.z() + 0.5F);
    }

    /** What the table a block is part of shows, in words. */
    public static List<WarWords.Line> told(BlockPos part)
    {
        return TABLES.values().stream().filter(table -> table.awake && table.footprint.y() == part.getY() && table.footprint.contains(part.getX(), part.getZ())).findFirst()
                .map(table -> table.dark.out() ? WarWords.dark() : table.scene == null ? WarWords.adrift(!table.adrift.globes().isEmpty()) : WarWords.war(table.scene.sight())).orElse(List.of());
    }

    /** How far into its war the table anchored there has heard, or -1 while it shows none. */
    public static int second(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null || table.scene == null ? -1 : table.scene.sight().second();
    }

    /** How many seconds the chains of a haul shown there have pulled, or -1 before any do, for tests. */
    public static double pulled(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null || table.scene == null ? -1 : table.scene.pulledFor();
    }

    /** The rite the table anchored there shows on a territory, for tests. */
    public static @Nullable Aid poured(BlockPos anchor, int territory)
    {
        var table = TABLES.get(anchor);
        var look = table == null || table.scene == null ? null : table.scene.look(territory, 1);
        return look == null ? null : look.aid();
    }

    /** How bright the daylight of the world's champion is on the table anchored there, for tests. */
    public static float morning(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null || table.scene == null ? 0 : table.scene.morning.light(1);
    }

    /** How rose its landing's edge has gone, for tests. */
    public static float storm(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        return table == null || table.scene == null ? 0 : table.scene.storm(1);
    }

    /** Where its champion stands in the world, for tests. */
    public static @Nullable Vec3 champion(BlockPos anchor)
    {
        var spread = spread(anchor);
        if (spread == null)
            return null;
        var morning = spread.scene.morning;
        return spread.world(morning.x(1), morning.y(1), morning.z(1));
    }

    /** Which war the table anchored there shows and how far into it, for tests. */
    public static String describe(BlockPos anchor)
    {
        var table = TABLES.get(anchor);
        if (table == null)
            return "no lens";
        if (table.scene == null)
            return "no war, presence %.2f, %s".formatted(table.presence, table.adrift.globes().stream()
                    .map(globe -> "%s %s of the %s %s".formatted(globe.world.size(), globe.world.land(), globe.world.people(),
                            globe.leaving() ? "leaving" : globe.there(1) >= 1 ? "there" : "coming")).toList());
        var sight = table.scene.sight();
        return "second %d, %s, %d hosts, land %s, presence %.2f".formatted(sight.second(), sight.alarm(), sight.hosts().size(),
                table.scene.ground.ready() ? "shown" : "building",
                table.presence);
    }

    /** Where the world adrift in a place hangs over the table anchored there, or null while none does, for tests. */
    public static @Nullable Vec3 hanging(BlockPos anchor, int place, Vec3 eye)
    {
        var table = TABLES.get(anchor);
        return table == null ? null : table.adrift.globes().stream().filter(globe -> globe.place == place && !globe.leaving() && globe.there(1) >= 1)
                .map(globe -> AdriftScene.middle(table.footprint, globe, eye, seconds(1), 1)).findFirst().orElse(null);
    }

    public static void clear()
    {
        AdriftLook.clear();
        WarLean.clear();
        TABLES.values().forEach(Table::close);
        TABLES.clear();
        GROUNDS.values().forEach(WarGround::close);
        GROUNDS.clear();
        FRAME.clear();
    }
}
