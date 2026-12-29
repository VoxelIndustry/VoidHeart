package net.voxelindustry.voidheart.common.content.armor;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The ablative plating at work: what its wearer would lose past {@value ArmorBalance#PLATING_THRESHOLD} health over a second ({@link PlatingWindow}),
 * once armour, enchantments, the frame and the socketed apparatus have had the blows, is paid from the frame's charge by the point, as far as the charge
 * goes. It takes what the apparatus takes and lets through what
 * the apparatus lets through, and goes with the exoskeleton power when the frame runs low.
 * <p>
 * The plate nearest the blow ({@link PlatingPlate}) is kept on the wearer with when it paid and synced to every client, which flashes its seam.
 */
public final class AblativePlating
{
    private static final int FLAKE_RGB  = 0x2A2232;
    private static final int SEAM_RGB   = 0x6A4C9A;
    private static final int FLAKES     = 10;
    private static final int SEAM_MOTES = 4;

    /**
     * When the plating last paid and which plate took it.
     */
    public record Struck(long at, int plate)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Struck> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Struck::at,
                ByteBufCodecs.VAR_INT, Struck::plate,
                Struck::new);
    }

    public static final AttachmentType<Struck> STRUCK = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "armor_plating_struck"),
            builder -> builder.syncWith(Struck.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private AblativePlating()
    {
    }

    /** Loads the class, so its attachment is registered with the rest at startup. */
    public static void register()
    {
    }

    /**
     * Takes what it can of a blow that armour, enchantments, the frame and the socketed apparatus have already had.
     *
     * @return what is left for absorption hearts and health
     */
    public static float absorb(Player player, DamageSource source, float damage)
    {
        if (!(player instanceof ServerPlayer server) || damage <= 0 || source.is(ShieldingApparatus.BYPASSES))
            return damage;
        var worn = ArmorWear.worn(server);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN || !ArmorWear.load(server).plating())
            return damage;
        var under = UnderFrames.of(server);
        long now = server.level().getGameTime();
        var window = ArmorWear.platingWindow(server);
        float taken = ArmorDrain.platingTaken(damage, window.room(now), ArmorWear.charge(server), under, source.is(FrameGuard.RENDS_FRAMES));
        window.lose(now, damage - taken);
        if (taken <= 0)
            return damage;
        ArmorWear.draw(server, ArmorDrain.platingCost(taken, under));
        show(server, source);
        return damage - taken;
    }

    private static void show(ServerPlayer player, DamageSource source)
    {
        var from = source.getSourcePosition();
        var center = player.getBoundingBox().getCenter();
        int plate = from == null ? PlatingPlate.CHEST
                    : PlatingPlate.facing(player.yBodyRot, from.x - center.x, from.y - center.y, from.z - center.z, player.getBbHeight());
        var level = player.level();
        player.setAttached(STRUCK, new Struck(level.getGameTime(), plate));

        var at = platePosition(player, plate);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHERITE_BLOCK.defaultBlockState()), at.x, at.y, at.z, FLAKES,
                0.18, 0.12, 0.18, 0.15);
        level.sendParticles(new DustParticleOptions(FLAKE_RGB, 1.2F), at.x, at.y, at.z, FLAKES / 2, 0.2, 0.15, 0.2, 0.02);
        level.sendParticles(new DustParticleOptions(SEAM_RGB, 0.7F), at.x, at.y, at.z, SEAM_MOTES, 0.15, 0.05, 0.15, 0.01);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.ABLATIVE_PLATING, SoundSource.PLAYERS, 1, 1);
    }

    /**
     * Where a plate hangs on the frame, in the world.
     */
    public static Vec3 platePosition(Player player, int plate)
    {
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        var forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        var right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        double height = player.getBbHeight();
        double width = player.getBbWidth();
        var feet = player.position();
        return switch (plate)
        {
            case PlatingPlate.RIGHT_SHOULDER -> feet.add(right.scale(width * 0.55)).add(0, height * 0.82, 0);
            case PlatingPlate.LEFT_SHOULDER -> feet.add(right.scale(-width * 0.55)).add(0, height * 0.82, 0);
            default -> feet.add(forward.scale(width * 0.5)).add(0, height * 0.7, 0);
        };
    }
}
