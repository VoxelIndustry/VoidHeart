package net.voxelindustry.voidheart.common.content.carving;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The carvings laid in one level. Few and small, so every player in the level is told all of them whenever one changes.
 */
public class Carvings extends SavedData
{
    private record Saved(int next, List<Carving> carvings)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("next", 1).forGetter(Saved::next),
                Carving.CODEC.listOf().optionalFieldOf("carvings", List.of()).forGetter(Saved::carvings)
        ).apply(instance, Saved::new));
    }

    public static final Codec<Carvings> CODEC = Saved.CODEC.xmap(saved -> new Carvings(saved.next(), saved.carvings()),
            carvings -> new Saved(carvings.next, List.copyOf(carvings.byId.values())));

    public static final SavedDataType<Carvings> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "carvings"), Carvings::new, CODEC, null);

    /** How often, in ticks, the walls under carvings are checked for blocks that went without anyone breaking them, such as by an explosion or a piston. */
    private static final int WALL_CHECK_TICKS = 20;
    private static final float LAY_VOLUME = 0.8F;
    private static final float LAY_PITCH = 0.7F;
    private static final float WHOLE_VOLUME = 1.0F;
    private static final float WHOLE_PITCH = 0.6F;

    private final Map<Integer, Carving> byId = new LinkedHashMap<>();
    private int next;

    public Carvings()
    {
        this(1, List.of());
    }

    private Carvings(int next, List<Carving> carvings)
    {
        this.next = next;
        for (var carving : carvings)
            byId.put(carving.id(), carving);
    }

    public static Carvings get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static void register()
    {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) ->
        {
            if (level instanceof ServerLevel server)
                get(server).checkWall(server, pos);
        });
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % WALL_CHECK_TICKS == 0)
                get(level).checkWalls(level);
            CarvingReading.tick(level);
        });
    }

    public Collection<Carving> all()
    {
        return Collections.unmodifiableCollection(byId.values());
    }

    public boolean hasComplete()
    {
        for (var carving : byId.values())
            if (carving.isComplete())
                return true;
        return false;
    }

    /**
     * Lays a fragment where it was held, beginning a carving or adding to one.
     *
     * @return what refused it, or null once it is laid
     */
    public CarvingPlacement.@Nullable Refusal lay(ServerLevel level, CarvingKind kind, BlockPos pos, Direction face, Vec3 hit)
    {
        var target = CarvingPlacement.target(kind, byId.values(), pos, face, hit);
        Carving laid;
        switch (target)
        {
            case CarvingPlacement.Refusal refusal ->
            {
                return refusal;
            }
            case CarvingPlacement.Fill fill ->
            {
                if (!holds(level, fill.carving(), fill.cell()))
                    return CarvingPlacement.Refusal.BROKEN_WALL;
                laid = fill.carving().with(fill.cell());
            }
            case CarvingPlacement.Start start ->
            {
                if (!isWall(level, start.frame()))
                    return CarvingPlacement.Refusal.NOT_A_WALL;
                laid = Carving.begun(next++, kind, start.frame(), start.cell());
            }
        }
        byId.put(laid.id(), laid);
        setDirty();
        broadcast(level);

        var at = laid.frame().centre();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_TILES_PLACE, SoundSource.BLOCKS, LAY_VOLUME, LAY_PITCH);
        if (laid.isComplete())
        {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, WHOLE_VOLUME, WHOLE_PITCH);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, WHOLE_VOLUME, WHOLE_PITCH);
        }
        return null;
    }

    /** Whether every block of the panel shows a whole face that nothing stands against. */
    public static boolean isWall(Level level, CarvingFrame frame)
    {
        for (var pos : frame.blocks())
            if (!holds(level, pos, frame.facing()))
                return false;
        return true;
    }

    /** Whether every block the cell lies on still holds it. */
    private static boolean holds(Level level, Carving carving, int cell)
    {
        var frame = carving.frame();
        long blocks = carving.kind().pattern().blocksOf(cell);
        for (int row = 0; row < frame.blocksTall(); row++)
            for (int column = 0; column < frame.blocksWide(); column++)
                if ((blocks & 1L << (row * frame.blocksWide() + column)) != 0 && !holds(level, frame.block(column, row), frame.facing()))
                    return false;
        return true;
    }

    private static boolean holds(Level level, BlockPos pos, Direction facing)
    {
        var front = pos.relative(facing);
        return level.getBlockState(pos).isFaceSturdy(level, pos, facing)
               && !level.getBlockState(front).isFaceSturdy(level, front, facing.getOpposite());
    }

    private void checkWall(ServerLevel level, BlockPos changed)
    {
        for (var carving : List.copyOf(byId.values()))
        {
            var cell = carving.frame().cellOf(changed);
            if (cell != null)
                loseFrom(level, carving, List.of(changed));
        }
    }

    private void checkWalls(ServerLevel level)
    {
        for (var carving : List.copyOf(byId.values()))
        {
            if (!level.isLoaded(carving.frame().anchor()))
                continue;
            var gone = new ArrayList<BlockPos>();
            for (var pos : carving.frame().blocks())
                if (level.isLoaded(pos) && !level.getBlockState(pos).isFaceSturdy(level, pos, carving.frame().facing()))
                    gone.add(pos);
            if (!gone.isEmpty())
                loseFrom(level, carving, gone);
        }
    }

    /** Drops the fragments lying on blocks that no longer hold them. */
    private void loseFrom(ServerLevel level, Carving carving, List<BlockPos> blocks)
    {
        var frame = carving.frame();
        long bits = 0;
        for (var pos : blocks)
        {
            if (level.getBlockState(pos).isFaceSturdy(level, pos, frame.facing()))
                continue;
            var cell = frame.cellOf(pos);
            if (cell != null)
                bits |= 1L << (cell[1] * frame.blocksWide() + cell[0]);
        }
        if (bits == 0)
            return;
        var left = carving.without(bits);
        int lost = carving.count() - left.count();
        if (lost == 0)
            return;

        var item = CarvingFragmentItem.of(carving.kind());
        if (item != null)
        {
            var drop = blocks.getFirst();
            Block.popResourceFromFace(level, drop, frame.facing(), new ItemStack(item, lost));
        }
        if (left.count() == 0)
            byId.remove(carving.id());
        else
            byId.put(carving.id(), left);
        setDirty();
        broadcast(level);
    }

    /** Fills every cell of the carving, for review. */
    public void complete(ServerLevel level, Carving carving)
    {
        var whole = carving;
        for (int cell = 0; cell < carving.kind().pieces(); cell++)
            whole = whole.with(cell);
        byId.put(whole.id(), whole);
        setDirty();
        broadcast(level);
    }

    /** Sets a carving as given, for review. */
    public void put(ServerLevel level, Carving carving)
    {
        byId.put(carving.id(), carving);
        next = Math.max(next, carving.id() + 1);
        setDirty();
        broadcast(level);
    }

    public void remove(ServerLevel level, Carving carving)
    {
        byId.remove(carving.id());
        setDirty();
        broadcast(level);
    }

    public @Nullable Carving nearest(Vec3 to, double range)
    {
        Carving best = null;
        double bestDistance = range * range;
        for (var carving : byId.values())
        {
            double distance = carving.frame().centre().distanceToSqr(to);
            if (distance <= bestDistance)
            {
                bestDistance = distance;
                best = carving;
            }
        }
        return best;
    }

    private void broadcast(ServerLevel level)
    {
        var payload = new CarvingPayloads.Laid(List.copyOf(byId.values()));
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static void send(ServerPlayer player)
    {
        ServerPlayNetworking.send(player, new CarvingPayloads.Laid(List.copyOf(get(player.level()).byId.values())));
    }
}
