package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;

/** A creature that answers a head that strikes it, as a keep's sortie does by hewing it down. */
public interface GlebeHewer
{
    /** Told as a strike lands on it that doesn't slay it. */
    void struckByHead(BlockPos head);
}
