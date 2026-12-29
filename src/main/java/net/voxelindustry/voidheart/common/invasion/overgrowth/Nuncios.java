package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Prediction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Has a {@link Nuncio} walk out from behind a Monstrance that has come to the Choir, one at a time, and another a while after it falls. */
final class Nuncios
{
    private static final String COMES_KEY = "voidheart.overgrowth.nuncio.comes", FALLS_KEY = "voidheart.overgrowth.nuncio.falls";
    /** How far behind the flower it comes up and how far before it it goes to stand, in blocks, and how far up or down there may be ground. */
    static final double      BEHIND = 3.5, BEFORE = 4.5;
    private static final int RISES = 6;

    /** What one wears that stands for no overgrowth, for review. */
    static final List<String> KINDS = List.of("minecraft:cow", "minecraft:sheep", "minecraft:pig", "minecraft:chicken", "minecraft:fox", "minecraft:zombie", "minecraft:rabbit",
            "minecraft:wolf", "minecraft:spider", "minecraft:horse", "minecraft:creeper", "minecraft:goat");

    private Nuncios()
    {
    }

    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (overgrowth.nuncio != null)
        {
            if (!overgrowth.nuncio.isRemoved())
            {
                // One that falls leaves the next whole
                if (overgrowth.nuncio.isAlive())
                    overgrowth.nuncioHealth = overgrowth.nuncio.getHealth() / overgrowth.nuncio.getMaxHealth();
                return;
            }
            overgrowth.nuncio = null;
        }
        if (overgrowth.tally.stage().ordinal() < OvergrowthStage.CHOIR.ordinal())
            return;
        long now = level.getGameTime();
        if (overgrowth.nuncioAt == 0)
        {
            overgrowth.nuncioAt = now + NuncioRules.FIRST;
            OvergrowthState.get(level).setDirty();
        }
        if (now >= overgrowth.nuncioAt)
            come(level, overgrowth);
    }

    static Nuncio come(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (overgrowth.nuncio != null)
            overgrowth.nuncio.discard();
        var flower = overgrowth.standing;
        float yaw = flower == null ? 0 : flower.getYRot();
        var nuncio = Nuncio.stand(level, overgrowth.spot, place(level, overgrowth.spot, yaw, -BEHIND), yaw, kinds(overgrowth), NuncioRules.STARTS, true);
        nuncio.setHealth(Math.max(1, nuncio.getMaxHealth() * overgrowth.nuncioHealth));
        overgrowth.nuncio = nuncio;
        Monstrances.sound(level, nuncio.position(), VoidHeartSounds.NUNCIO_COMES, 1);
        Monstrances.tell(level, overgrowth.spot, COMES_KEY);
        return nuncio;
    }

    /** On the ground so far before the flower, or behind it. */
    static Vec3 place(ServerLevel level, BlockPos spot, float yaw, double before)
    {
        var at = Vec3.atBottomCenterOf(spot).add(Vec3.directionFromRotation(0, yaw).scale(before));
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at).getX(), BlockPos.containing(at).getZ());
        if (Math.abs(y - spot.getY()) <= RISES)
            return at.with(Direction.Axis.Y, y);
        // Under a roof or in a hillside: the floor nearest the flower's own with room to stand on, or failing one the flower's foot
        for (int off = 0; off <= RISES; off++)
            for (int side : off == 0 ? new int[] { 0 } : new int[] { off, -off })
            {
                var stands = at.with(Direction.Axis.Y, spot.getY() + side);
                var under = BlockPos.containing(stands).below();
                if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP) && level.noCollision(VoidHeartEntities.NUNCIO.getDimensions().makeBoundingBox(stands)))
                    return stands;
            }
        return Vec3.atBottomCenterOf(spot);
    }

    /** The kinds its overgrowth has taken, as the flower wears them. */
    static List<String> kinds(OvergrowthState.Overgrowth overgrowth)
    {
        var kinds = new ArrayList<String>();
        for (var kind : overgrowth.tally.taken())
            if (!kind.plant())
                kinds.add(kind.id());
        return kinds.isEmpty() ? KINDS : kinds;
    }

    static OvergrowthState.@Nullable Overgrowth of(ServerLevel level, Nuncio nuncio)
    {
        return OvergrowthState.get(level).founded(nuncio.home());
    }

    /** Slain: whoever had a hand in it is left a seed, and the next is a while off. */
    static void felled(ServerLevel level, Nuncio nuncio)
    {
        var overgrowth = of(level, nuncio);
        if (overgrowth != null)
        {
            overgrowth.nuncioAt = level.getGameTime() + NuncioRules.BACK;
            overgrowth.nuncioHealth = 1;
            OvergrowthState.get(level).setDirty();
            Monstrances.tell(level, overgrowth.spot, FALLS_KEY);
        }
        var strains = overgrowth == null ? List.of(OvergrowthCommands.stalk(net.voxelindustry.voidheart.common.content.glebe.Allele.INERT)) : overgrowth.strains;
        for (var by : nuncio.fightParty().participants())
        {
            Player player = level.getServer().getPlayerList().getPlayer(by);
            if (player != null)
                player.getInventory().placeItemBackInInventory(ScionItem.of(BudSeed.of(0, strains,
                        new SplittableRandom(level.getGameTime() ^ by.getLeastSignificantBits()))), Prediction.SERVER_ONLY);
        }
    }
}
