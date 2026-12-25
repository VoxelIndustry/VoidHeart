package net.voxelindustry.voidheart.common.world.overworld.ruin;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeys;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Lays the complexes of rune ruins. A ruin is written by a worldgen thread, which can't lay one, so it is laid on the first tick its chunk is loaded, once:
 * one broken since is never laid again.
 */
public final class RuneRuins
{
    /** Set on the chunk of a ruin whose complex was laid. */
    private static final AttachmentType<Boolean> LAID = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "rune_ruin_laid"),
            builder -> builder.persistent(Codec.BOOL));

    private static final Map<ResourceKey<Level>, Set<ChunkPos>> WAITING = new HashMap<>();

    private RuneRuins()
    {
    }

    public static void register()
    {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
        {
            if (piece(chunk) != null && !chunk.hasAttached(LAID))
                WAITING.computeIfAbsent(level.dimension(), key -> new LinkedHashSet<>()).add(chunk.getPos());
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) ->
        {
            var waiting = WAITING.get(level.dimension());
            if (waiting != null)
                waiting.remove(chunk.getPos());
        });
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            var waiting = WAITING.get(level.dimension());
            if (waiting == null || waiting.isEmpty())
                return;
            for (var pos : List.copyOf(waiting))
            {
                // One out of reach but not unloaded comes back with no load of its own, so it stays waiting until it unloads
                var chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk == null)
                    continue;
                waiting.remove(pos);
                var piece = chunk.hasAttached(LAID) ? null : piece(chunk);
                if (piece == null)
                    continue;
                chunk.setAttached(LAID, true);
                chunk.markUnsaved();
                lay(level, piece.plan(), piece.corner());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
    }

    private static @Nullable RuneRuinPiece piece(LevelChunk chunk)
    {
        for (var start : chunk.getAllStarts().values())
            for (var piece : start.getPieces())
                if (piece instanceof RuneRuinPiece ruin)
                    return ruin;
        return null;
    }

    /** Builds a ruin whole, for review. */
    public static @Nullable LaidComplex build(ServerLevel level, RuneRuinPlan.Kind kind, Rotation turn, long seed, BlockPos corner)
    {
        var plan = RuneRuinPlan.of(kind, seed).turned(turn);
        RuneRuinBlocks.write(level, plan, corner, RandomSource.create(seed), pos -> true);
        return lay(level, plan, corner);
    }

    private static @Nullable LaidComplex lay(ServerLevel level, RuneRuinPlan plan, BlockPos corner)
    {
        var layout = plan.layout();
        if (!layout.complete())
        {
            VoidHeart.LOGGER.warning("The complex of the " + plan.kind().getSerializedName() + " ruin at " + corner + " found no room");
            return null;
        }
        var design = plan.kind().pattern().design();
        return LaidComplexes.get(level).lay(level, id -> placed(plan.kind(), LaidComplex.of(id, design.nodes(), design.graph(), layout), corner), FacePower.ruin());
    }

    private static LaidComplex placed(RuneRuinPlan.Kind kind, LaidComplex complex, BlockPos corner)
    {
        var nodes = new ArrayList<LaidComplex.Node>();
        for (int node = 0; node < complex.nodes().size(); node++)
        {
            var laid = complex.nodes().get(node);
            // The planter and the harvester are keyed to seeds, as whoever lays a Crop Farm is told to
            boolean seeds = kind == RuneRuinPlan.Kind.PLOT && node < 2;
            nodes.add(new LaidComplex.Node(laid.rune(), moved(laid.faces(), corner), seeds ? RuneKeys.of(Items.WHEAT_SEEDS) : null));
        }
        return new LaidComplex(complex.id(), nodes,
                complex.lines().stream().map(line -> new LaidComplex.Line(line.from(), line.to(), moved(line.faces(), corner))).toList());
    }

    private static List<RuneFace> moved(List<RuneFace> faces, BlockPos corner)
    {
        return faces.stream().map(face -> new RuneFace(face.block().offset(corner), face.facing())).toList();
    }
}
