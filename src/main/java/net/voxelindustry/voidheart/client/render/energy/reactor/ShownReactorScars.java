package net.voxelindustry.voidheart.client.render.energy.reactor;

import net.voxelindustry.voidheart.common.energy.reactor.ReactorScar;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;

import java.util.List;

/**
 * The reactor scars in the client's level, as the server last sent them whole.
 */
public final class ShownReactorScars
{
    private static volatile List<ReactorScar> shown = List.of();

    private ShownReactorScars()
    {
    }

    public static void receive(ReactorScars.Shown payload)
    {
        shown = List.copyOf(payload.scars());
    }

    public static List<ReactorScar> shown()
    {
        return shown;
    }
}
