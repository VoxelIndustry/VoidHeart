package net.voxelindustry.voidheart.common.util;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The void speaking to a player over their hotbar, in its own faint violet italics.
 */
public final class VoidVoice
{
    public static final int COLOR = 0xB28FE0;

    private VoidVoice()
    {
    }

    public static Component line(String key, Object... args)
    {
        return Component.translatable(key, args).withColor(COLOR).withStyle(style -> style.withItalic(true));
    }

    public static void whisper(ServerPlayer player, String key, Object... args)
    {
        player.sendOverlayMessage(line(key, args));
    }
}
