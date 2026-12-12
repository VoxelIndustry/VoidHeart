package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The grilles across the Precentor's gatehouse and the sealed throne's. One lifts, course by course from the bottom, while anyone stands at it who may
 * pass: someone whose covenant has between them seen the falls it asks for, so a party carries a newcomer through. Once nobody who may pass is near it
 * lets itself down again from the top, stopping over anyone still under it or any block wedged in it that a piston wouldn't pop. Whoever comes to it
 * shut and may not pass is told so.
 */
public final class PrecentorGate
{
    /** The six pilgrims a covenant must have seen fall, a bit for each one's ordinal. */
    public static final int SIX = sixMask();

    /** How often a course lifts, and every how many lifts' time one comes down. */
    public static final int  LIFT_TICKS = 2;
    private static final int LOWER_EVERY = 2;
    /** How near the grille's middle, across and up or down, someone must stand for it to lift for them. */
    public static final double NEAR      = 7;
    private static final double NEAR_HIGH = 6;
    /** How near the grille someone who may not pass is told so, and how often. */
    private static final double TELL_NEAR  = 4;
    private static final int    TELL_EVERY = 10 * 20;
    /** How many courses up from the passage's floor stand in a player's way. */
    private static final int    PASSAGE_COURSES = 2;
    /** Stone ground off the bars of a course as it lifts or comes down. */
    private static final int    GRIT       = 2;

    private static final Map<UUID, Long> TOLD = new HashMap<>();

    /** A grille, and the falls a covenant must have seen between them, a bit for each pilgrim's ordinal, for it to lift. */
    public enum Grille
    {
        PRECENTOR(ShoresPlan.PRECENTOR_DOMINION, SIX, "gui.voidheart.shores.grille_shut"),
        SEALED(ShoresLanding.SEALED, 1 << ShoresPilgrim.PRECENTOR.ordinal(), "gui.voidheart.shores.sealed_grille_shut");

        private final int    dominion;
        private final int    needs;
        private final String shut;

        Grille(int dominion, int needs, String shut)
        {
            this.dominion = dominion;
            this.needs = needs;
            this.shut = shut;
        }

        public int dominion()
        {
            return dominion;
        }

        public boolean passes(int seen)
        {
            return (seen & needs) == needs;
        }

        public boolean passes(MinecraftServer server, UUID player)
        {
            return passes(seenBy(server, player));
        }
    }

    private PrecentorGate()
    {
    }

    private static int sixMask()
    {
        int mask = 0;
        for (var kind : ShoresPilgrim.SIX)
            mask |= 1 << kind.ordinal();
        return mask;
    }

    /** Whether the falls a covenant has seen between them let its members through the Precentor's grille. */
    public static boolean passes(int seen)
    {
        return Grille.PRECENTOR.passes(seen);
    }

    /** The falls a player and the rest of their covenant have seen between them. */
    public static int seenBy(MinecraftServer server, UUID player)
    {
        var state = PilgrimState.get(server);
        int seen = state.seenMask(player);
        for (var mate : Covenants.matesOf(server, player))
            seen |= state.seenMask(mate);
        return seen;
    }

    /** Whether the Precentor's grille lifts for a player. */
    public static boolean passes(MinecraftServer server, UUID player)
    {
        return Grille.PRECENTOR.passes(server, player);
    }

    public static void reset()
    {
        TOLD.clear();
    }

    public static void tickServer(MinecraftServer server)
    {
        int tick = server.getTickCount();
        if (tick % LIFT_TICKS != 0)
            return;
        var level = VoidShores.level(server);
        if (level == null)
            return;
        for (var grille : Grille.values())
            tick(server, level, grille, tick);
    }

    private static void tick(MinecraftServer server, ServerLevel level, Grille grille, int tick)
    {
        var cells = ShoresPlan.of(level.getSeed()).citadel(grille.dominion).grille();
        if (cells.isEmpty() || !loaded(level, cells))
            return;

        int[] bottom = cells.getFirst();
        double middleX = (cells.stream().mapToInt(cell -> cell[0]).min().orElse(0) + cells.stream().mapToInt(cell -> cell[0]).max().orElse(0) + 1) / 2.0;
        double middleZ = bottom[2] + 0.5;
        boolean lift = false;
        for (var player : level.players())
        {
            if (player.isSpectator() || Math.abs(player.getY() - bottom[1]) > NEAR_HIGH)
                continue;
            double across = Math.hypot(player.getX() - middleX, player.getZ() - middleZ);
            if (across > NEAR)
                continue;
            if (grille.passes(server, player.getUUID()))
                lift = true;
            else if (across <= TELL_NEAR && barred(level, cells))
                tell(player, grille, level.getGameTime());
        }
        if (lift)
            liftCourse(level, cells);
        else if (tick / LIFT_TICKS % LOWER_EVERY == 0)
            lowerCourse(level, cells);
    }

