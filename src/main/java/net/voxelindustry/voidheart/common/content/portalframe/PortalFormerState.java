package net.voxelindustry.voidheart.common.content.portalframe;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.MathUtil;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumSet;
import java.util.Set;

@Getter
@ToString
@EqualsAndHashCode
@NoArgsConstructor
public class PortalFormerState
{
    private BlockPos  from   = BlockPos.ZERO;
    private BlockPos  to     = BlockPos.ZERO;
    private Direction facing = Direction.UP;

    private Vector3fc center = new Vector3f(0);

    public PortalFormerState(BlockPos from, BlockPos to, Direction facing)
    {
        this.from = from;
        this.to = to;
        this.facing = facing;
    }

    public void save(ValueOutput output)
    {
        output.putLong("fromPos", from.asLong());
        output.putLong("toPos", to.asLong());
        output.putInt("facing", facing.get3DDataValue());
    }

    public void load(ValueInput input)
    {
        from = BlockPos.of(input.getLongOr("fromPos", 0L));
        to = BlockPos.of(input.getLongOr("toPos", 0L));
        facing = Direction.from3DDataValue(input.getIntOr("facing", Direction.UP.get3DDataValue()));
    }

    public boolean areShapeIncompatible(PortalFormerState otherState)
    {
        if (otherState == null)
            return true;

        Direction facing = getFacing();

        if (facing.getAxis().isHorizontal() != otherState.getFacing().getAxis().isHorizontal())
            return true;

        if (facing.getAxis().isVertical() && facing == otherState.getFacing())
            return true;

        if (facing.getAxis().isHorizontal())
            return getWidth() != otherState.getWidth()
                    || getHeight() != otherState.getHeight()
                    || facing.getAxis().isHorizontal() != otherState.getFacing().getAxis().isHorizontal();
        else
        {
            if (getWidth() != otherState.getWidth() && getWidth() == otherState.getHeight())
                return getHeight() != otherState.getWidth();
            if (getHeight() != otherState.getHeight() && getHeight() == otherState.getWidth())
                return getWidth() != otherState.getHeight();
            return getWidth() != otherState.getWidth() || getHeight() != otherState.getHeight();
        }
    }

    public int getWidth()
    {
        switch (getFacing().getAxis())
        {
            case Z:
            case Y:
                return getTo().getX() - getFrom().getX();
            case X:
            default:
                return getTo().getZ() - getFrom().getZ();
        }
    }

    public int getHeight()
    {
        switch (getFacing().getAxis())
        {
            case X:
            case Z:
                return getTo().getY() - getFrom().getY();
            case Y:
            default:
                return getTo().getZ() - getFrom().getZ();
        }
    }

    public Vector3fc getCenter()
    {
        if (center.equals(MathUtil.ZERO))
            center = new Vector3f(
                    (getTo().getX() - getFrom().getX()) / 2F + getFrom().getX(),
                    (getTo().getY() - getFrom().getY()) / 2F + getFrom().getY(),
                    (getTo().getZ() - getFrom().getZ()) / 2F + getFrom().getZ()
            );
        return center;
    }

    public static PortalFormerState of(BlockPos from, BlockPos to, Direction facing)
    {
        return new PortalFormerState(from, to, facing);
    }

    public boolean isCorner(BlockPos pos)
    {
        if (pos.equals(from) || pos.equals(to))
            return true;

        if (facing.getAxis() == Axis.X)
        {
            return pos.getZ() == from.getZ() && pos.getY() == to.getY() ||
                    pos.getZ() == to.getZ() && pos.getY() == from.getY();
        }
        if (facing.getAxis() == Axis.Z)
        {
            return pos.getX() == from.getX() && pos.getY() == to.getY() ||
                    pos.getX() == to.getX() && pos.getY() == from.getY();
        }
        return pos.getZ() == from.getZ() && pos.getX() == to.getX() ||
                pos.getZ() == to.getZ() && pos.getX() == from.getX();
    }

    /**
     * The sides of a frame block that face the portal's interior, none for a corner.
     */
    public Set<Direction> interiorSides(BlockPos pos)
    {
        var sides = EnumSet.noneOf(Direction.class);
        if (isCorner(pos))
            return sides;

        if (!facing.getAxis().isVertical())
        {
            if (from.getY() == pos.getY())
                sides.add(Direction.UP);
            if (to.getY() == pos.getY())
                sides.add(Direction.DOWN);

            if (facing.getAxis() == Axis.Z)
            {
                if (from.getX() == pos.getX())
                    sides.add(Direction.EAST);
                if (to.getX() == pos.getX())
                    sides.add(Direction.WEST);
            }
            else
            {
                if (to.getZ() == pos.getZ())
                    sides.add(Direction.NORTH);
                if (from.getZ() == pos.getZ())
                    sides.add(Direction.SOUTH);
            }
        }
        else
        {
            if (from.getX() == pos.getX())
                sides.add(Direction.EAST);
            if (to.getX() == pos.getX())
                sides.add(Direction.WEST);
            if (to.getZ() == pos.getZ())
                sides.add(Direction.NORTH);
            if (from.getZ() == pos.getZ())
                sides.add(Direction.SOUTH);
        }
        return sides;
    }

    /**
     * Where an entity coming through the portal lands: in front of its face, centred across it, standing on its lowest row of interior.
     *
     * @param facing    the side the portal opens onto
     * @param yCentered centre it on the interior's height instead
     */
    public Vec3 middle(Direction facing, boolean yCentered)
    {
        float y;
        if (facing.getAxis() != Axis.Y)
            y = 1;
        else if (facing == Direction.UP)
            y = 0;
        else
            y = -1;

        return new Vec3(
                (to.getX() - from.getX()) / 2F + facing.getStepX() + 0.5F + from.getX(),
                (yCentered ? (to.getY() - from.getY()) / 2F : y) + facing.getStepY() + (yCentered ? 0.5F : 0) + from.getY(),
                (to.getZ() - from.getZ()) / 2F + facing.getStepZ() + 0.5F + from.getZ());
    }
}
