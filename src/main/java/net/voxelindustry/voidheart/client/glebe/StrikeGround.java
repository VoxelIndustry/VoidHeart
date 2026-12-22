package net.voxelindustry.voidheart.client.glebe;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** What a glebe head's strike is drawn over: the level, or a research scene's blocks. */
interface StrikeGround
{
    BlockState block(BlockPos pos);

    int light(Vec3 at);

    /** The ground under a point no further down than a depth, or null when there is none. */
    @Nullable Vec3 under(Vec3 from, double depth);

    static StrikeGround of(ClientLevel level)
    {
        return new StrikeGround()
        {
            @Override
            public BlockState block(BlockPos pos)
            {
                return level.getBlockState(pos);
            }

            @Override
            public int light(Vec3 at)
            {
                return LightCoordsUtil.getLightCoords(level, BlockPos.containing(at));
            }

            @Override
            public @Nullable Vec3 under(Vec3 from, double depth)
            {
                var hit = level.clip(new ClipContext(from, from.add(0, -depth, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                        CollisionContext.empty()));
                return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
            }
        };
    }
}
