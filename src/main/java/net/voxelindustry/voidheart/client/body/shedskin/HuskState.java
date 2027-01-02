package net.voxelindustry.voidheart.client.body.shedskin;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.EnumSet;
import java.util.Set;

/** Never an {@code AvatarRenderState}: the game draws whatever has one as a player, through the player's own renderer. */
public class HuskState extends LivingEntityRenderState
{
    public HuskSlump slump = HuskSlump.of(0, 0, 0, 0);
    public PlayerSkin skin = DefaultPlayerSkin.getDefaultSkin();
    public final Set<PlayerModelPart> shown = EnumSet.noneOf(PlayerModelPart.class);
    public float open, peeled, cold;
}
