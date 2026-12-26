package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.content.rune.face.FaceRunes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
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
 * The complexes laid in one level. Each is kept with its home chunk ({@link LaidComplex#home}) and only known here while that chunk is loaded, so a complex in
 * an unloaded chunk sleeps; a player is sent the complexes of each chunk as it is sent that chunk, and told again when they change. The level itself keeps only
 * the next id, so ids stay unique, and complexes laid before they were kept by chunk, until each one's home chunk is read back holding it.
 */
public class LaidComplexes extends SavedData
{
    /** What one chunk keeps: the complexes whose home it is and what those run on. */
    public record ChunkComplexes(List<LaidComplex> complexes, List<FacePower> powers)
    {
        public static final Codec<ChunkComplexes> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LaidComplex.CODEC.listOf().optionalFieldOf("complexes", List.of()).forGetter(ChunkComplexes::complexes),
                FacePower.CODEC.listOf().optionalFieldOf("powers", List.of()).forGetter(ChunkComplexes::powers)
        ).apply(instance, ChunkComplexes::new));

        public ChunkComplexes
        {
            complexes = List.copyOf(complexes);
            powers = List.copyOf(powers);
        }
    }

    public static final AttachmentType<ChunkComplexes> CHUNK = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "rune_complexes"),
            builder -> builder.persistent(ChunkComplexes.CODEC));

    private record Saved(int next, List<LaidComplex> complexes, List<FacePower> powers)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("next", 0).forGetter(Saved::next),
                LaidComplex.CODEC.listOf().optionalFieldOf("complexes", List.of()).forGetter(Saved::complexes),
                FacePower.CODEC.listOf().optionalFieldOf("powers", List.of()).forGetter(Saved::powers)
        ).apply(instance, Saved::new));
    }

    public static final Codec<LaidComplexes> CODEC = Saved.CODEC.xmap(saved -> new LaidComplexes(saved.next(), saved.complexes(), saved.powers()),
            laid -> new Saved(laid.next, laid.unhomed, laid.unhomed.stream().map(complex -> laid.unhomedPowers.get(complex.id())).filter(power -> power != null).toList()));
    public static final SavedDataType<LaidComplexes> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "rune_complexes"), LaidComplexes::new, CODEC, null);

    private int next;
    /** Complexes the level kept itself before chunks did, waiting for their home chunk to load and take them. */
    private final List<LaidComplex>       unhomed       = new ArrayList<>();
    private final Map<Integer, FacePower> unhomedPowers = new HashMap<>();
    private final Migration               migration     = new Migration();

    /** The complexes whose home chunk is loaded. */
    private final List<LaidComplex> complexes = new ArrayList<>();
    /** What each loaded complex laid by a player runs on; those laid for review run on nothing and never go dark. */
    private final Map<Integer, FacePower> powers = new HashMap<>();
    private Set<Integer> dark = Set.of();
    private Set<Integer> inked = Set.of();
    private @Nullable Map<BlockPos, List<LaidComplex>> byBlock;
    private @Nullable Map<BlockPos, List<LaidComplex>> byFront;
    private boolean lookStale;

    public LaidComplexes()
    {
    }

    private LaidComplexes(int next, List<LaidComplex> unhomed, List<FacePower> powers)
    {
        this.next = next;
        this.unhomed.addAll(unhomed);
        for (var power : powers)
            if (unhomed.stream().anyMatch(complex -> complex.id() == power.complex()))
                this.unhomedPowers.put(power.complex(), power);
    }

    public static LaidComplexes get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static void register()
    {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> get(level).loaded(chunk));
        ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> get(level).unloaded(chunk));
        ServerTickEvents.END_LEVEL_TICK.register(level -> get(level).freshenLook(level));
        // The complexes themselves go out with each chunk; which are dark is told for the whole level
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendLook(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> sendLook(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> sendLook(newPlayer));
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

    public Set<Integer> inked()
    {
        return inked;
    }

    // Chunks coming and going

    private void loaded(LevelChunk chunk)
    {
        long home = chunk.getPos().pack();
        var kept = chunk.getAttached(CHUNK);
        boolean changed = false;
        if (kept != null)
        {
            var known = complexes.stream().map(LaidComplex::id).collect(Collectors.toSet());
            for (var complex : kept.complexes())
            {
                // An id a chunk holds is never handed out again, should the counter have been saved behind it
                if (complex.id() >= next)
                {
                    next = complex.id() + 1;
                    setDirty();
                }
                if (known.add(complex.id()))
                {
                    complexes.add(complex);
                    changed = true;
                }
            }
            for (var power : kept.powers())
                powers.putIfAbsent(power.complex(), power);
            // A complex the chunk was read back holding, in a later run than the one it was moved into the chunk in, is safe on it, so the level's own copy
            // may go
            var held = kept.complexes().stream().map(LaidComplex::id).collect(Collectors.toSet());
            if (unhomed.removeIf(complex -> complex.home() == home && held.contains(complex.id()) && migration.proven(complex.id())))
                forgetUnhomed();
        }
        // Complexes the level kept before chunks did move into their home chunk as it loads. The level keeps its own copy until the chunk is read back
        // holding them in a later run, since chunks are written apart from the level's data, and within one run a chunk may be read back from a write not
        // yet on disk
        boolean took = false;
        var known = complexes.stream().map(LaidComplex::id).collect(Collectors.toSet());
        for (var complex : unhomed)
        {
            // One the chunk already took is not taken twice
            if (complex.home() != home || !known.add(complex.id()))
                continue;
            complexes.add(complex);
            migration.moved(complex.id());
            var power = unhomedPowers.get(complex.id());
            if (power != null)
                powers.put(complex.id(), power);
            took = true;
        }
        if (took)
        {
            keep(chunk);
            changed = true;
        }
        if (changed)
            reindexLater();
    }

    private void unloaded(LevelChunk chunk)
    {
        long home = chunk.getPos().pack();
        var leaving = complexes.stream().filter(complex -> complex.home() == home).map(LaidComplex::id).collect(Collectors.toSet());
        if (leaving.isEmpty())
            return;
        // What it keeps is already on the chunk, and the powers it holds are the ones it saves
        complexes.removeIf(complex -> leaving.contains(complex.id()));
        powers.keySet().removeAll(leaving);
        reindexLater();
    }

    private void forgetUnhomed()
    {
        unhomedPowers.keySet().retainAll(unhomed.stream().map(LaidComplex::id).collect(Collectors.toSet()));
        setDirty();
    }

    /** Writes what a loaded chunk keeps from the complexes homed in it now. */
    private void keep(LevelChunk chunk)
    {
        long home = chunk.getPos().pack();
        var homed = complexes.stream().filter(complex -> complex.home() == home).toList();
        if (homed.isEmpty())
        {
            if (chunk.hasAttached(CHUNK))
                chunk.removeAttached(CHUNK);
            return;
        }
        var held = homed.stream().map(complex -> powers.get(complex.id())).filter(power -> power != null).toList();
        chunk.setAttached(CHUNK, new ChunkComplexes(homed, held));
        chunk.markUnsaved();
    }

    // Laying and erasing

    /**
     * Lays a complex built for the id it is given, running on {@code power} from then on.
     */
    public LaidComplex lay(ServerLevel level, Function<Integer, LaidComplex> build, FacePower power)
    {
        int id = next;
        powers.put(id, power.withComplex(id));
        return lay(level, build);
    }

    /**
     * Lays a complex built for the id it is given.
     */
    public LaidComplex lay(ServerLevel level, Function<Integer, LaidComplex> build)
    {
        var complex = build.apply(next++);
        setDirty();
        // The complex is written with its home chunk, which may be saved before the level's own data is: the counter is on disk before the complex is
        // handed to its chunk, so no stop ever hands its id out again. Laying is a player's deliberate act, or a ruin's
        // first loading, both rare enough to wait for the write
        level.getDataStorage().saveAndJoin();
        complexes.add(complex);
        changed(level, Set.of(complex.home()));
        return complex;
    }

    /**
     * Keeps a complex the old way, by the level rather than by its home chunk, as saves made before chunks kept them do, so that chunk takes it when it next
     * loads. For review and tests; call it only while the home chunk is unloaded.
     */
    public LaidComplex keepUnhomed(Function<Integer, LaidComplex> build)
    {
        var complex = build.apply(next++);
        unhomed.add(complex);
        setDirty();
        return complex;
    }

    /** Whether the level still keeps its own copy of a complex for its home chunk. */
    public boolean keepsUnhomed(int id)
    {
        return unhomed.stream().anyMatch(complex -> complex.id() == id);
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
     * The open block in front of a complex's first face, which it takes essence for.
     */
    public static BlockPos front(LaidComplex complex)
    {
        var face = complex.nodes().getFirst().faces().getFirst();
        return face.block().relative(face.facing());
    }

    /**
     * Erases one complex, leaving any other on the same blocks.
     */
    public void erase(ServerLevel level, int id)
    {
        erase(level, complex -> complex.id() == id);
    }

    /**
     * Erases every complex with a face on this block, as breaking it does, giving nothing back.
     *
     * @return how many were erased
     */
    public int eraseOn(ServerLevel level, BlockPos block)
    {
        var doomed = on(block).stream().map(LaidComplex::id).collect(Collectors.toSet());
        return doomed.isEmpty() ? 0 : erase(level, complex -> doomed.contains(complex.id()));
    }

    /**
     * Lifts every complex with a node within {@code radius} blocks of {@code centre}.
     *
     * @return how many were lifted
     */
    public int lift(ServerLevel level, BlockPos centre, int radius)
    {
        long range = (long) radius * radius;
        return erase(level, complex -> complex.nodes().stream()
                .anyMatch(node -> node.faces().stream().anyMatch(face -> face.block().distSqr(centre) <= range)));
    }

    /**
     * The complex and node graved on this face, or null.
     */
    public @Nullable Graved gravedOn(RuneFace face)
    {
        for (var complex : on(face.block()))
            for (int node = 0; node < complex.nodes().size(); node++)
                if (complex.nodes().get(node).faces().contains(face))
                    return new Graved(complex, node);
        return null;
    }

    public record Graved(LaidComplex complex, int node)
    {
    }

    /**
     * Keys one node of a complex to an item, or clears its key with null, and tells the players who see it.
     */
    public void rekey(ServerLevel level, int id, int node, @Nullable Identifier key)
    {
        for (int i = 0; i < complexes.size(); i++)
        {
            var complex = complexes.get(i);
            if (complex.id() != id)
                continue;
            var nodes = new ArrayList<>(complex.nodes());
            nodes.set(node, nodes.get(node).keyed(key));
            complexes.set(i, new LaidComplex(id, nodes, complex.lines()));
            changed(level, Set.of(complex.home()));
            return;
        }
    }

    private int erase(ServerLevel level, Predicate<LaidComplex> doomed)
    {
        // A copy the level still keeps for a loaded chunk must not bring an erased complex back
        if (unhomed.removeIf(complex -> complexes.stream().anyMatch(laid -> laid.id() == complex.id() && doomed.test(laid))))
            forgetUnhomed();
        var homes = new HashSet<Long>();
        int before = complexes.size();
        complexes.removeIf(complex ->
        {
            if (!doomed.test(complex))
                return false;
            homes.add(complex.home());
            migration.erased(complex.id());
            return true;
        });
        int erased = before - complexes.size();
        if (erased > 0)
            changed(level, homes);
        return erased;
    }

    /**
     * Call after a complex's charge changed: marks its chunk to be saved, and tells players when it went dark or lit again.
     */
    public void powerChanged(ServerLevel level, int complex)
    {
        powerChanged(level, Set.of(complex));
    }

    /**
     * Call after these complexes' charge changed: marks only their home chunks to be saved, and tells players when any complex went dark or lit again.
     */
    public void powerChanged(ServerLevel level, Collection<Integer> changed)
    {
        var homes = new HashSet<Long>();
        for (var complex : complexes)
            if (changed.contains(complex.id()) && powers.containsKey(complex.id()))
                homes.add(complex.home());
        for (long home : homes)
        {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(home), ChunkPos.getZ(home));
            if (chunk != null)
                chunk.markUnsaved();
        }
        updateLook(level);
    }

    private void updateLook(ServerLevel level)
    {
        var now = darkNow(level);
        var inkedNow = powers.entrySet().stream().filter(entry -> entry.getValue().inked()).map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        if (now.equals(dark) && inkedNow.equals(inked))
            return;
        dark = now;
        inked = inkedNow;
        var payload = new ComplexPayloads.Look(List.copyOf(dark), List.copyOf(inked));
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private Set<Integer> darkNow(ServerLevel level)
    {
        var found = new HashSet<Integer>();
        for (var complex : complexes)
        {
            var power = powers.get(complex.id());
            if (power != null && complex.nodes().stream().noneMatch(node -> FaceRunes.canPay(level, power, node)))
                found.add(complex.id());
        }
        return Set.copyOf(found);
    }

    /** After complexes were laid or erased in these home chunks: keeps them with their chunks and tells the players who see those chunks. */
    private void changed(ServerLevel level, Set<Long> homes)
    {
        powers.keySet().retainAll(complexes.stream().map(LaidComplex::id).collect(Collectors.toSet()));
        reindex(level);
        for (long home : homes)
        {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(home), ChunkPos.getZ(home));
            if (chunk != null)
                keep(chunk);
            var payload = new ComplexPayloads.Laid(home, homedIn(home));
            for (var player : PlayerLookup.tracking(level, ChunkPos.unpack(home)))
                ServerPlayNetworking.send(player, payload);
        }
    }

    private void reindex(ServerLevel level)
    {
        byBlock = null;
        byFront = null;
        updateLook(level);
    }

    /**
     * Reindexes for a chunk coming or going, leaving the look to the end of the tick: which complexes are dark is read from the containers before their
     * runes, and reading a block of a chunk still loading waits forever for that same chunk.
     */
    private void reindexLater()
    {
        byBlock = null;
        byFront = null;
        lookStale = true;
    }

    private void freshenLook(ServerLevel level)
    {
        if (!lookStale)
            return;
        lookStale = false;
        updateLook(level);
    }

    private List<LaidComplex> homedIn(long home)
    {
        return complexes.stream().filter(complex -> complex.home() == home).toList();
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

    // Players

    /** Shows the players who see its home chunk a complex firing from one of its nodes and on through the rest. */
    public static void fire(ServerLevel level, LaidComplex complex, int node)
    {
        fire(level, complex, node, -1, true);
    }

    /**
     * Shows the players who see its home chunk one node of a complex acting.
     *
     * @param entry  the line whose message woke it, or -1
     * @param onward whether the light runs on into the nodes downstream
     */
    public static void fire(ServerLevel level, LaidComplex complex, int node, int entry, boolean onward)
    {
        var payload = new ComplexPayloads.Fire(complex.id(), node, entry, onward);
        for (var player : PlayerLookup.tracking(level, ChunkPos.unpack(complex.home())))
            ServerPlayNetworking.send(player, payload);
    }

    /**
     * Sends a player the complexes homed in a chunk as the chunk itself is sent to them.
     */
    public static void chunkSent(ServerPlayer player, ServerLevel level, LevelChunk chunk)
    {
        var laid = get(level);
        if (laid.complexes.isEmpty())
            return;
        long home = chunk.getPos().pack();
        var homed = laid.homedIn(home);
        if (!homed.isEmpty())
            ServerPlayNetworking.send(player, new ComplexPayloads.Laid(home, homed));
    }

    private static void sendLook(ServerPlayer player)
    {
        var laid = get(player.level());
        ServerPlayNetworking.send(player, new ComplexPayloads.Look(List.copyOf(laid.dark), List.copyOf(laid.inked)));
    }

    /**
     * Which complexes this run moved from the level's keeping into their home chunk. A chunk read back holding one of them may have been served from a write
     * still on its way to disk, so only a chunk read back in a later run, when this is empty again, proves the complex is safe there. Kept only while the
     * server runs.
     */
    static final class Migration
    {
        private final Set<Integer> moved = new HashSet<>();

        void moved(int complex)
        {
            moved.add(complex);
        }

        /** Whether a chunk read back holding this complex shows it is on disk, so the level's own copy may go. */
        boolean proven(int complex)
        {
            return !moved.contains(complex);
        }

        void erased(int complex)
        {
            moved.remove(complex);
        }
    }
}
