package net.voxelindustry.voidheart.common.content.geode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Geode Reliquary's Peacock's train: the gem eyes it grows by grazing crystal clusters, lost one at a time to blows that land on the train and
 * all at once when it fans them out in a volley. Pure, so the rules can be tested without a world.
 */
public final class PeacockTrain
{
    /** Gem eyes a full train holds; full, it turns and fans. */
    public static final int CAPACITY = 6;
    /** Ticks it stoops over a cluster before the crystal is its own. */
    public static final int GRAZE_TICKS = 16;

    /** Ticks the train rises and spreads before the gems fly, then until it folds again. */
    public static final int FAN_WINDUP = 20;
    public static final int FAN_TICKS = 40;
    /** Ticks after a volley before it may fan again, even with gems grown back. */
    public static final int FAN_COOLDOWN = 80;
    public static final float GEM_DAMAGE = 5;
    public static final double GEM_SPEED = 0.9;
    public static final double GEM_RANGE = 18;
    /** The volley's spread across its foe, from the first gem to the last. */
    public static final double VOLLEY_ARC_DEGREES = 50;
    /** Resonant crystal within this of a fanning train rings apart. */
    public static final int FAN_SHATTER_RADIUS = 6;

    /** A player this close sets it running. */
    public static final double FLEE_REACH = 12;
    /** A foe this close for this long has it cornered, and it turns. */
    public static final double CORNER_REACH = 3;
    public static final int CORNER_TICKS = 30;
    /** Bare and cornered it pecks. */
    public static final float PECK_DAMAGE = 5;
    public static final double PECK_REACH = 2.6;
    public static final int PECK_COOLDOWN = 20;
    public static final int PECK_TICKS = 8;

    /** Blows from behind it within this arc, measured across its tail, land on the train. */
    public static final double TRAIN_ARC_DEGREES = 140;

    private final List<GeodeCrystal> gems = new ArrayList<>();

    public List<GeodeCrystal> gems()
    {
        return List.copyOf(gems);
    }

    public int size()
    {
        return gems.size();
    }

    public boolean isFull()
    {
        return gems.size() >= CAPACITY;
    }

    public boolean isBare()
    {
        return gems.isEmpty();
    }

    /** A grazed cluster grows one gem eye of its crystal; a full train takes no more. */
    public boolean graze(GeodeCrystal crystal)
    {
        if (isFull())
            return false;
        gems.add(crystal);
        return true;
    }

    /** A blow on the train knocks the outermost gem loose, the last grown. */
    public Optional<GeodeCrystal> knockLoose()
    {
        return gems.isEmpty() ? Optional.empty() : Optional.of(gems.removeLast());
    }

    /** Fanning throws every gem, leaving the train bare. */
    public List<GeodeCrystal> fan()
    {
        var thrown = List.copyOf(gems);
        gems.clear();
        return thrown;
    }

    public void set(List<GeodeCrystal> carried)
    {
        gems.clear();
        for (var crystal : carried)
            graze(crystal);
    }

    /** It fans with any gem at all once cornered, and with a full train whenever its foe is in sight. */
    public static boolean shouldFan(int gems, boolean cornered, boolean foeInSight)
    {
        return gems > 0 && foeInSight && (gems >= CAPACITY || cornered);
    }

    /**
     * Whether a blow from dx dz off it lands on its train, with yaw 0 facing +z: the train trails behind, so a blow from within half the train's
     * arc of straight behind it.
     */
    public static boolean onTrain(double dx, double dz, float yawDegrees)
    {
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.0E-4)
            return false;
        double facingX = -Math.sin(Math.toRadians(yawDegrees));
        double facingZ = Math.cos(Math.toRadians(yawDegrees));
        double cos = (dx * facingX + dz * facingZ) / distance;
        return cos <= -Math.cos(Math.toRadians(TRAIN_ARC_DEGREES / 2));
    }

    /** The yaw each of a volley's gems is turned off the line to its foe, spread evenly across {@link #VOLLEY_ARC_DEGREES}. */
    public static double[] volleyYaws(int count)
    {
        var yaws = new double[count];
        if (count <= 1)
            return yaws;
        for (int i = 0; i < count; i++)
            yaws[i] = -VOLLEY_ARC_DEGREES / 2 + VOLLEY_ARC_DEGREES * i / (count - 1);
        return yaws;
    }

    /** The train packed into one number to sync: its length, and a bit for each rubrum gem. */
    public static int encode(List<GeodeCrystal> gems)
    {
        int packed = gems.size() << 8;
        for (int i = 0; i < gems.size(); i++)
        {
            if (gems.get(i) == GeodeCrystal.RUBRUM)
                packed |= 1 << i;
        }
        return packed;
    }

    public static List<GeodeCrystal> decode(int packed)
    {
        int count = Math.min(CAPACITY, packed >>> 8);
        var gems = new ArrayList<GeodeCrystal>(count);
        for (int i = 0; i < count; i++)
            gems.add((packed & 1 << i) != 0 ? GeodeCrystal.RUBRUM : GeodeCrystal.AZURIUM);
        return gems;
    }
}