    private static boolean loaded(ServerLevel level, List<int[]> cells)
    {
        for (int[] cell : cells)
        {
            if (!level.isLoaded(pos(cell)))
                return false;
        }
        return true;
    }

    /** Whether bars still stand low enough in the passage to keep someone out. */
    private static boolean barred(ServerLevel level, List<int[]> cells)
    {
        int floor = cells.getFirst()[1];
        for (int[] cell : cells)
        {
            if (cell[1] < floor + PASSAGE_COURSES && level.getBlockState(pos(cell)).is(ShoresContent.PRECENTOR_GRILLE))
                return true;
        }
        return false;
    }

    private static void tell(ServerPlayer player, Grille grille, long now)
    {
        var last = TOLD.get(player.getUUID());
        if (last != null && now - last < TELL_EVERY && now >= last)
            return;
        TOLD.put(player.getUUID(), now);
        player.sendOverlayMessage(Component.translatable(grille.shut));
    }

    /** Lifts the lowest course of the grille still down, sounding as it starts from the floor. */
    private static void liftCourse(ServerLevel level, List<int[]> cells)
    {
        int lowest = Integer.MAX_VALUE;
        for (int[] cell : cells)
        {
            if (level.getBlockState(pos(cell)).is(ShoresContent.PRECENTOR_GRILLE))
                lowest = Math.min(lowest, cell[1]);
        }
        if (lowest == Integer.MAX_VALUE)
            return;
        for (int[] cell : cells)
        {
            var pos = pos(cell);
            if (cell[1] != lowest || !level.getBlockState(pos).is(ShoresContent.PRECENTOR_GRILLE))
                continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            grit(level, pos);
        }
        if (lowest == cells.getFirst()[1])
            sound(level, cells, VoidHeartSounds.PRECENTOR_GRILLE_MOVE, 0.9F);
    }

    /** Lets the highest course of the grille not yet down come down, unless someone stands or a block is wedged where it would come; sounding as it starts and shuts. */
    private static void lowerCourse(ServerLevel level, List<int[]> cells)
    {
        int top = cells.getLast()[1];
        int highest = Integer.MIN_VALUE;
        for (int[] cell : cells)
        {
            if (!level.getBlockState(pos(cell)).is(ShoresContent.PRECENTOR_GRILLE))
                highest = Math.max(highest, cell[1]);
        }
        if (highest == Integer.MIN_VALUE)
            return;
        for (int[] cell : cells)
        {
            if (cell[1] == highest && (wedged(level.getBlockState(pos(cell)))
                                       || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos(cell)), LivingEntity::isAlive).isEmpty()))
                return;
        }
        var grille = ShoresContent.PRECENTOR_GRILLE.defaultBlockState();
        for (int[] cell : cells)
        {
            var pos = pos(cell);
            if (cell[1] != highest || level.getBlockState(pos).is(ShoresContent.PRECENTOR_GRILLE))
                continue;
            if (!level.getBlockState(pos).isAir())
                level.destroyBlock(pos, true);
            level.setBlock(pos, grille, Block.UPDATE_ALL);
            grit(level, pos);
        }
        if (highest == top)
            sound(level, cells, VoidHeartSounds.PRECENTOR_GRILLE_MOVE, 0.8F);
        if (highest == cells.getFirst()[1])
            sound(level, cells, VoidHeartSounds.PRECENTOR_GRILLE_SHUT, 1);
    }

    static boolean wedged(BlockState state)
    {
        return !state.isAir() && !state.is(ShoresContent.PRECENTOR_GRILLE) && state.getPistonPushReaction() != PushReaction.POPPED;
    }

    private static void grit(ServerLevel level, BlockPos pos)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ShoresContent.PRECENTOR_GRILLE.defaultBlockState()), pos.getX() + 0.5,
                pos.getY() + 0.1, pos.getZ() + 0.5, GRIT, 0.35, 0.05, 0.1, 0);
    }

    private static void sound(ServerLevel level, List<int[]> cells, SoundEvent sound, float pitch)
    {
        int[] top = cells.getLast();
        level.playSound(null, top[0] + 0.5, cells.getFirst()[1] + 2, top[2] + 0.5, sound, SoundSource.BLOCKS, 2, pitch);
    }

    private static BlockPos pos(int[] cell)
    {
        return new BlockPos(cell[0], cell[1], cell[2]);
    }
}
