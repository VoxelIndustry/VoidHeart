package net.voxelindustry.voidheart.common.content.rune.mark;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarBlock;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Graven Marks: runes carried in a player's own flesh. One is taken by eating a mark made at the altar from an inscribed Lesser slate, one for each graft
 * the player has taken. A mark is never empty and never left at home: it answers Wound, Brink, Fall or Heartbreak paid in hunger. Its weight is held back for good from the strain every other rune may use. Marks are kept through death; salt rubbed in at a Void Altar scours
 * the newest away, with no refund.
 */
public final class GravenMarks
{
    /** Kept through death, and known to its own player, so a hand holding salt at the altar knows there is something to scour. */
    public static final AttachmentType<BodyMarks> MARKS = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "graven_marks"),
            builder -> builder.persistent(BodyMarks.CODEC).copyOnDeath().syncWith(BodyMarks.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** The altar rite that makes a mark from an inscribed Lesser slate. */
    public static final Identifier RECIPE = Identifier.fromNamespaceAndPath(MODID, "altar/graven_mark");

    private GravenMarks()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(GravenMarks::scourAtAltar);
        // The altar makes a mark only from a slate whose rune the body can carry
        AltarRecipe.catalystRule(RECIPE, stack -> stack.getItem() instanceof RuneSlateItem slate && MarkRules.reads(slate.rune(stack)));
    }

    public static List<Rune> marks(Player player)
    {
        return player.getAttachedOrElse(MARKS, BodyMarks.NONE).marks();
    }

    /**
     * The strain left for every other rune the player inscribes or uses: what they bear, less what their marks and those graven in their creatures' hides
     * weigh. Only the server knows.
     */
    public static int bearable(Player player)
    {
        var server = player.level().getServer();
        return Knowledge.of(server, player.getUUID()).bearableStrain(Knowledge.rules()) - MarkRules.weight(marks(player)) - hideWeight(server, player.getUUID());
    }

    /** What the marks graven in the hides of every creature this player keeps, and in the flesh of every pet whose marks they bear, weigh together. */
    public static int hideWeight(MinecraftServer server, UUID player)
    {
        return AbominationRoster.get(server).hideWeightOf(player) + PetMarkRoster.get(server).weightOf(player);
    }

    /** Whether the player still bears their marks and every mark graven into their creatures, as they don't once attunement was taken back. */
    public static boolean bearsAll(ServerPlayer player)
    {
        return MarkRules.borne(marks(player), hideWeight(player.level().getServer(), player.getUUID()), VoidGrafts.attunementOf(player));
    }

    /** Whether one of these marks, borne by this player, answers as this graven litany for them, who must be online and still bear every mark they hold. */
    public static boolean carriesLitany(MinecraftServer server, UUID bearer, List<Rune> marks, Identifier litany)
    {
        var player = marks.isEmpty() ? null : server.getPlayerList().getPlayer(bearer);
        return player != null && bearsAll(player) && marks.stream().anyMatch(mark -> litany.equals(Litanies.gravenAs(server, bearer, mark)));
    }

    /**
     * Takes the rune into the player's flesh as a mark, unless it can't be.
     *
     * @return why it was refused, or null when it is now carried
     */
    public static MarkRules.@Nullable Refusal take(ServerPlayer player, Rune rune)
    {
        var refusal = MarkRules.refusal(rune, marks(player), hideWeight(player.level().getServer(), player.getUUID()), VoidGrafts.attunementOf(player));
        if (refusal == null)
            player.setAttached(MARKS, player.getAttachedOrElse(MARKS, BodyMarks.NONE).with(rune));
        return refusal;
    }

    /**
     * Scours the newest mark away, for good.
     *
     * @return the mark scoured, or null when the player carries none
     */
    public static @Nullable Rune scourNewest(ServerPlayer player)
    {
        var marks = player.getAttachedOrElse(MARKS, BodyMarks.NONE);
        if (marks.isEmpty())
            return null;
        var newest = marks.marks().getLast();
        var left = marks.withoutNewest();
        if (left.isEmpty())
            player.removeAttached(MARKS);
        else
            player.setAttached(MARKS, left);
        return newest;
    }

    /** For commands and tests. */
    public static void clear(ServerPlayer player)
    {
        player.removeAttached(MARKS);
    }

    /**
     * Pays a mark's answer in hunger, which a starved body can't give. A Void mark answers only where the void
     * reaches, and a Fouled one corrupts its bearer each time. A body that no longer bears its marks gets no answer from them, and a graven litany never
     * answers.
     *
     * @return whether it was paid; nothing is taken when it can't be
     */
    public static boolean pay(ServerPlayer player, Rune rune)
    {
        if (!bearsAll(player) || Litanies.gravenAs(player.level().getServer(), player.getUUID(), rune) != null)
            return false;
        var element = rune.single(GlyphRole.ELEMENT).orElse(null);
        if (element == Glyph.VOID && !(player.level() instanceof ServerLevel level && RunePayment.voidReaches(level, player.blockPosition())))
            return false;
        if (!player.hasInfiniteMaterials())
        {
            if (player.getFoodData().getFoodLevel() <= 0)
                return false;
            player.causeFoodExhaustion(MarkRules.exhaustion(rune));
        }
        RunePayment.foul(player, rune);
        return true;
    }

    /**
     * Sneaking with salt in hand at a Void Altar rubs it into the newest mark and scours it away. The salt burns, and the rune is gone for good.
     */
    private static InteractionResult scourAtAltar(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        var salt = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || player.isSpectator() || !salt.is(VoidHeartItems.SALT)
                || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof VoidAltarBlock) || marks(player).isEmpty())
            return InteractionResult.PASS;
        if (!player.hasInfiniteMaterials() && salt.getCount() < MarkRules.SCOUR_SALT)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".graven_mark.scour_salt", MarkRules.SCOUR_SALT));
            return InteractionResult.FAIL;
        }
        if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;

        var scoured = scourNewest(server);
        if (scoured == null)
            return InteractionResult.FAIL;
        salt.consume(MarkRules.SCOUR_SALT, player);
        player.hurtServer(serverLevel, serverLevel.damageSources().source(SaltWard.DAMAGE), MarkRules.SCOUR_BURN);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 0.7F);
        player.sendSystemMessage(Component.translatable(MODID + ".graven_mark.scoured", RuneText.describe(scoured)));
        return InteractionResult.SUCCESS;
    }
}
