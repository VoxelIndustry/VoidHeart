package net.voxelindustry.voidheart.client.render.energy.reactor;

import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumBundleTile;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorDark;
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
        follow(Minecraft.getInstance());
    }

    /** Files the shown scars' dark in the client's level as it stands now, redrawing what it reaches as it spreads and draws back. */
    public static void tick(Minecraft minecraft)
    {
        if (minecraft.level != null && minecraft.level.getGameTime() % ReactorScars.DARK_TICKS == 0)
            follow(minecraft);
    }

    private static void follow(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level != null)
            ReactorDark.follow(level, shown, level.getGameTime(), AlliciumBundleTile.clientRedraw);
    }

    public static List<ReactorScar> shown()
    {
        return shown;
    }
}
