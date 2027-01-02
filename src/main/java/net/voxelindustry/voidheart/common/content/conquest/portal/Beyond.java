package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.List;

/** What is seen of a landing through any portal onto it: whoever last went through still stands about there, and what comes for it. */
public final class Beyond
{
    public static final Codec<Beyond> CODEC = Crosser.CODEC.listOf().xmap(Beyond::new, beyond -> beyond.garrison);

    private final List<Crosser> garrison;
    private final StormSeen     storm = new StormSeen();
    private       long          passedAt;

    public Beyond()
    {
        this(List.of());
    }

    private Beyond(List<Crosser> garrison)
    {
        this.garrison = new ArrayList<>(garrison);
    }

    List<Crosser> garrison()
    {
        return List.copyOf(garrison);
    }

    StormSeen storm()
    {
        return storm;
    }

    void pass(Crosser crosser, long now)
    {
        garrison.addFirst(crosser);
        leave(GateLook.SEEN);
        passedAt = now;
    }

    boolean settled(long now, int within)
    {
        return now - passedAt > within;
    }

    /** Leaves only so many standing, those who went through last among them. */
    void leave(int left)
    {
        while (garrison.size() > left)
            garrison.removeLast();
    }
}
