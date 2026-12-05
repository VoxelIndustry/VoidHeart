package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The complexes laid in one level, kept with it and sent whole to every player in it whenever they change, or when a player arrives.
 */
public class LaidComplexes extends SavedData
{
    private record Saved(int next, List<LaidComplex> complexes)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("next", 0).forGetter(Saved::next),
                LaidComplex.CODEC.listOf().optionalFieldOf("complexes", List.of()).forGetter(Saved::complexes)
        ).apply(instance, Saved::new));
    }

    public static final Codec<LaidComplexes> CODEC = Saved.CODEC.xmap(saved -> new LaidComplexes(saved.next(), saved.complexes()),
            laid -> new Saved(laid.next, laid.complexes));
    public static final SavedDataType<LaidComplexes> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rune_complexes"), LaidComplexes::new, CODEC, null);

    /** Blocks from a complex within which players are shown it firing. */
    private static final int SEEN = 96;

    private int next;
    private final List<LaidComplex> complexes = new ArrayList<>();

    public LaidComplexes()
    {
    }

    private LaidComplexes(int next, List<LaidComplex> complexes)
    {
        this.next = next;
        this.complexes.addAll(complexes);
    }

    public static LaidComplexes get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static void register()
    {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        // Respawning, even into another level, makes a new player without changing level, so its complexes are sent again
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
    }

    public List<LaidComplex> complexes()
    {
        return List.copyOf(complexes);
    }

    /**
     * Lays a complex built for the id it is given.
     */
    public LaidComplex lay(ServerLevel level, Function<Integer, LaidComplex> build)
    {
        var complex = build.apply(next++);
        complexes.add(complex);
        setDirty();
        sync(level);
        return complex;
    }

    /**
     * Lifts every complex with a node within {@code radius} blocks of {@code centre}.
     *
     * @return how many were lifted
     */
    public int lift(ServerLevel level, BlockPos centre, int radius)
    {
        long range = (long) radius * radius;
        int before = complexes.size();
        complexes.removeIf(complex -> complex.nodes().stream()
                .anyMatch(node -> node.faces().stream().anyMatch(face -> face.block().distSqr(centre) <= range)));
        int lifted = before - complexes.size();
        if (lifted > 0)
        {
            setDirty();
            sync(level);
        }
        return lifted;
    }

    /** The laid complex with a node nearest a point, within {@code radius} blocks, or null. */
    public @Nullable LaidComplex nearest(BlockPos centre, int radius)
    {
        LaidComplex best = null;
        double bestDistance = (double) radius * radius;
        for (var complex : complexes)
            for (var node : complex.nodes())
                for (var face : node.faces())
                {
                    double distance = face.block().distSqr(centre);
                    if (distance <= bestDistance)
                    {
                        bestDistance = distance;
                        best = complex;
                    }
                }
        return best;
    }

    /** Shows every player in the level, near enough to see it, a complex firing from one of its nodes. */
    public static void fire(ServerLevel level, LaidComplex complex, int node)
    {
        var payload = new ComplexPayloads.Fire(complex.id(), node);
        var at = complex.nodes().getFirst().faces().getFirst().block();
        for (var player : level.players())
            if (player.blockPosition().distSqr(at) < SEEN * SEEN)
                ServerPlayNetworking.send(player, payload);
    }

    private void sync(ServerLevel level)
    {
        var payload = new ComplexPayloads.Laid(complexes());
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static void send(ServerPlayer player)
    {
        ServerPlayNetworking.send(player, new ComplexPayloads.Laid(get(player.level()).complexes()));
    }
}
