package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a bower over fruit does to whoever rests in it, while {@link Bowers} says they do. Lent has corruption fade faster where it would fade anyway,
 * tiring whoever loses it but never to starving; in Poppied Rest nothing the void left strikes; and Harvest Home gives a heart now and then, which stays
 * until it is struck off and never adds to hearts anything else gave.
 */
public final class BowerRests
{
    private static final Identifier HEARTS = Identifier.fromNamespaceAndPath(MODID, "harvest_home");
    private static final float      HEART  = 2;

    /** Someone's rest in one bower, from when they came to it. */
    static final class Rest
    {
        private final BlockPos    at;
        private final List<Bower> does;
        double pace = 1;
        private double towardHeart;

        Rest(BlockPos at, List<Bower> does)
        {
            this.at = at;
            this.does = does;
        }

        BlockPos at()
        {
            return at;
        }

        List<Bower> does()
        {
            return does;
        }
    }

    /** When each player last gave or took a blow. */
    private static final Map<UUID, Long> BLOWS = new HashMap<>();

    private BowerRests()
    {
    }

    static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) ->
        {
            blow(entity, source);
            if (entity instanceof ServerPlayer struck)
                wear(struck);
        });
        // A blow that kills is only told of here
        ServerLivingEntityEvents.AFTER_DEATH.register(BowerRests::blow);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BLOWS.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BLOWS.clear());
    }

    private static void blow(LivingEntity entity, DamageSource source)
    {
        long now = entity.level().getGameTime();
        if (source.getEntity() instanceof ServerPlayer striker && striker != entity)
            BLOWS.put(striker.getUUID(), now);
        if (entity instanceof ServerPlayer struck)
            BLOWS.put(struck.getUUID(), now);
    }

    /** Whether a player gave or took a blow too lately to rest. */
    static boolean fought(ServerPlayer player, long now)
    {
        var last = BLOWS.get(player.getUUID());
        return last != null && now >= last && now - last < GlebeBalance.REST_AFTER_BLOW;
    }

    static void begin(ServerPlayer player, Rest rest)
    {
        player.sendOverlayMessage(ComponentUtils.formatList(rest.does().stream().map(bower -> Component.translatable(bower.nameKey() + ".rest")).toList(),
                Component.literal(". ")));
    }

    static void rest(ServerPlayer player, Rest rest, int ticks)
    {
        if (!rest.does().contains(Bower.HARVEST_HOME) || hearts(player) >= HEART * GlebeBalance.HARVEST_HOME_HEARTS)
            return;
        rest.towardHeart += ticks * rest.pace;
        if (rest.towardHeart < GlebeBalance.HARVEST_HOME_TICKS)
            return;
        rest.towardHeart -= GlebeBalance.HARVEST_HOME_TICKS;
        give(player, HEART);
    }

    private static @Nullable Rest of(ServerPlayer player)
    {
        return GlebeState.growsIn(player.level()) ? GlebeState.get(player.level()).bowers().restOf(player) : null;
    }

    private static boolean rests(ServerPlayer player, Bower bower)
    {
        var rest = of(player);
        return rest != null && rest.does().contains(bower);
    }

    /** How many times faster a player's corruption fades where they are, 1 anywhere but resting in Lent with food to give for it. */
    public static float fading(ServerPlayer player)
    {
        var rest = of(player);
        return rest == null || !rest.does().contains(Bower.LENT) || player.getFoodData().getFoodLevel() <= GlebeBalance.LENT_LEAVES_FOOD ? 1
                : (float) (GlebeBalance.LENT_FADE * rest.pace);
    }

    /** Tires a player resting in Lent for the points of corruption that just left them. */
    public static void faded(ServerPlayer player, int points)
    {
        if (fading(player) > 1)
            player.causeFoodExhaustion(points * GlebeBalance.LENT_TIRES);
    }

    /** Whether nothing the void left in a player may strike them where they rest. */
    public static boolean sheltered(ServerPlayer player)
    {
        return rests(player, Bower.POPPIED_REST);
    }

    /** What is left of the health Harvest Home gave a player. */
    static float hearts(ServerPlayer player)
    {
        var given = player.getAttribute(Attributes.MAX_ABSORPTION);
        var hearts = given == null ? null : given.getModifier(HEARTS);
        return hearts == null ? 0 : (float) hearts.amount();
    }

    private static void give(ServerPlayer player, float health)
    {
        var most = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (most == null)
            return;
        float hearts = Math.min(hearts(player) + health, HEART * GlebeBalance.HARVEST_HOME_HEARTS);
        most.addOrReplacePermanentModifier(new AttributeModifier(HEARTS, hearts, AttributeModifier.Operation.ADD_VALUE));
        // The higher of these and what a drink or an apple gave, never both
        player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), hearts));
        player.level().sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 1, 0.2, 0.1, 0.2, 0);
    }

    /** Lets go of the hearts a blow took, or room for them would be left for something passing to fill for good. */
    private static void wear(ServerPlayer player)
    {
        float hearts = hearts(player);
        if (hearts <= 0 || hearts <= player.getAbsorptionAmount())
            return;
        var most = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (player.getAbsorptionAmount() > 0)
            most.addOrReplacePermanentModifier(new AttributeModifier(HEARTS, player.getAbsorptionAmount(), AttributeModifier.Operation.ADD_VALUE));
        else
            most.removeModifier(HEARTS);
    }
}
