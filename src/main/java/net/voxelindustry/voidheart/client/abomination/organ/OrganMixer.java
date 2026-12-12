package net.voxelindustry.voidheart.client.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.LongSupplier;

/**
 * One organ's pipes mixed into a single line of samples in its hall, read a tick's worth at a time by the sound engine.
 * <p>
 * The engine reads {@link #QUEUED_TICKS} ahead of what plays, so a key pressed now can only sound that late. Each key is placed at its hymn tick
 * against an anchor, set {@link #LATENCY_TICKS} after what plays now by the first key, so every key after keeps its distance in ticks from it. A key
 * arriving a few ticks late sounds as soon as it can and leaves the anchor be; one far later or far earlier, as after a hold or a jump in the hymn,
 * sets it again.
 * <p>
 * {@link #strike} is called from the game's thread and {@link #render} from the sound engine's.
 */
public final class OrganMixer
{
    public static final int RATE           = 44100;
    public static final int SAMPLES_A_TICK = RATE / 20;
    static final        int QUEUED_TICKS   = 4;
    static final        int LATENCY_TICKS  = 6;
    static final        int SLACK_TICKS    = 4;

    private static final int    LEAD_LIMIT    = (QUEUED_TICKS + 2 * LATENCY_TICKS) * SAMPLES_A_TICK;
    private static final int    SLACK         = SLACK_TICKS * SAMPLES_A_TICK;
    private static final long   STALE_NANOS   = 1_000_000_000L;
    private static final int    QUIET_SAMPLES = RATE;
    private static final double QUIET         = 1e-4;
    private static final int    MOST_PIPES    = 32;
    private static final double ARTICULATION  = 0.012;
    private static final double SWAY          = 0.0004;
    private static final double SWAY_HERTZ    = 0.37;
    private static final double FLUTTER       = 0.00025;
    private static final double FLUTTER_HERTZ = 4.2;
    private static final double DRY           = 0.8;
    private static final double WET           = 0.5;
    private static final double MASTER        = 1;
    private static final double KNEE          = 0.6;

    private record Pressed(int tick, int ranks, List<OrganHymn.Note> notes, long arrived)
    {
    }

    private final Queue<Pressed> pressed  = new ConcurrentLinkedQueue<>();
    private final List<Pipe>     waiting  = new ArrayList<>();
    private final List<Pipe>     sounding = new ArrayList<>();
    private final Hall           hall     = new Hall(RATE);
    private final LongSupplier   clock;

    private long             rendered;
    private long             anchor = Long.MIN_VALUE;
    private int              quiet;
    private volatile boolean finished;
    private volatile boolean begun;

    public OrganMixer()
    {
        this(System::nanoTime);
    }

    OrganMixer(LongSupplier clock)
    {
        this.clock = clock;
    }

    public void strike(int tick, int ranks, List<OrganHymn.Note> notes)
    {
        if (!notes.isEmpty())
            pressed.add(new Pressed(tick, ranks, List.copyOf(notes), clock.getAsLong()));
    }

    /** Whether its hall has fallen silent with no key left to sound, after which it renders nothing more. */
    public boolean finished()
    {
        return finished;
    }

    /** Whether the engine has read any samples from it yet. */
    public boolean begun()
    {
        return begun;
    }

    /** Fills {@code out} with the next samples, from -1 to 1, or returns false once {@link #finished()}. */
    public boolean render(float[] out)
    {
        if (finished)
            return false;
        place();
        if (waiting.isEmpty() && sounding.isEmpty() && quiet >= QUIET_SAMPLES)
        {
            finished = true;
            return false;
        }
        for (int index = 0; index < out.length; index++)
        {
            long at = rendered + index;
            while (!waiting.isEmpty() && waiting.getFirst().start <= at)
                sounding.add(waiting.removeFirst());

            double seconds = (double) at / RATE;
            double wind = 1 + SWAY * Math.sin(2 * Math.PI * SWAY_HERTZ * seconds) + FLUTTER * Math.sin(2 * Math.PI * FLUTTER_HERTZ * seconds);
            double dry = 0;
            for (int pipe = sounding.size() - 1; pipe >= 0; pipe--)
            {
                var playing = sounding.get(pipe);
                dry += playing.sample(at, wind);
                if (playing.done())
                    sounding.remove(pipe);
            }
            double mixed = dry * DRY + hall.echo((float) dry) * WET;
            out[index] = (float) soften(mixed * MASTER);
            quiet = sounding.isEmpty() && waiting.isEmpty() && Math.abs(mixed) < QUIET ? quiet + 1 : 0;
        }
        rendered += out.length;
        begun = true;
        return true;
    }

    private void place()
    {
        long now = clock.getAsLong();
        Pressed keys;
        while ((keys = pressed.poll()) != null)
        {
            if (now - keys.arrived() > STALE_NANOS)
                continue;
            long fresh = Math.max(0, rendered - (long) QUEUED_TICKS * SAMPLES_A_TICK) + (long) LATENCY_TICKS * SAMPLES_A_TICK;
            long start = anchor + (long) keys.tick() * SAMPLES_A_TICK;
            if (anchor == Long.MIN_VALUE || start < rendered - SLACK || start > rendered + LEAD_LIMIT)
            {
                start = fresh;
                anchor = start - (long) keys.tick() * SAMPLES_A_TICK;
            }
            else
                start = Math.max(start, rendered);
            for (var note : keys.notes())
            {
                long held = (long) note.heldTicks() * SAMPLES_A_TICK;
                long release = start + Math.max(held / 2, held - (long) (ARTICULATION * RATE));
                waiting.add(new Pipe(note, keys.ranks(), start, release, RATE));
            }
        }
        waiting.sort(Comparator.comparingLong(pipe -> pipe.start));
        while (sounding.size() + waiting.size() > MOST_PIPES && !sounding.isEmpty())
            sounding.removeFirst();
    }

    /** Leaves quiet samples as they are and rounds louder ones off toward 1, rather than clipping them. */
    static double soften(double sample)
    {
        double size = Math.abs(sample);
        if (size <= KNEE)
            return sample;
        return Math.signum(sample) * (KNEE + (1 - KNEE) * Math.tanh((size - KNEE) / (1 - KNEE)));
    }
}
