package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The litanies taken from creatures of the void by fighting them rather than from a contraption. Whoever hurt one of these creatures, by their own hand or
 * their creature's, learns its blueprint when it falls, and may then study the litany in the Graven Tongue.
 */
public final class FoughtLitanies
{
    public static final Identifier RIME_GLAZE       = id("rime_glaze");
    public static final Identifier INGROWN_RIDGE    = id("ingrown_ridge");
    public static final Identifier PEACOCK_FAN      = id("peacock_fan");
    public static final Identifier PENDULUM_SWING   = id("pendulum_swing");
    public static final Identifier LAMMERGEIER_LIFT = id("lammergeier_lift");
    public static final Identifier CAP_SPROUTS      = id("cap_sprouts");
    public static final Identifier STOKER_RAM       = id("stoker_ram");
    public static final Identifier TREANT_ROOTING   = id("treant_rooting");
    public static final Identifier COLONY_BELL      = id("colony_bell");
    public static final Identifier DEVOURING_BITE   = id("devouring_bite");
    public static final Identifier TALLYMANS_COUNT  = id("tallymans_count");
    public static final Identifier WORMS_GULP       = id("worms_gulp");
    public static final Identifier APOSTLES_COURT   = id("apostles_court");
    public static final Identifier NUNCIOS_BLESSING = id("nuncios_blessing");

    /** Each is a blueprint and a litany of the same id. */
    public static final List<Identifier> ALL = List.of(RIME_GLAZE, INGROWN_RIDGE, PEACOCK_FAN, PENDULUM_SWING, LAMMERGEIER_LIFT, CAP_SPROUTS, STOKER_RAM,
            TREANT_ROOTING, COLONY_BELL, DEVOURING_BITE, TALLYMANS_COUNT, WORMS_GULP, APOSTLES_COURT, NUNCIOS_BLESSING);

    /** Who hurt a creature that teaches a litany, kept on it until it falls; never saved, so a fight broken by a restart starts over. */
    private static AttachmentType<Set<UUID>> FOUGHT_BY;

    private static @Nullable Map<EntityType<?>, Identifier> sources;

    private FoughtLitanies()
    {
    }

    public static void register()
    {
        // Made here rather than with the class, so the ids above stay readable where no game runs
        FOUGHT_BY = AttachmentRegistry.create(id("litany_fought_by"));
        LitanyWorks.register();
        Litanies.cast(INGROWN_RIDGE, IngrownRidgeLitany.INSTANCE);
        Litanies.cast(CAP_SPROUTS, CapSproutsLitany.INSTANCE);
        Litanies.cast(TALLYMANS_COUNT, TallymansCountLitany.INSTANCE);
        Litanies.cast(COLONY_BELL, ColonyBellLitany.INSTANCE);
        Litanies.cast(DEVOURING_BITE, DevouringBiteLitany.INSTANCE);
        Litanies.cast(TREANT_ROOTING, TreantRootingLitany.INSTANCE);
        Litanies.cast(STOKER_RAM, StokerRamLitany.INSTANCE);
        Litanies.cast(LAMMERGEIER_LIFT, LammergeierLiftLitany.INSTANCE);
        Litanies.cast(PEACOCK_FAN, PeacockFanLitany.INSTANCE);
        Litanies.cast(RIME_GLAZE, RimeGlazeLitany.INSTANCE);
        Litanies.cast(PENDULUM_SWING, PendulumSwingLitany.INSTANCE);
        Litanies.cast(WORMS_GULP, WormsGulpLitany.INSTANCE);
        WormsGulpLitany.register();
        Litanies.cast(APOSTLES_COURT, ApostlesCourtLitany.INSTANCE);
        Litanies.cast(NUNCIOS_BLESSING, NuncioBlessingLitany.INSTANCE);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(FoughtLitanies::onHurt);
        ServerLivingEntityEvents.AFTER_DEATH.register(FoughtLitanies::onDeath);
    }

    /** The litany a creature of this kind teaches whoever fought it, or null. */
    public static @Nullable Identifier taughtBy(EntityType<?> type)
    {
        if (sources == null)
            sources = Map.ofEntries(
                    Map.entry(VoidHeartEntities.AUROCHS, RIME_GLAZE),
                    Map.entry(VoidHeartEntities.INGROWN, INGROWN_RIDGE),
                    Map.entry(VoidHeartEntities.PEACOCK, PEACOCK_FAN),
                    Map.entry(VoidHeartEntities.PENDULUM, PENDULUM_SWING),
                    Map.entry(VoidHeartEntities.LAMMERGEIER, LAMMERGEIER_LIFT),
                    Map.entry(VoidHeartEntities.CAP_MOTHER, CAP_SPROUTS),
                    Map.entry(VoidHeartEntities.STOKER, STOKER_RAM),
                    Map.entry(VoidHeartEntities.TREANT, TREANT_ROOTING),
                    Map.entry(VoidHeartEntities.COLONY_BELL, COLONY_BELL),
                    Map.entry(InvasionContent.GORGER, DEVOURING_BITE),
                    Map.entry(VoidHeartEntities.TALLYMAN, TALLYMANS_COUNT),
                    // A breach's worm is fought outside and in its belly: either fight teaches it
                    Map.entry(net.voxelindustry.voidheart.common.invasion.worm.WormContent.JORMUNGANDR, WORMS_GULP),
                    Map.entry(net.voxelindustry.voidheart.common.invasion.worm.WormContent.HEART, WORMS_GULP),
                    Map.entry(VoidHeartEntities.APOSTLE, APOSTLES_COURT),
                    Map.entry(VoidHeartEntities.NUNCIO, NUNCIOS_BLESSING));
        return sources.get(type);
    }

    private static void onHurt(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (damage <= 0 || taughtBy(entity.getType()) == null)
            return;
        var fighter = fighter(source);
        if (fighter != null)
            entity.getAttachedOrCreate(FOUGHT_BY, HashSet::new).add(fighter);
    }

    /** The player behind a blow: who struck or shot it, or whose creature did. */
    private static @Nullable UUID fighter(DamageSource source)
    {
        var by = source.getEntity();
        if (by instanceof ServerPlayer player)
            return player.getUUID();
        // What got up for a player strikes for them, as a pet does
        var lent = by == null ? null : Blessing.lentTo(by);
        if (lent != null)
            return lent;
        if (by instanceof OwnableEntity owned && owned.getOwnerReference() != null)
            return owned.getOwnerReference().getUUID();
        return null;
    }

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        var litany = taughtBy(entity.getType());
        if (litany == null || !(entity.level() instanceof ServerLevel level))
            return;
        // The killing blow fires no after-damage event, so its striker is counted here
        var fought = entity.getAttachedOrCreate(FOUGHT_BY, HashSet::new);
        var killer = fighter(source);
        if (killer != null)
            fought.add(killer);
        for (var id : fought)
        {
            var player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null)
                teach(player, litany);
        }
    }

    /** Gives a player the litany's blueprint, if they lacked it, and tells them so. */
    public static boolean teach(ServerPlayer player, Identifier litany)
    {
        if (!BlessedContraptionItem.learn(player, litany))
            return false;
        player.sendOverlayMessage(Component.translatable(MODID + ".litany.fought", Component.translatable(Blueprints.nameKey(litany))));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
        return true;
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
