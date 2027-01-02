package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Where a body and its carriage hang between two beats, both looking north, in blocks from the corner of the drum's tile, and how far its hooks let it down. */
record Hanging(Matrix4f carriage, Matrix4f body, float lowered)
{
    /** How far to each side the chain is looked at to tell which way a carriage lies, so that it turns a corner bit by bit. */
    private static final float ASTRIDE = 0.34F;
    private static final float HELD = 0.2F;

    static Hanging of(LinePath path, BlockPos drum, HungBody body, HungShape shape, float lowered, float since, float age, float stirring)
    {
        int at = path.place(body.at()), from = path.place(body.from());
        float place = body.moved() && from >= 0 ? Mth.lerp(Beat.pulled(since), from, at) : at;
        var ahead = on(path, drum, place + ASTRIDE);
        var behind = on(path, drum, place - ASTRIDE);
        float held = body.worked() > 1 ? HELD : body.worked() == 1 ? Mth.lerp(Beat.pulled(since), 1, HELD) : 1;
        var carriage = new Matrix4f().translate(on(path, drum, place)).rotateY((float) Math.atan2(behind.x - ahead.x, behind.z - ahead.z))
                .rotateX(body.moved() ? -Beat.swing(body.number(), since) : 0).rotateZ(Beat.settle(body.number(), age) * held * stirring);
        var hung = new Matrix4f(carriage).translate(0, shape.feet() - StationGeometry.CHAIN - lowered, 0);
        // An upright body hangs by both shoulders, so it goes sideways
        return new Hanging(carriage, shape.upright() ? hung.rotateY(-Mth.HALF_PI) : hung, lowered);
    }

    static Vector3f on(LinePath path, BlockPos drum, float place)
    {
        var cells = path.cells();
        float along = Math.clamp(place, 0, cells.size() - 1);
        int cell = Math.min(Mth.floor(along), Math.max(0, cells.size() - 2));
        var from = cells.get(cell);
        var to = cells.get(Math.min(cell + 1, cells.size() - 1));
        float share = along - cell;
        return new Vector3f(Mth.lerp(share, from.getX(), to.getX()) - drum.getX() + 0.5F,
                Mth.lerp(share, from.getY(), to.getY()) - drum.getY() - StationGeometry.RAIL_ROW + StationGeometry.CHAIN,
                Mth.lerp(share, from.getZ(), to.getZ()) - drum.getZ() + 0.5F);
    }
}
