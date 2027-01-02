package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Troop;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A squad from the first soldier called to its perch until it is gone through its road's end. This record is the squad: its bodies and its skull are stood up
 * from it wherever they are missing, and never saved.
 */
public final class MusterSquad
{
    public enum Phase
    {
        GATHERING,
        LEAVING,
        MARCHING;

        private static final Codec<Phase> CODEC = Codec.intRange(0, values().length - 1).xmap(place -> values()[place], Phase::ordinal);
    }

    /** One soldier of it, and where it stands in the ranks. */
    public static final class Member
    {
        private static final Codec<Member> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AbominationDesign.CODEC.fieldOf("design").forGetter(member -> member.design),
                HeldArms.CODEC.fieldOf("arms").forGetter(member -> member.arms),
                Vec3.CODEC.fieldOf("post").forGetter(member -> member.post)
        ).apply(instance, Member::new));

        final AbominationDesign design;
        final HeldArms          arms;
        final Vec3              post;
        @Nullable UUID          body;
        /** How long it has been away from where it should be. */
        int                     astray;

        Member(AbominationDesign design, HeldArms arms, Vec3 post)
        {
            this.design = design;
            this.arms = arms;
            this.post = post;
        }
    }

    /** What its perch was set to as it left. */
    private record Called(Roll roll, Doctrine doctrine, String name, Optional<UUID> by)
    {
        private static final MapCodec<Called> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Roll.CODEC.fieldOf("roll").forGetter(Called::roll),
                Doctrine.CODEC.fieldOf("doctrine").forGetter(Called::doctrine),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Called::name),
                UUIDUtil.STRING_CODEC.optionalFieldOf("by").forGetter(Called::by)
        ).apply(instance, Called::new));
    }

    private static final Codec<Map<Integer, Member>> MEMBERS = Codec.unboundedMap(Codec.STRING.xmap(Integer::valueOf, String::valueOf), Member.CODEC);

    public static final Codec<MusterSquad> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(squad -> squad.id),
            BlockPos.CODEC.fieldOf("perch").forGetter(squad -> squad.perch),
            Direction.CODEC.fieldOf("front").forGetter(squad -> squad.front),
            Phase.CODEC.fieldOf("phase").forGetter(squad -> squad.phase),
            Codec.INT.fieldOf("since").forGetter(squad -> squad.since),
            Called.CODEC.forGetter(squad -> new Called(squad.roll, squad.doctrine, squad.name, Optional.ofNullable(squad.by))),
            MEMBERS.fieldOf("members").forGetter(squad -> squad.members),
            Codec.INT.fieldOf("pieces").forGetter(squad -> squad.pieces),
            Codec.INT.fieldOf("poured").forGetter(squad -> squad.poured),
            Codec.BOOL.fieldOf("outward").forGetter(squad -> squad.outward),
            Trail.CODEC.optionalFieldOf("trail").forGetter(squad -> Optional.ofNullable(squad.trail)),
            Codec.DOUBLE.fieldOf("gone").forGetter(squad -> squad.gone),
            BlockPos.CODEC.fieldOf("last").forGetter(squad -> squad.last),
            BlockPos.CODEC.optionalFieldOf("toward").forGetter(squad -> Optional.ofNullable(squad.toward)),
            Crossing.CODEC.optionalFieldOf("crossing").forGetter(squad -> Optional.ofNullable(squad.crossing))
    ).apply(instance, MusterSquad::new));

    final int                  id;
    final BlockPos             perch;
    final Direction            front;
    final Map<Integer, Member> members = new TreeMap<>();
    Phase                      phase   = Phase.GATHERING;
    int                        since;
    Roll                       roll;
    Doctrine                   doctrine;
    /** What its perch calls it, blank for nothing. */
    String                     name;
    /** Whoever set its perch. */
    final @Nullable UUID       by;
    /** How many pieces of its skull are cast, and the experience poured in it. */
    int                        pieces, poured;
    /** Whether it leaves away from its perch rather than past it. */
    boolean                    outward;
    @Nullable Trail            trail;
    /** How far its head has gone, and the last mark it came by. */
    double                     gone;
    BlockPos                   last;
    @Nullable BlockPos         toward;
    /** The portal it goes through, once it has come to its road's end. */
    @Nullable Crossing         crossing;

    // Worked out again once loaded
    @Nullable UUID             skull;
    /** Whether its trail leads to the mark it goes toward. */
    boolean                    led;
    Wait                       wait    = Wait.NOTHING;
    /** The squad it stands behind. */
    int                        behind  = -1;
    long                       looksAgain;
    int                        looked;

    MusterSquad(int id, BlockPos perch, Direction front, Roll roll, Doctrine doctrine, String name, @Nullable UUID by)
    {
        this.id = id;
        this.perch = perch;
        this.front = front;
        this.roll = roll;
        this.doctrine = doctrine;
        this.name = name;
        this.by = by;
        last = perch;
    }

    private MusterSquad(int id, BlockPos perch, Direction front, Phase phase, int since, Called called, Map<Integer, Member> members, int pieces, int poured, boolean outward,
                        Optional<Trail> trail, double gone, BlockPos last, Optional<BlockPos> toward, Optional<Crossing> crossing)
    {
        this(id, perch, front, called.roll, called.doctrine, called.name, called.by.orElse(null));
        this.phase = trail.isEmpty() && phase == Phase.MARCHING ? Phase.LEAVING : phase;
        this.since = since;
        this.members.putAll(members);
        this.pieces = pieces;
        this.poured = poured;
        this.outward = outward;
        this.trail = trail.orElse(null);
        this.gone = gone;
        this.last = last;
        this.toward = toward.orElse(null);
        this.crossing = crossing.orElse(null);
    }

    public int id()
    {
        return id;
    }

    public Phase phase()
    {
        return phase;
    }

    public BlockPos perch()
    {
        return perch;
    }

    public Wait waits()
    {
        return wait;
    }

    public int size()
    {
        return roll.total();
    }

    public int count()
    {
        return members.size();
    }

    /** What room it needs beyond a portal, in the width of a Small body. */
    int room()
    {
        return members.values().stream().mapToInt(member -> Troop.width(member.design.size())).sum();
    }

    public int pieces()
    {
        return pieces;
    }

    public Doctrine doctrine()
    {
        return doctrine;
    }

    public String name()
    {
        return name;
    }

    public @Nullable Vec3 head()
    {
        return trail == null ? null : trail.head();
    }

    /** The largest of its bodies, which finds room wherever the others do. */
    EntityDimensions largest()
    {
        return largest(members.values().stream().map(member -> member.design).toList());
    }

    static EntityDimensions largest(List<AbominationDesign> designs)
    {
        float wide = 0.6F, tall = 1.3F;
        for (var design : designs)
        {
            var body = Abomination.dimensionsOf(design);
            wide = Math.max(wide, body.width());
            tall = Math.max(tall, body.height());
        }
        return EntityDimensions.fixed(wide, tall);
    }

    /** Whether somebody has left the ranks and fallen in behind the head. */
    boolean marches(int place)
    {
        return phase == Phase.MARCHING && trail != null && gone + MusterRanks.restsBehind(place, size(), outward) >= MusterRanks.slot(place, size(), outward).behind();
    }

    /** Where somebody is to be: in their place in the ranks, or on the way. */
    Trail.Spot spot(int place)
    {
        if (marches(place))
            return trail.spot(MusterRanks.slot(place, size(), outward));
        var member = members.get(place);
        boolean turned = phase == Phase.MARCHING || phase == Phase.LEAVING && Departure.turned(since);
        return new Trail.Spot(member == null ? MusterRanks.at(perch, front, place) : member.post, (turned && outward ? front : front.getOpposite()).toYRot());
    }

    /** Where each of it is to be, by place. */
    Map<Integer, Vec3> spots()
    {
        return members.keySet().stream().collect(Collectors.toMap(place -> place, place -> spot(place).at()));
    }

    /** Whether any of it still stands where the next squad falls in. */
    boolean inRanks()
    {
        return phase != Phase.GATHERING && members.keySet().stream().anyMatch(place -> !marches(place) || nearRanks(spot(place).at()));
    }

    private boolean nearRanks(Vec3 at)
    {
        for (int place = 0; place < MusterBalance.GREATER; place++)
            if (MusterRanks.at(perch, front, place).distanceToSqr(at) < 4)
                return true;
        return false;
    }

    @Override
    public String toString()
    {
        return "Squad %d of %s: %s, %d of %d, %d pieces, %s".formatted(id, perch.toShortString(), phase, members.size(), roll.total(), pieces, wait);
    }
}
