package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A level's roads and the squads on them. */
public final class MusterState extends SavedData
{
    private record Link(BlockPos from, BlockPos to)
    {
        private static final Codec<Link> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("from").forGetter(Link::from),
                BlockPos.CODEC.fieldOf("to").forGetter(Link::to)
        ).apply(instance, Link::new));
    }

    private static final Codec<Roads> ROADS = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.listOf().fieldOf("perches").forGetter(roads -> List.copyOf(roads.perches())),
            BlockPos.CODEC.listOf().fieldOf("marks").forGetter(roads -> List.copyOf(roads.marks())),
            Link.CODEC.listOf().fieldOf("links").forGetter(roads -> roads.links().entrySet().stream().map(link -> new Link(link.getKey(), link.getValue())).toList())
    ).apply(instance, (perches, marks, links) ->
    {
        Map<BlockPos, BlockPos> next = new HashMap<>();
        links.forEach(link -> next.put(link.from(), link.to()));
        return new Roads(new HashSet<>(perches), new HashSet<>(marks), next);
    }));

    public static final Codec<MusterState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ROADS.fieldOf("roads").forGetter(MusterState::roads),
            MusterSquad.CODEC.listOf().fieldOf("squads").forGetter(MusterState::squads),
            Codec.INT.fieldOf("next").forGetter(state -> state.next)
    ).apply(instance, MusterState::new));

    public static final SavedDataType<MusterState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "conquest_muster"), MusterState::new, CODEC, null);

    private final Roads             roads;
    private final List<MusterSquad> squads;
    private       int               next;
    private final RoadSights        sights = new RoadSights();

    public MusterState()
    {
        this(new Roads(), List.of(), 1);
    }

    private MusterState(Roads roads, List<MusterSquad> squads, int next)
    {
        this.roads = roads;
        this.squads = new ArrayList<>(squads);
        this.next = next;
    }

    public static MusterState of(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public Roads roads()
    {
        return roads;
    }

    public RoadSights sights()
    {
        return sights;
    }

    public List<MusterSquad> squads()
    {
        return List.copyOf(squads);
    }

    public @Nullable MusterSquad squad(int id)
    {
        return squads.stream().filter(squad -> squad.id == id).findFirst().orElse(null);
    }

    /** The squad falling in at a perch, or forming up to leave it. */
    public @Nullable MusterSquad at(BlockPos perch)
    {
        return squads.stream().filter(squad -> squad.perch.equals(perch) && squad.phase != MusterSquad.Phase.MARCHING).findFirst().orElse(null);
    }

    MusterSquad raise(BlockPos perch, Direction front, Roll roll, Doctrine doctrine, String name, @Nullable UUID by)
    {
        var squad = new MusterSquad(next++, perch.immutable(), front, roll, doctrine, name, by);
        squads.add(squad);
        setDirty();
        return squad;
    }

    void disband(MusterSquad squad)
    {
        squads.remove(squad);
        setDirty();
    }
}
