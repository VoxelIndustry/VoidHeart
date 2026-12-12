package net.voxelindustry.voidheart.common.content.carving;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.research.Research;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A whole carving is read by looking at it for a moment, by whoever has studied what it shows. Read, it stays known: the carving need not stay whole after.
 */
public final class CarvingReading
{
    /** How often, in ticks, players' gazes are checked. */
    private static final int CHECK_TICKS = 5;
    /** How long, in ticks, a carving must be looked at to be read. */
    public static final int READ_TICKS = 40;
    private static final double REACH = 8;
    /** How long, in ticks, before someone who cannot read a carving is told so again. */
    private static final int UNREAD_REMINDER_TICKS = 200;
    private static final float READ_VOLUME = 0.8F;
    private static final float READ_PITCH = 0.7F;

    private static final Map<UUID, Integer> GAZES = new HashMap<>();
    private static final Map<UUID, Long> TOLD_AT = new HashMap<>();

    private CarvingReading()
    {
    }

    /** What a player must have studied before a carving of each kind means anything to them. */
    public static Identifier research(CarvingKind kind)
    {
        return switch (kind)
        {
            case DAEDALUS -> Identifier.fromNamespaceAndPath(MODID, "daedalus");
            case SHORES -> Identifier.fromNamespaceAndPath(MODID, "the_shores");
        };
    }

    public static boolean hasRead(ServerPlayer player, CarvingKind kind)
    {
        return Knowledge.of(player.level().getServer(), player.getUUID()).hasRead(kind.getSerializedName());
    }

    static void tick(ServerLevel level)
    {
        if (level.getGameTime() % CHECK_TICKS != 0 || level.players().isEmpty())
            return;
        var carvings = Carvings.get(level);
        if (!carvings.hasComplete())
        {
            for (var player : level.players())
                GAZES.remove(player.getUUID());
            return;
        }
        for (var player : level.players())
        {
            var carving = player.isSpectator() ? null : lookedAt(player, carvings);
            if (carving == null)
            {
                GAZES.remove(player.getUUID());
                continue;
            }
            int gaze = GAZES.merge(player.getUUID(), CHECK_TICKS, Integer::sum);
            if (gaze >= READ_TICKS)
                read(level, player, carving.kind());
        }
    }

    private static @Nullable Carving lookedAt(ServerPlayer player, Carvings carvings)
    {
        var hit = player.pick(REACH, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult block))
            return null;
        for (var carving : carvings.all())
            if (carving.isComplete() && carving.frame().pixelOf(block.getBlockPos(), block.getDirection(), block.getLocation()) != null)
                return carving;
        return null;
    }

    private static void read(ServerLevel level, ServerPlayer player, CarvingKind kind)
    {
        var server = level.getServer();
        var data = Knowledge.of(server, player.getUUID());
        if (data.hasRead(kind.getSerializedName()))
            return;
        var research = research(kind);
        if (!data.getCompleted().contains(research))
        {
            long now = level.getGameTime();
            var told = TOLD_AT.get(player.getUUID());
            if (told == null || now - told >= UNREAD_REMINDER_TICKS)
            {
                TOLD_AT.put(player.getUUID(), now);
                player.sendOverlayMessage(Component.translatable(MODID + ".carving.unread", Component.translatable(Research.nameKey(research)))
                        .withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        data.read(kind.getSerializedName());
        KnowledgeState.get(server).setDirty();
        GAZES.remove(player.getUUID());
        player.sendSystemMessage(Component.translatable(MODID + ".carving.read." + kind.getSerializedName())
                .withStyle(kind == CarvingKind.SHORES ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_AQUA));
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_RESONATE), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), READ_VOLUME, READ_PITCH, player.getRandom().nextLong()));
    }

    /** Forgets every gaze, on leaving a world. */
    public static void clear()
    {
        GAZES.clear();
        TOLD_AT.clear();
    }
}
