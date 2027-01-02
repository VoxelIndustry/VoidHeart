package net.voxelindustry.voidheart.client.render.conquest.last;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.voxelindustry.voidheart.common.content.conquest.last.LastPayloads;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;

import java.util.List;

/** What this client was told of its player's hauls. */
public final class LastStanding
{
    private static LastPayloads.Standing standing = LastPayloads.Standing.NONE;

    private LastStanding()
    {
    }

    public static LastPayloads.Standing get()
    {
        return standing;
    }

    public static void receive(LastPayloads.Standing told, ClientPlayNetworking.Context context)
    {
        standing = told;
    }

    public static void clear()
    {
        standing = LastPayloads.Standing.NONE;
    }

    /** The globes the seat's back is set with, in the colours of the lands they were. */
    public static List<Integer> hues(List<Land> lands)
    {
        return lands.stream().skip(Math.max(0, lands.size() - SeatPlan.MOST_GLOBES)).map(LastStanding::hue).toList();
    }

    public static int hue(Land land)
    {
        return switch (land)
        {
            case FROZEN -> 0x9FD4F0;
            case VOLCANIC -> 0xD8502E;
            case DROWNED -> 0x3F7FC4;
            case VERDANT -> 0x7FB856;
            case HIGHLAND -> 0xA89C8C;
            case ARID -> 0xE0B565;
        };
    }
}
