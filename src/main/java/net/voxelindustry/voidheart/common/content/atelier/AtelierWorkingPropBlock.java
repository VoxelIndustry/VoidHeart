package net.voxelindustry.voidheart.common.content.atelier;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.BlueprintOwner;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.fight.RewardPresses;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The atelier's props that do something when used: the study's desk, whose diary each player reads and the first time keeps a leaf of, and the
 * vault, from which each who saw the Mess fall takes one Portolan and one blessed contraption in their name, or carries an absent mate's. What each atelier remembers of them is in
 * {@link AtelierRecords}.
 */
public class AtelierWorkingPropBlock extends AtelierPropBlock
{
    protected AtelierWorkingPropBlock(Properties properties, AtelierProp prop)
    {
        super(properties, prop);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user))
            return InteractionResult.SUCCESS;
        var records = AtelierRecords.get(server);
        var site = Ateliers.at(server.getSeed(), DistrictPos.at(pos.getX(), pos.getZ()));
        if (records == null || site == null)
            return InteractionResult.PASS;
        if (prop() == AtelierProp.STUDY_DESK)
            read(server, pos, user, records, site);
        else if (prop() == AtelierProp.REWARD_VAULT)
            claim(server, pos, user, records, site);
        return InteractionResult.SUCCESS;
    }

    private static void read(ServerLevel level, BlockPos pos, ServerPlayer reader, AtelierRecords records, AtelierSite site)
    {
        ServerPlayNetworking.send(reader, new AtelierPayloads.Read(StudyLeafItem.LEAF));
        Milestone.ATELIER_DIARY.reach(reader);
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.8F);
        if (!records.read(site, reader.getUUID()))
            return;
        give(reader, new ItemStack(VoidHeartItems.STUDY_LEAF));
        reader.sendOverlayMessage(Component.translatable(MODID + ".atelier.diary.taken"));
    }

    private static void claim(ServerLevel level, BlockPos pos, ServerPlayer player, AtelierRecords records, AtelierSite site)
    {
        var record = records.of(site);
        if (!record.fallen())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".atelier.vault.shut"));
            return;
        }
        if (!record.witnessed(player.getUUID()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".atelier.vault.stranger"));
            return;
        }
        if (RewardPresses.heldOver(player, record.shares().ownerOfNext(player.getUUID())))
            return;
        boolean portolan = records.claim(site, player.getUUID());
        var owner = records.takeContraption(site, player.getUUID());
        if (!portolan && owner.isEmpty())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".atelier.vault.claimed"));
            return;
        }
        if (portolan)
            give(player, new ItemStack(VoidHeartItems.PORTOLAN));
        owner.ifPresent(id -> give(player, BlessedContraptionItem.keptFor(
                BlessedContraptionItem.favouring(new ItemStack(VoidHeartItems.BLESSED_CONTRAPTION), Blueprints.DRAGOON_BEAM),
                BlueprintOwner.of(level.getServer(), id))));
        level.playSound(null, pos, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1, 0.8F);
        level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.02);
        player.sendOverlayMessage(Component.translatable(MODID + ".atelier.vault.given"));
    }

    private static void give(Player player, ItemStack stack)
    {
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }
}
