package net.voxelindustry.voidheart.common.content.trawler.visitation;

import com.mojang.serialization.Codec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.trawler.AnchorWaves;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The power that sends one wave of its own at a set anchor, on top of the bubble's: which one by the bubble's theme, at the wave nearest half the
 * charge, its head always coming and its followers more for each defender past the first. Pure, so it is unit tested.
 */
public enum Visitation implements StringRepresentable
{
    /** The flesh, sent at ripe and rotting worlds. */
    FLESH("flesh"),
    /** The brood, sent at sacred, high and gilded ones. */
    BROOD("brood"),
    /** The veiled one, sent at worlds of artifice and fallen cities. */
    VEILED("veiled"),
    /** The dark, sent at the abyss, the cold and the buried dark. */
    DARK("dark");

    public static final Codec<Visitation> CODEC = StringRepresentable.fromEnum(Visitation::values);

    /** A visitor a visitation brings, an elite when it carries a trait. */
    public record Arrival(Visitor visitor, @Nullable EliteAffix elite)
    {
    }

    private final String name;

    Visitation(String name)
    {
        this.name = name;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }

    /** @return the power whose wave comes at an anchor set in a bubble of that theme */
    public static Visitation of(DungeonTheme theme)
    {
        return switch (theme)
        {
            case FOREST, MYCOSIS, DEPTHS -> FLESH;
            case CATHEDRAL, MONASTERY, GEODE -> BROOD;
            case FOUNDRY, PALACE, THEATRE, GLASSED -> VEILED;
            case TEMPLE, RIME, SALT_PITS -> DARK;
        };
    }

    /** @return the head it sends, or null while none has been made for it, in which case it sends nothing */
    public @Nullable Visitor head()
    {
        return switch (this)
        {
            case FLESH -> Visitor.GLUTTON;
            case BROOD -> Visitor.GYRE;
            case VEILED -> Visitor.VOTARY;
            case DARK -> Visitor.USHER;
        };
    }

    /** @return whether it sends a wave at all yet */
    public boolean comes()
    {
        return head() != null;
    }

    /** @return the followers it may send, the shallowest depth each comes at kept by the visitor itself */
    public List<Visitor> followers()
    {
        return Visitor.followersOf(this);
    }

    /**
     * @return the wave it comes with at an anchor in a bubble that deep: the one whose time falls nearest half the charge, the earlier of two as near
     */
    public static int wave(int depth)
    {
        int half = TrawlBalance.setChargeTicks(depth) / 2;
        int best = 0;
        for (int wave = 1; wave < AnchorWaves.count(depth); wave++)
        {
            if (Math.abs(arrivesAt(wave) - half) < Math.abs(arrivesAt(best) - half))
                best = wave;
        }
        return best;
    }

    /** @return the charge at which that wave comes */
    public static int arrivesAt(int wave)
    {
        return TrawlBalance.WAVE_FIRST_TICKS + wave * TrawlBalance.WAVE_INTERVAL_TICKS;
    }

    /** @return how many followers come with the head against that many players standing by */
    public static int followerCount(int defenders)
    {
        return VisitationBalance.FOLLOWERS + VisitationBalance.FOLLOWERS_PER_DEFENDER * Math.max(0, defenders - 1);
    }

    /** @return what the head's health is multiplied by in a bubble that deep */
    public static double headHealth(int depth)
    {
        return 1 + VisitationBalance.HEAD_HEALTH_PER_DEPTH * (Math.clamp(depth, DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY) - 1);
    }

    /** @return what the head's blows are multiplied by in a bubble that deep */
    public static double headDamage(int depth)
    {
        return 1 + VisitationBalance.HEAD_DAMAGE_PER_DEPTH * (Math.clamp(depth, DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY) - 1);
    }

    /**
     * @return the visitation: its head first, then its followers, a flock counting one for each of its members, as many elites among them as the
     * depth gives a bubble's own mobs; nothing while it has no head
     */
    public List<Arrival> compose(int depth, int defenders, RandomSource random)
    {
        var head = head();
        if (head == null)
            return List.of();
        var roster = followers().stream().filter(visitor -> visitor.depth <= depth).toList();
        var arrivals = new ArrayList<Arrival>();
        arrivals.add(new Arrival(head, null));

        int wanted = followerCount(defenders);
        var followers = new ArrayList<Visitor>();
        while (followers.size() < wanted && !roster.isEmpty())
        {
            var visitor = pick(roster, random);
            int group = Math.min(visitor.group, wanted - followers.size());
            for (int member = 0; member < group; member++)
                followers.add(visitor);
        }

        var candidates = new ArrayList<Integer>();
        for (int i = 0; i < followers.size(); i++)
        {
            if (followers.get(i).canBeElite())
                candidates.add(i);
        }
        var elites = new EliteAffix[followers.size()];
        double share = DungeonBalance.ELITE_SHARE[Math.clamp(depth, DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY) - DungeonAddress.MIN_DIFFICULTY]
                       * followers.size();
        int count = Math.min(candidates.size(), (int) share + (random.nextDouble() < share - (int) share ? 1 : 0));
        for (int picked = 0; picked < count; picked++)
        {
            int index = candidates.remove(random.nextInt(candidates.size()));
            var gifts = followers.get(index).gifts();
            elites[index] = gifts.get(random.nextInt(gifts.size()));
        }
        for (int i = 0; i < followers.size(); i++)
            arrivals.add(new Arrival(followers.get(i), elites[i]));
        return arrivals;
    }

    private static Visitor pick(List<Visitor> roster, RandomSource random)
    {
        int total = roster.stream().mapToInt(visitor -> visitor.weight).sum();
        int roll = random.nextInt(total);
        for (var visitor : roster)
        {
            roll -= visitor.weight;
            if (roll < 0)
                return visitor;
        }
        return roster.getLast();
    }
}
