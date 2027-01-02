package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The kiln a line ends in: both its doors shut while it fires, then the one the chain doesn't come in by lifts on a finished soldier, which it sends to a place
 * in the ranks before it. It keeps who stands in each, and starts on no body it would have no place for.
 */
public class KilnTile extends StationTile
{
    private static final int[]     STEPS  = { 0, 1, -1, -2 };
    private static final double    CREDITED = 24;
    /** How long a kiln still fires with no drum, long enough for one just loaded to find its line. */
    private static final int       GOES_OUT = 40;
    private static final Codec<Map<Integer, UUID>> RANKED = Codec.unboundedMap(Codec.STRING.xmap(Integer::valueOf, String::valueOf), UUIDUtil.CODEC);

    private final Map<Integer, UUID> ranks = new HashMap<>();
    private       @Nullable UUID     leaving;
    private       Direction          out   = Direction.EAST;
    private       boolean            firing, open;
    private       long               charge;
    /** For how long it has fired with no drum over it. */
    private       int                lost;
    /** On a client, the game times at which it was heard to start or stop firing and to open or shut. */
    private       long               firedAt = Long.MIN_VALUE / 2, openedAt = Long.MIN_VALUE / 2;

    public KilnTile(BlockPos pos, BlockState state)
    {
        super(FactoryContent.KILN_TILE, pos, state);
    }

    public boolean firing()
    {
        return firing;
    }

    /** Whether the door on the ranks' side is lifted for somebody to come out. */
    public boolean open()
    {
        return open;
    }

    public Direction out()
    {
        return out;
    }

    public long firedAt()
    {
        return firedAt;
    }

    public long openedAt()
    {
        return openedAt;
    }

    public Map<Integer, UUID> ranks()
    {
        return Map.copyOf(ranks);
    }

    // Working ---------------------------------------------------------------------------------------------------------

    /** Draws void energy as fast as the largest body its line makes would burn it, keeping a couple of beats' worth. */
    static void tick(Level level, BlockPos pos, BlockState state, KilnTile kiln)
    {
        if (!(level instanceof ServerLevel server))
            return;
        // Only its drum's beat puts it out, so one whose drum or rail was broken would fire for good
        kiln.lost = kiln.firing && kiln.drum() == null ? kiln.lost + 1 : 0;
        if (kiln.lost > GOES_OUT)
            kiln.fire(false, kiln.out);
        long lacking = Math.min(kiln.draw(), kiln.room() - kiln.charge);
        long drawn = lacking <= 0 ? 0 : VoidEnergy.draw(server, pos, lacking);
        if (drawn <= 0)
            return;
        kiln.charge += drawn;
        kiln.setChanged();
    }

    /** Void energy it draws a tick while it fills, none with nothing to make. */
    public int draw()
    {
        return Pace.draws(burns(), drum() != null && drum().bettered());
    }

    /** What the largest body its line makes burns a tick at a drum's plain pace. */
    private int burns()
    {
        return designs().stream().mapToInt(design -> LineBalance.energy(design.size())).max().orElse(0);
    }

    public long charge()
    {
        return charge;
    }

    public long room()
    {
        return beatOf(burns()) * LineBalance.KEPT_BEATS;
    }

    private static long beatOf(int draw)
    {
        return (long) draw * ScoreDrumTile.BEAT;
    }

    @Override
    public @Nullable Lack lack(ServerLevel level, HungBody body, Direction way)
    {
        if (body.worked() == 0 && !ready(level, body.design(), way))
            return Lack.RANKS;
        var lack = super.lack(level, body, way);
        return lack != null || charge >= beatOf(LineBalance.energy(body.design().size())) ? lack : Lack.ENERGY;
    }

    @Override
    void pay(HungBody body)
    {
        charge -= beatOf(LineBalance.energy(body.design().size()));
        super.pay(body);
    }

    /** Whether nobody is still on the way out of it. */
    boolean empty(ServerLevel level)
    {
        if (open && (leaving == null || level.getEntity(leaving) == null))
            shut();
        return !open;
    }

    /** Whether it can start on a body, having a place to send it to once it is done. */
    boolean ready(ServerLevel level, AbominationDesign design, Direction way)
    {
        return empty(level) && place(level, design, way) >= 0;
    }

    void fire(boolean fires, Direction way)
    {
        if (firing == fires && out == way)
            return;
        firing = fires;
        out = way;
        light();
        changed();
    }

