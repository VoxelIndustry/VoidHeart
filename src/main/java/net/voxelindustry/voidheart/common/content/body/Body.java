package net.voxelindustry.voidheart.common.content.body;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import net.voxelindustry.voidheart.common.content.body.farhand.FarHand;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The extensions a player has eaten into their body, kept through death and told to every client, since all of them show. */
public final class Body
{
    private static final AttachmentType<ExtendedBody> EXTENDED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "extended_body"),
            builder -> builder.persistent(ExtendedBody.CODEC).copyOnDeath().syncWith(ExtendedBody.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private Body()
    {
    }

    public static void register()
    {
        BodyPayloads.register();
        FarHand.register();
        Shedding.register();
        Bearing.register();
        Unfinished.register();
    }

    public static ExtendedBody of(Player player)
    {
        return player.getAttachedOrElse(EXTENDED, ExtendedBody.PLAIN);
    }

    public static boolean bears(Player player, BodyExtension extension)
    {
        return of(player).bears(extension);
    }

    /** Whether this stack is an extension the player bears already, so eating it would be refused. */
    public static boolean bears(@Nullable Player player, ItemStack stack)
    {
        return player != null && stack.getItem() instanceof ExtensionItem item && bears(player, item.extension());
    }

    public static void set(ServerPlayer player, ExtendedBody body)
    {
        if (body.equals(ExtendedBody.PLAIN))
            player.removeAttached(EXTENDED);
        else
            player.setAttached(EXTENDED, body);
        FarHand.stretch(player);
    }

    /** Does what the body key asked, if this body can. */
    public static void act(ServerPlayer player, BodyAct act)
    {
        if (!player.isAlive() || player.isSpectator() || !act.offered(of(player)))
            return;
        switch (act)
        {
            case FAR_HAND -> FarHand.toggle(player);
            case SHED_SKIN -> Shedding.act(player);
            case CHARGE -> Unfinished.charge(player);
            case SPIT -> Unfinished.spit(player);
        }
    }
}
