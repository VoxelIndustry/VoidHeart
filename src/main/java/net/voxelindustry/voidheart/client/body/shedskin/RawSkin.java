package net.voxelindustry.voidheart.client.body.shedskin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a player is drawn in while they are out of their skin. */
public final class RawSkin
{
    private static final ClientAsset.Texture WIDE = sheet("raw_wide"), SLIM = sheet("raw_slim");

    private RawSkin()
    {
    }

    private static ClientAsset.Texture sheet(String name)
    {
        return new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(MODID, "entity/body/" + name));
    }

    /** The skin to draw this player in: theirs, or what was under it. */
    public static PlayerSkin of(Player player, PlayerSkin own)
    {
        if (!Shedding.isOut(player))
            return own;
        return new PlayerSkin(own.model() == PlayerModelType.SLIM ? SLIM : WIDE, own.cape(), own.elytra(), own.model(), own.secure());
    }

    /** The skin that stands without them, from the player list, as they don't wear it now. */
    public static PlayerSkin shed(ShedSkin skin)
    {
        var owner = skin.getOwnerReference();
        if (owner == null)
            return DefaultPlayerSkin.getDefaultSkin();
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(owner.getUUID());
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(owner.getUUID());
    }
}
