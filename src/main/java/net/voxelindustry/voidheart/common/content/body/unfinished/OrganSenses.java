package net.voxelindustry.voidheart.common.content.body.unfinished;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.abomination.CreatureSenses;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a player's own new eyes and ears take in, shown to them as what their creatures sense is. */
final class OrganSenses
{
    private record Sensed(ServerLevel level, List<Integer> foes)
    {
    }

    private static final AttachmentType<Sensed> SENSED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "organ_sensed"));

    private OrganSenses()
    {
    }

    static void tick(ServerPlayer player)
    {
        if ((player.tickCount + player.getId()) % OrganBalance.SENSES_EVERY != 0)
            return;
        boolean senses = Unfinished.has(player, Organ.EYES) || Unfinished.has(player, Organ.EARS);
        var last = player.getAttached(SENSED);
        if (!senses && last == null)
            return;
        var now = new Sensed(player.level(), senses && !player.isSpectator() ? sense(player) : List.of());
        if (!now.equals(last))
            CreatureSenses.send(player, player.getId(), now.foes());
        if (senses)
            player.setAttached(SENSED, now);
        else
            player.removeAttached(SENSED);
    }

    private static List<Integer> sense(ServerPlayer player)
    {
        boolean sees = Unfinished.has(player, Organ.EYES);
        double reach = sees ? OrganBalance.SIGHT : OrganBalance.HEARING;
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), candidate -> candidate != player
                        && candidate.isAlive() && !candidate.isSpectator() && candidate.distanceTo(player) <= reach
                        && (sees ? finds(player, candidate) : hears(player, candidate)))
                .stream().map(LivingEntity::getId).sorted().toList();
    }

    /** Whatever can't be seen, and any foe standing in the dark. */
    private static boolean finds(ServerPlayer player, LivingEntity candidate)
    {
        var level = player.level();
        boolean hidden = candidate.isInvisible() ? !RuneAllies.allied(level, player.getUUID(), candidate)
                : CreatureSenses.hostile(level, player.getUUID(), candidate)
                  && level.getMaxLocalRawBrightness(BlockPos.containing(candidate.getEyePosition())) <= OrganBalance.DARK;
        return hidden && player.hasLineOfSight(candidate);
    }

    private static boolean hears(ServerPlayer player, LivingEntity candidate)
    {
        return CreatureSenses.hostile(player.level(), player.getUUID(), candidate) && CreatureSenses.heard(candidate);
    }
}