    void release(ServerLevel level, HungBody body, Direction way)
    {
        var design = body.design();
        int place = place(level, design, way);
        var post = place < 0 ? null : post(level, Ranks.at(worldPosition, way, place), Abomination.dimensionsOf(design));
        var soldier = FactoryContent.SOLDIER.create(level, EntitySpawnReason.MOB_SUMMONED);
        firing = false;
        out = way;
        if (soldier != null)
        {
            // With nowhere left for it to go it stands where it comes out
            soldier.comeOut(design, body.arms(), worldPosition, way, post == null ? Vec3.atBottomCenterOf(worldPosition).add(way.getUnitVec3().scale(Ranks.DOORSTEP)) : post);
            level.addFreshEntity(soldier);
            leaving = soldier.getUUID();
            open = true;
            Milestone.CONQUEST_SOLDIER.reachNear(level, Vec3.atCenterOf(worldPosition), CREDITED);
            if (place >= 0)
                ranks.put(place, soldier.getUUID());
            level.playSound(null, worldPosition.above(), VoidHeartSounds.QUICKENING_KILN_LIFT, SoundSource.BLOCKS, 1, 1);
        }
        light();
        changed();
    }

    /** Lets its door down behind whoever came out. */
    public void shut()
    {
        if (!open)
            return;
        open = false;
        leaving = null;
        light();
        changed();
    }

    private void light()
    {
        if (level != null && getBlockState().getValue(StationBlock.LIT) != (firing || open))
            level.setBlock(worldPosition, getBlockState().setValue(StationBlock.LIT, firing || open), Block.UPDATE_ALL);
    }

    // Its ranks -------------------------------------------------------------------------------------------------------

    private int place(ServerLevel level, AbominationDesign design, Direction way)
    {
        ranks.entrySet().removeIf(ranked -> gone(level, Ranks.at(worldPosition, way, ranked.getKey()), ranked.getValue()));
        for (int place = 0; place < Ranks.PLACES; place++)
            if (!ranks.containsKey(place) && post(level, Ranks.at(worldPosition, way, place), Abomination.dimensionsOf(design)) != null)
                return place;
        return -1;
    }

    /** One not to be found where everything is loaded has fallen, one a squad called is its own; one whose place isn't loaded may only be waiting there. */
    private static boolean gone(ServerLevel level, Vec3 post, UUID soldier)
    {
        return level.getEntity(soldier) instanceof Soldier standing ? standing.enlisted() : level.isPositionEntityTicking(BlockPos.containing(post));
    }

    /** The designs of whoever stands before it, waiting to be called. */
    public List<AbominationDesign> waiting(ServerLevel level)
    {
        return ranks.values().stream().map(level::getEntity).filter(standing -> standing instanceof Soldier soldier && !soldier.enlisted())
                .map(standing -> ((Soldier) standing).design()).toList();
    }

    /** Has a soldier its squad let go stand before it again, if it has a place left. */
    public boolean takeBack(ServerLevel level, Soldier soldier)
    {
        int place = place(level, soldier.design(), out);
        if (place < 0)
            return false;
        soldier.dismiss(worldPosition, post(level, Ranks.at(worldPosition, out, place), Abomination.dimensionsOf(soldier.design())), out);
        ranks.put(place, soldier.getUUID());
        changed();
        return true;
    }

    /** Where somebody of that size stands in a place on the ground as it lies, or null where there is no room or no ground. */
    public static @Nullable Vec3 post(ServerLevel level, Vec3 place, EntityDimensions room)
    {
        for (int step : STEPS)
        {
            var at = place.add(0, step, 0);
            var under = BlockPos.containing(at).below();
            if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP) && level.noCollision(room.makeBoundingBox(at)))
                return at;
        }
        return null;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("ranks", RANKED, ranks);
        tag.storeNullable("leaving", UUIDUtil.CODEC, leaving);
        tag.store("out", Direction.CODEC, out);
        tag.putBoolean("firing", firing);
        tag.putBoolean("open", open);
        tag.putLong("charge", charge);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        ranks.clear();
        ranks.putAll(tag.read("ranks", RANKED).orElse(Map.of()));
        leaving = tag.read("leaving", UUIDUtil.CODEC).orElse(null);
        out = tag.read("out", Direction.CODEC).orElse(Direction.EAST);
        boolean fired = firing, opened = open;
        firing = tag.getBooleanOr("firing", false);
        open = tag.getBooleanOr("open", false);
        charge = tag.getLongOr("charge", 0);
        if (level != null && level.isClientSide())
        {
            firedAt = fired == firing ? firedAt : level.getGameTime();
            openedAt = opened == open ? openedAt : level.getGameTime();
        }
    }
}
