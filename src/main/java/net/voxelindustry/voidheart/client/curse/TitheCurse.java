package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * The player's own shadow turns into something else. Unlike the other curses, the people around them see it too, through {@link TitheBearers}.
 */
public final class TitheCurse extends ClientCurse
{
    private int bearerId = -1;

    public TitheCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        if (bearerId != player.getId())
        {
            if (bearerId >= 0)
                TitheBearers.end(bearerId);
            bearerId = player.getId();
            TitheBearers.begin(bearerId, seed, age);
        }
    }

    @Override
    protected void onEnd()
    {
        if (bearerId >= 0)
            TitheBearers.end(bearerId);
        bearerId = -1;
    }

    public @Nullable TitheBearer bearer()
    {
        var player = Minecraft.getInstance().player;
        return player == null ? null : TitheBearers.of(player);
    }
}
