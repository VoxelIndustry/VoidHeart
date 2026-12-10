package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Something rides the player's back and watches whoever is near. The player only sees it from outside their own eyes, and the people around them see
 * it too, through {@link StigmaPresences}.
 */
public final class StigmaCurse extends ClientCurse
{
    private int bearerId = -1;

    public StigmaCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        if (bearerId != player.getId())
        {
            if (bearerId >= 0)
                StigmaPresences.end(bearerId);
            bearerId = player.getId();
            StigmaPresences.begin(bearerId, seed, age);
        }
    }

    @Override
    protected void onEnd()
    {
        if (bearerId >= 0)
            StigmaPresences.end(bearerId);
        bearerId = -1;
    }

    public @Nullable StigmaPresence rider()
    {
        var player = Minecraft.getInstance().player;
        return player == null ? null : StigmaPresences.of(player.getId());
    }
}
