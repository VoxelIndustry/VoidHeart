package net.voxelindustry.voidheart.common.content.abomination.wraith;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whoever holds one of the palatine halls' creatures in their sight a moment learns how a body might be built that is only there when it chooses: the
 * blueprint of the Wraith frames.
 */
public final class PalatineGlimpse
{
    private static final int    CHECK_TICKS = 5;
    /** How long, in ticks, the creature must be looked at, and from how far it may be, for the halls are wide. */
    public static final  int    LOOK_TICKS  = 15;
    private static final double REACH       = 96;
    /** How far past its box a look still finds a creature. */
    private static final double LENIENCY    = 0.3;

    private static final Map<UUID, Integer> LOOKS = new HashMap<>();

    private PalatineGlimpse()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidPalatine.WORLD_KEY && level.getGameTime() % CHECK_TICKS == 0)
                look(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOOKS.clear());
    }

    private static void look(ServerLevel level)
    {
        var looking = new HashSet<UUID>();
        for (var player : level.players())
        {
            if (player.isSpectator() || Knowledge.of(level.getServer(), player.getUUID()).knowsBlueprint(Blueprints.WRAITH_FRAME) || !sees(player))
                continue;
            looking.add(player.getUUID());
            if (LOOKS.merge(player.getUUID(), CHECK_TICKS, Integer::sum) >= LOOK_TICKS)
                learn(player);
        }
        // Whoever looked away, left the halls or left the game begins again
        LOOKS.keySet().retainAll(looking);
    }

    /** Whether one of the halls' creatures lies in the middle of this player's view with nothing before it. */
    public static boolean sees(ServerPlayer player)
    {
        var eyes = player.getEyePosition();
        var far = eyes.add(player.getLookAngle().scale(REACH));
        var end = player.level().clip(new ClipContext(eyes, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
        for (var creature : player.level().getEntities(player, new AABB(eyes, end).inflate(1), PalatineGlimpse::shown))
        {
            var box = creature.getBoundingBox().inflate(LENIENCY);
            if (box.contains(eyes) || box.clip(eyes, end).isPresent())
                return true;
        }
        return false;
    }

    /** Whether this is one of theirs, or a limb of one, and there to be seen: a sleeper still taken for a statue is not. */
    private static boolean shown(Entity entity)
    {
        var creature = entity instanceof KeeperPart part ? part.keeper() : entity;
        return creature != null && creature.is(VoidHeartTags.MOBS_PALATINE) && entity.isPickable() && !creature.isInvisible()
               && !(creature instanceof Gisant sleeper && sleeper.phase() == Gisant.Phase.SET);
    }

    private static void learn(ServerPlayer player)
    {
        LOOKS.remove(player.getUUID());
        if (!BlessedContraptionItem.learn(player, Blueprints.WRAITH_FRAME))
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".wraith_frame.learned").withStyle(ChatFormatting.LIGHT_PURPLE));
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(VoidHeartSounds.WRAITH_WHISPER), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), 0.8F, 0.7F, player.getRandom().nextLong()));
    }
}
