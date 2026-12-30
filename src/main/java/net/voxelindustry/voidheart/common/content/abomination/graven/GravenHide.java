package net.voxelindustry.voidheart.common.content.abomination.graven;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.CreatureRunes;
import net.voxelindustry.voidheart.common.content.rune.GearRunes;
import net.voxelindustry.voidheart.common.content.rune.GearTriggers;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.mark.BodyMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarkItem;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Graven Hide: Graven Marks eaten by a creature of the Amalgamation Organ, which answer a blow, a drop below the brink or a hard landing from its hide, as a
 * player's own marks do from theirs. Its maker or a covenant mate who has studied it feeds the mark; the roster keeps what each hide carries, so its weight
 * is held back from its maker's tolerance wherever the body is. Each answer is paid in the creature's own flesh, and salt scours the newest mark away.
 */
public final class GravenHide
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "graven_hide");

    /**
     * The marks in a creature's hide as every client near it sees them, to cut them into its skin. Not saved: the roster keeps them, and the creature
     * copies them over as it loads and whenever they change.
     */
    public static final AttachmentType<BodyMarks> SHOWN = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "graven_hide"),
            builder -> builder.syncWith(BodyMarks.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** When each mark in a creature's hide may answer again, oldest first. Lost with the creature, as a player's are when they leave. */
    private static final Map<Abomination, long[]> READY_AT = new WeakHashMap<>();

    private GravenHide()
    {
    }

    /** Loads the attachment with the mod, so the client knows it before any creature syncs it. */
    public static void register()
    {
    }

    /** Copies the roster's marks onto the creature for its clients, if they changed. */
    public static void show(ServerLevel level, Abomination body)
    {
        var marks = AbominationRoster.get(level.getServer()).marksOf(body.getUUID());
        var shown = body.getAttachedOrElse(SHOWN, BodyMarks.NONE).marks();
        if (shown.equals(marks))
            return;
        if (marks.isEmpty())
            body.removeAttached(SHOWN);
        else
            body.setAttached(SHOWN, new BodyMarks(marks));
    }

    /** The marks a client sees cut into the creature's hide, oldest first. */
    public static List<Rune> shown(Abomination body)
    {
        return body.getAttachedOrElse(SHOWN, BodyMarks.NONE).marks();
    }

    public static List<Rune> marks(Abomination body)
    {
        if (!(body.level() instanceof ServerLevel level))
            return List.of();
        return AbominationRoster.get(level.getServer()).marksOf(body.getUUID());
    }

    /** Whether a mark in the creature's hide answers as this graven litany for its maker, who must be online and bear their marks. */
    public static boolean carriesLitany(Abomination body, Identifier litany)
    {
        var maker = body.makerId();
        return maker != null && body.level() instanceof ServerLevel level && GravenMarks.carriesLitany(level.getServer(), maker, marks(body), litany);
    }

    // Graving and scouring --------------------------------------------------------------------------------------------

    /** Whether this is something a hand graves into a hide or scours from it. */
    public static boolean handles(ItemStack stack)
    {
        return stack.getItem() instanceof GravenMarkItem || stack.is(VoidHeartItems.SALT);
    }

    /**
     * A Graven Mark used on a creature is eaten into its hide; salt used on it, sneaking, scours the newest mark away. Only its maker and their covenant
     * mates may do either, and graving asks for the research.
     */
    public static InteractionResult use(Player player, Abomination body, ItemStack stack)
    {
        boolean salt = stack.is(VoidHeartItems.SALT);
        if (salt && !player.isSecondaryUseActive())
            return InteractionResult.PASS;
        // The client only knows what the hide shows, so it leaves a bare one to whatever else salt does
        if (!(player instanceof ServerPlayer server) || !(body.level() instanceof ServerLevel level))
            return salt && shown(body).isEmpty() ? InteractionResult.PASS : InteractionResult.SUCCESS;
        var maker = body.makerId();
        if (maker == null || !Covenants.allied(level.getServer(), maker, player.getUUID()))
            return InteractionResult.PASS;
        return salt ? scour(server, level, body, maker, stack) : engrave(server, level, body, maker, stack);
    }

    private static InteractionResult engrave(ServerPlayer player, ServerLevel level, Abomination body, UUID maker, ItemStack stack)
    {
        var server = level.getServer();
        if (!Knowledge.hasCompleted(server, player.getUUID(), RESEARCH))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_hide.unknown"));
            return InteractionResult.FAIL;
        }
        // The maker's own marks are only read from them, and the hide's weight is theirs to bear, so they must be here for it
        var makerPlayer = server.getPlayerList().getPlayer(maker);
        if (makerPlayer == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_hide.refused.away"));
            return InteractionResult.FAIL;
        }
        var rune = GravenMarkItem.rune(stack);
        var roster = AbominationRoster.get(server);
        int held = GravenMarks.hideWeight(server, maker) + MarkRules.weight(GravenMarks.marks(makerPlayer));
        var refusal = HideRules.refusal(rune, roster.marksOf(body.getUUID()), body.design().size(), held, VoidGrafts.attunementOf(server, maker));
        if (refusal == null && !roster.engrave(maker, body.design().size(), body.getUUID(), rune))
            refusal = HideRules.Refusal.UNREAD;
        if (refusal != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_hide.refused." + refusal.key()));
            return InteractionResult.FAIL;
        }
        stack.consume(1, player);
        body.remember(AbominationMemoir.Moment.GRAVEN, RuneText.describe(rune));
        Milestone.GRAVEN_HIDE.reach(player);
        show(level, body);
        level.playSound(null, body.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, 1, 0.6F);
        level.playSound(null, body.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 1, 0.7F);
        var center = body.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SCULK_SOUL, center.x, center.y, center.z, 12, body.getBbWidth() / 3, body.getBbHeight() / 3, body.getBbWidth() / 3, 0.02);
        player.sendSystemMessage(Component.translatable(MODID + ".graven_hide.taken", RuneText.describe(rune)));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult scour(ServerPlayer player, ServerLevel level, Abomination body, UUID maker, ItemStack salt)
    {
        var roster = AbominationRoster.get(level.getServer());
        if (roster.marksOf(body.getUUID()).isEmpty())
            return InteractionResult.PASS;
        if (!player.hasInfiniteMaterials() && salt.getCount() < HideRules.SCOUR_SALT)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_hide.scour_salt", HideRules.SCOUR_SALT));
            return InteractionResult.FAIL;
        }
        var scoured = roster.scourNewest(body.getUUID());
        if (scoured.isEmpty())
            return InteractionResult.FAIL;
        salt.consume(HideRules.SCOUR_SALT, player);
        show(level, body);
        // The salt burns, but never past the last of its health, since a creature's death is for good
        float burn = Math.min(HideRules.SCOUR_BURN, body.getHealth() - 1);
        if (burn > 0)
            body.hurtServer(level, level.damageSources().source(SaltWard.DAMAGE), burn);
        level.playSound(null, body.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1, 0.7F);
        player.sendSystemMessage(Component.translatable(MODID + ".graven_hide.scoured", RuneText.describe(scoured.get())));
        return InteractionResult.SUCCESS;
    }

    // Answering -------------------------------------------------------------------------------------------------------

    /**
     * The creature was hurt: Wound marks answer whoever struck it, never an ally of its maker, and Brink marks a drop below the brink. Called once the hurt has
     * landed.
     */
    public static void hurt(ServerLevel level, Abomination body, DamageSource source, float before, float after)
    {
        if (GearRunes.acting() || !body.isAlive())
            return;
        var marks = marks(body);
        if (marks.isEmpty())
            return;
        // A fall answers no Wound, but a drop below the brink is one whatever dealt it, as a player's marks have it
        boolean fall = source.is(DamageTypeTags.IS_FALL);
        var attacker = !fall && source.getEntity() instanceof LivingEntity living && living != body && living.isAlive() ? living : null;
        boolean brink = GearTriggers.crossesBrink(before, after, body.getMaxHealth());
        answerAll(level, body, marks, attacker, false, brink);
    }

    /** The creature landed from high enough: every Fall mark answers, whether it hurt or not. */
    public static void landed(Abomination body, double fallDistance)
    {
        if (GearRunes.acting() || !body.isAlive() || !GearTriggers.landsHard(fallDistance) || !(body.level() instanceof ServerLevel level))
            return;
        var marks = marks(body);
        if (!marks.isEmpty())
            answerAll(level, body, marks, null, true, false);
    }

    private static void answerAll(ServerLevel level, Abomination body, List<Rune> marks, @Nullable LivingEntity attacker, boolean landing, boolean brink)
    {
        var maker = body.makerId();
        if (maker == null)
            return;
        var readyAt = READY_AT.computeIfAbsent(body, key -> new long[HideRules.room(key.design().size())]);
        long now = level.getGameTime();
        for (int i = 0; i < marks.size() && i < readyAt.length; i++)
        {
            if (!GearTriggers.rested(now, readyAt[i]))
                continue;
            var mark = marks.get(i);
            var rest = answer(level, body, maker, mark, attacker, landing, brink);
            if (rest > 0)
                readyAt[i] = now + rest;
        }
    }

    /** @return the ticks the mark rests now that it answered, or 0 when it didn't */
    private static int answer(ServerLevel level, Abomination body, UUID maker, Rune mark, @Nullable LivingEntity attacker, boolean landing, boolean brink)
    {
        var cast = RuneEffects.resolve(mark, RuneCarrier.BODY);
        if (cast == null)
            return 0;
        return CreatureRunes.answer(level, body, RuneAct.graven(level, cast, body, maker), mark, attacker, landing, brink, () -> pay(level, body, mark));
    }

    /**
     * Pays an answer in the creature's own flesh, never below the floor. A Void mark answers only where the void reaches, and a Fouled one corrupts its maker
     * when they are near enough to feel it. A graven litany never answers.
     */
    private static boolean pay(ServerLevel level, Abomination body, Rune mark)
    {
        if (body.makerId() != null && Litanies.gravenAs(level.getServer(), body.makerId(), mark) != null)
            return false;
        if (mark.single(GlyphRole.ELEMENT).orElse(null) == Glyph.VOID && !RunePayment.voidReaches(level, body.blockPosition()))
            return false;
        if (!HideRules.affords(mark, body.getHealth(), body.getMaxHealth()))
            return false;
        var maker = body.makerId() == null ? null : level.getServer().getPlayerList().getPlayer(body.makerId());
        // As the maker's own marks do, a hide's fall silent once the maker no longer bears them all, as when attunement was taken back
        if (body.makerId() != null && !MarkRules.borne(maker == null ? List.of() : GravenMarks.marks(maker),
                GravenMarks.hideWeight(level.getServer(), body.makerId()), VoidGrafts.attunementOf(level.getServer(), body.makerId())))
            return false;
        body.setHealth(body.getHealth() - HideRules.price(mark));
        var center = body.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, center.x, center.y, center.z, 3, body.getBbWidth() / 3, body.getBbHeight() / 4, body.getBbWidth() / 3, 0.1);
        if (maker != null && maker.level() == level && maker.distanceToSqr(body) <= RuneBalance.BOLT_RANGE * RuneBalance.BOLT_RANGE)
            RunePayment.foul(maker, mark);
        return true;
    }
}
