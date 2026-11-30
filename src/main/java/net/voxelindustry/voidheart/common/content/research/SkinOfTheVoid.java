package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The fifth body rite at work. In the void its wearer runs faster and jumps higher, through attribute modifiers put back every tick so they survive a relog;
 * away from it, water drags at them and their breath runs short. The drag is played by the wearer's own client, which moves them, and every client
 * draws the glints the Skin sheds in the void, so whether a player wears it is kept on them and synced to all.
 */
public final class SkinOfTheVoid
{
    /** Set on whoever wears the Skin. */
    public static final AttachmentType<Boolean> SKINNED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "skin_of_the_void"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()).persistent(Codec.BOOL).copyOnDeath());

    private static final Identifier SPEED_ID = Identifier.fromNamespaceAndPath(MODID, "skin_of_the_void_speed");
    private static final Identifier JUMP_ID  = Identifier.fromNamespaceAndPath(MODID, "skin_of_the_void_jump");

    private SkinOfTheVoid()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            for (var player : server.getPlayerList().getPlayers())
                tick(player);
        });
    }

    private static void tick(ServerPlayer player)
    {
        int attunement = VoidGrafts.attunementOf(player);
        boolean inVoid = VoidGrafts.isVoid(player.level().dimension());

        boolean quickened = VoidGrafts.skinQuickens(attunement, inVoid, ArmorWear.wearing(player));
        set(player, Attributes.MOVEMENT_SPEED, SPEED_ID, quickened, VoidGrafts.SKIN_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.JUMP_STRENGTH, JUMP_ID, quickened, VoidGrafts.SKIN_JUMP, AttributeModifier.Operation.ADD_VALUE);

        boolean skinned = attunement >= VoidGrafts.SKIN;
        if (skinned != isSkinned(player))
        {
            if (skinned)
                player.setAttached(SKINNED, true);
            else
                player.removeAttached(SKINNED);
        }
    }

    private static void set(Player player, Holder<Attribute> attribute, Identifier id, boolean on, double amount, AttributeModifier.Operation operation)
    {
        var instance = player.getAttribute(attribute);
        if (instance == null)
            return;
        boolean has = instance.getModifier(id) != null;
        if (on && !has)
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        else if (!on && has)
            instance.removeModifier(id);
    }

    /** Whether this player wears the Skin, on either side. */
    public static boolean isSkinned(Player player)
    {
        return Boolean.TRUE.equals(player.getAttached(SKINNED));
    }

    /** Whether the Skin drags at this player, away from the void, on either side. */
    public static boolean isDragged(Player player)
    {
        return isSkinned(player) && VoidGrafts.skinDrags(VoidGrafts.SKIN, VoidGrafts.isVoid(player.level().dimension()));
    }

    /** Whether the Skin quickens this player, in the void and out of the Void Armor, on either side. */
    public static boolean isQuickened(Player player)
    {
        return isSkinned(player) && VoidGrafts.skinQuickens(VoidGrafts.SKIN, VoidGrafts.isVoid(player.level().dimension()), ArmorWear.wearing(player));
    }
}
