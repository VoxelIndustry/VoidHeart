package net.voxelindustry.voidheart.common.content.levitation;

/**
 * Whether the jump a player is making was asked for with the jump key, rather than set off by auto-jump. Only the local player knows, since the client
 * moves its own player; every other player answers as if the key was never pressed.
 */
public interface JumpIntent
{
    boolean voidheart$jumpedOnPurpose();
}
