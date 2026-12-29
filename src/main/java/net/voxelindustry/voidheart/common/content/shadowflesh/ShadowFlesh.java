package net.voxelindustry.voidheart.common.content.shadowflesh;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.levitation.JumpIntent;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shadow Flesh graft at work: while its bearer sprints they are a cloud of dark smoke, running and leaping far beyond a body, until the sprint stops.
 * Away from the void it burns their hunger; in it, neither the cloud nor its running costs any.
 */
public final class ShadowFlesh
{
    /** Set on whoever ate the graft. */
    public static final AttachmentType<Boolean> GRAFTED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "shadow_flesh"),
            builder -> builder.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

    /** Set on whoever is a cloud now, for every client to draw. */
    public static final AttachmentType<Boolean> CLOUD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "shadow_flesh_cloud"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    public static final Identifier SPEED_ID = Identifier.fromNamespaceAndPath(MODID, "shadow_flesh_speed");
    private static final Identifier JUMP_ID = Identifier.fromNamespaceAndPath(MODID, "shadow_flesh_jump");
    private static final Identifier FALL_ID = Identifier.fromNamespaceAndPath(MODID, "shadow_flesh_fall");

    private ShadowFlesh()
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

    public static boolean isGrafted(Player player)
    {
        return Boolean.TRUE.equals(player.getAttached(GRAFTED));
    }

    /** Whether this stack is the graft and the player bears it already, so eating it would be refused. */
    public static boolean bears(@Nullable Player player, ItemStack stack)
    {
        return player != null && stack.getItem() instanceof ShadowFleshItem && isGrafted(player);
    }

    /**
     * Whether this player is a cloud, on either side. A client works its own player out itself, so that the cloud answers their sprint at once, and is told
     * of the others, whose flight it doesn't know.
     */
    public static boolean isCloud(Player player)
    {
        if (player.level().isClientSide() && !player.isLocalPlayer())
            return player.isAlive() && Boolean.TRUE.equals(player.getAttached(CLOUD));
        boolean borne = player.isPassenger() || player.isFallFlying() || player.getAbilities().flying || ArmorWear.wearing(player);
        return player.isAlive() && !player.isSpectator()
               && ShadowRules.takesForm(isGrafted(player), player.isSprinting(), borne, player.isInWater() || player.isInLava());
    }

    /** Whether this player runs and jumps as a cloud in the void, which asks no hunger for it. */
    public static boolean runsFree(ServerPlayer player)
    {
        return VoidGrafts.isVoid(player.level().dimension()) && isCloud(player);
    }

    /**
     * The strength of the jump this player is making: a cloud leaps only when its player asks for it, since auto-jump also fires on stairs and would fling
     * them up the flight.
     */
    public static double jumpStrength(Player player, double strength)
    {
        if (!(player instanceof JumpIntent intent) || intent.voidheart$jumpedOnPurpose())
            return strength;
        var jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        return jump != null && jump.getModifier(JUMP_ID) != null ? strength - ShadowRules.JUMP : strength;
    }

    private static void tick(ServerPlayer player)
    {
        boolean cloud = isCloud(player);
        set(player, Attributes.MOVEMENT_SPEED, SPEED_ID, cloud, ShadowRules.SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(player, Attributes.JUMP_STRENGTH, JUMP_ID, cloud, ShadowRules.JUMP, AttributeModifier.Operation.ADD_VALUE);
        var fall = player.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        boolean softened = fall != null && fall.getModifier(FALL_ID) != null;
        set(player, Attributes.SAFE_FALL_DISTANCE, FALL_ID, ShadowRules.softensFall(cloud, softened, player.onGround()), ShadowRules.SAFE_FALL,
                AttributeModifier.Operation.ADD_VALUE);

        if (cloud)
            player.causeFoodExhaustion(ShadowRules.exhaustion(VoidGrafts.isVoid(player.level().dimension())));

        if (cloud == Boolean.TRUE.equals(player.getAttached(CLOUD)))
            return;
        if (cloud)
            player.setAttached(CLOUD, true);
        else
            player.removeAttached(CLOUD);
        if (!player.isInvisible())
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    cloud ? VoidHeartSounds.SHADOW_FLESH_DISSOLVE : VoidHeartSounds.SHADOW_FLESH_GATHER, SoundSource.PLAYERS, 0.6F, 1);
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
}
