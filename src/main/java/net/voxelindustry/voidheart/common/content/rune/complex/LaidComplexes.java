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

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The complexes laid in one level, kept with it and sent whole to every player in it whenever they change, or when a player arrives.
 */
public class LaidComplexes extends SavedData
{
    private record Saved(int next, List<LaidComplex> complexes, List<FacePower> powers)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("next", 0).forGetter(Saved::next),
                LaidComplex.CODEC.listOf().optionalFieldOf("complexes", List.of()).forGetter(Saved::complexes),
                FacePower.CODEC.listOf().optionalFieldOf("powers", List.of()).forGetter(Saved::powers)
        ).apply(instance, Saved::new));
    }

    public static final Codec<LaidComplexes> CODEC = Saved.CODEC.xmap(saved -> new LaidComplexes(saved.next(), saved.complexes(), saved.powers()),
            laid -> new Saved(laid.next, laid.complexes, List.copyOf(laid.powers.values())));
    public static final SavedDataType<LaidComplexes> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rune_complexes"), LaidComplexes::new, CODEC, null);

    /** Blocks from a complex within which players are shown it firing. */
    private static final int SEEN = 96;

    private int next;
    private final List<LaidComplex> complexes = new ArrayList<>();
    /** What each complex laid by a player runs on; those laid for review run on nothing and never go dark. */
    private final Map<Integer, FacePower> powers = new HashMap<>();
    private Set<Integer> dark = Set.of();
    private @Nullable Map<BlockPos, List<LaidComplex>> byBlock;
    private @Nullable Map<BlockPos, List<LaidComplex>> byFront;

    public LaidComplexes()
    {
    }

    private LaidComplexes(int next, List<LaidComplex> complexes, List<FacePower> powers)
    {
        this.next = next;
        this.complexes.addAll(complexes);
        for (var power : powers)
            if (complexes.stream().anyMatch(complex -> complex.id() == power.complex()))
                this.powers.put(power.complex(), power);
        dark = darkNow();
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

    public boolean isEmpty()
    {
        return complexes.isEmpty();
    }

    public @Nullable FacePower power(int complex)
    {
        return powers.get(complex);
    }

    public Set<Integer> dark()
    {
        return dark;
    }

    /**
     * Lays a complex built for the id it is given, running on {@code power} from then on.
     */
    public LaidComplex lay(ServerLevel level, Function<Integer, LaidComplex> build, FacePower power)
    {
        int id = next;
        powers.put(id, power.withComplex(id));
        return lay(level, build);
    }

    /** The complexes with a node or a line on any face of this block. */
    public List<LaidComplex> on(BlockPos block)
    {
        if (byBlock == null)
        {
            byBlock = new HashMap<>();
            for (var complex : complexes)
            {
                var blocks = new HashSet<BlockPos>();
                complex.nodes().forEach(node -> node.faces().forEach(face -> blocks.add(face.block())));
                complex.lines().forEach(line -> line.faces().forEach(face -> blocks.add(face.block())));
                blocks.forEach(pos -> byBlock.computeIfAbsent(pos, key -> new ArrayList<>()).add(complex));
            }
        }
        return byBlock.getOrDefault(block, List.of());
    }

    /**
     * The complexes running on power that answer relays for this open block, in front of the first face of any of their runes. A floor rune and a wall rune
     * beside it may both look onto the same block.
     */
    public List<LaidComplex> inFront(BlockPos pos)
    {
        return fronts().getOrDefault(pos, List.of());
    }

    public List<BlockPos> frontsWithin(BlockPos origin, int range)
    {
        var found = new ArrayList<BlockPos>();
        var centre = Vec3.atCenterOf(origin);
        for (var pos : fronts().keySet())
            if (Vec3.atCenterOf(pos).distanceTo(centre) <= range)
                found.add(pos);
        return found;
    }

    private Map<BlockPos, List<LaidComplex>> fronts()
    {
        if (byFront == null)
        {
            byFront = new HashMap<>();
            for (var complex : complexes)
                if (powers.containsKey(complex.id()))
                    for (var node : complex.nodes())
                    {
                        var face = node.faces().getFirst();
                        var fed = byFront.computeIfAbsent(face.block().relative(face.facing()), key -> new ArrayList<>());
                        if (!fed.contains(complex))
                            fed.add(complex);
                    }
        }
        return byFront;
    }

    /**
     * Erases one complex, leaving any other on the same blocks.
     */
    public void erase(ServerLevel level, int id)
    {
        if (complexes.removeIf(complex -> complex.id() == id))
            changed(level);
    }

    /**
     * Erases every complex with a face on this block, as breaking it does, giving nothing back.
     *
     * @return how many were erased
     */
    public int eraseOn(ServerLevel level, BlockPos block)
    {
        var doomed = on(block).stream().map(LaidComplex::id).collect(Collectors.toSet());
        if (doomed.isEmpty())
            return 0;
        complexes.removeIf(complex -> doomed.contains(complex.id()));
        changed(level);
        return doomed.size();
    }

    /**
     * Call after a complex's charge changed: saves it, and tells players when it went dark or lit again.
     */
    public void powerChanged(ServerLevel level)
    {
        setDirty();
        var now = darkNow();
        if (now.equals(dark))
            return;
        dark = now;
        var payload = new ComplexPayloads.Dark(List.copyOf(dark));
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private Set<Integer> darkNow()
    {
        var found = new HashSet<Integer>();
        for (var complex : complexes)
        {
            var power = powers.get(complex.id());
            if (power != null && complex.nodes().stream().noneMatch(node -> power.canPay(node.rune())))
                found.add(complex.id());
        }
        return Set.copyOf(found);
    }

    private void changed(ServerLevel level)
    {
        powers.keySet().retainAll(complexes.stream().map(LaidComplex::id).collect(Collectors.toSet()));
        byBlock = null;
        byFront = null;
        setDirty();
        sync(level);
    }

    /**
     * Lays a complex built for the id it is given.
     */
    public LaidComplex lay(ServerLevel level, Function<Integer, LaidComplex> build)
    {
        var complex = build.apply(next++);
        complexes.add(complex);
        changed(level);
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
            changed(level);
        return lifted;
    }

    /** The laid complex with a node nearest a point, within {@code radius} blocks, or null. */
    public @Nullable LaidComplex nearest(BlockPos centre, int radius)
    {
        return nearest(centre, radius, complex -> true);
    }

    /** The nearest laid complex that {@code wanted} accepts, within {@code radius} blocks, or null. */
    public @Nullable LaidComplex nearest(BlockPos centre, int radius, Predicate<LaidComplex> wanted)
    {
        LaidComplex best = null;
        double bestDistance = (double) radius * radius;
        for (var complex : complexes)
        {
            if (!wanted.test(complex))
                continue;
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
        }
        return best;
    }

    /** Shows every player in the level, near enough to see it, a complex firing from one of its nodes and on through the rest. */
    public static void fire(ServerLevel level, LaidComplex complex, int node)
    {
        fire(level, complex, node, -1, true);
    }

    /**
     * Shows every player in the level, near enough to see it, one node of a complex acting.
     *
     * @param entry  the line whose message woke it, or -1
     * @param onward whether the light runs on into the nodes downstream
     */
    public static void fire(ServerLevel level, LaidComplex complex, int node, int entry, boolean onward)
    {
        var payload = new ComplexPayloads.Fire(complex.id(), node, entry, onward);
        var at = complex.nodes().getFirst().faces().getFirst().block();
        for (var player : level.players())
            if (player.blockPosition().distSqr(at) < SEEN * SEEN)
                ServerPlayNetworking.send(player, payload);
    }

    private void sync(ServerLevel level)
    {
        dark = darkNow();
        var payload = new ComplexPayloads.Laid(complexes(), List.copyOf(dark));
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static void send(ServerPlayer player)
    {
        var laid = get(player.level());
        ServerPlayNetworking.send(player, new ComplexPayloads.Laid(laid.complexes(), List.copyOf(laid.dark)));
    }
}
