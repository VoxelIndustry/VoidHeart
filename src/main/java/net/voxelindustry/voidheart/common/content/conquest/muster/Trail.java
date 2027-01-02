package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.muster.MarchWay.Point;

import java.util.ArrayList;
import java.util.List;

/**
 * The way a column is on: where its head came by, as far back as its last soldier can still be, where it is, and where it goes. Everybody walks where the head
 * walked, two abreast, or one behind the other wherever two have no room.
 */
public final class Trail
{
    /** About a walk, and how far somebody may fall behind before the head waits. */
    public static final double PACE = 0.11, STRAGGLES = 3;
    private static final double KEPT = 48;
    /** Over how many points on each side the files close or open. */
    private static final int CLOSES = 3;

    private static final Codec<Point> POINT = RecordCodecBuilder.create(instance -> instance.group(
            Vec3.CODEC.fieldOf("at").forGetter(Point::at),
            Codec.BOOL.optionalFieldOf("wide", true).forGetter(Point::wide)
    ).apply(instance, Point::new));

    /** Where the head came by is kept, but what lies ahead is looked for again. */
    public static final Codec<Trail> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            POINT.listOf().fieldOf("points").forGetter(trail -> trail.points.subList(0, trail.behind() + 1)),
            Codec.DOUBLE.fieldOf("head").forGetter(trail -> Math.min(trail.head, trail.behind() * MarchWay.STEP))
    ).apply(instance, Trail::new));

    /** @param yaw the way whoever stands there faces */
    public record Spot(Vec3 at, float yaw)
    {
    }

    private final List<Point> points;
    private       double      head;

    public Trail(List<Point> points, double head)
    {
        this.points = new ArrayList<>(points);
        this.head = Math.clamp(head, 0, Math.max(0, (points.size() - 1) * MarchWay.STEP));
    }

    private int behind()
    {
        return Math.min(points.size() - 1, Mth.floor(head / MarchWay.STEP + 1e-6));
    }

    public double left()
    {
        return (points.size() - 1) * MarchWay.STEP - head;
    }

    public Vec3 head()
    {
        return middle(head);
    }

    public List<Point> ahead(double far)
    {
        int from = behind() + 1;
        return List.copyOf(points.subList(Math.min(points.size(), from), Math.min(points.size(), from + Mth.ceil(far / MarchWay.STEP))));
    }

    public void lead(List<Point> way)
    {
        points.subList(behind() + 1, points.size()).clear();
        head = Math.min(head, behind() * MarchWay.STEP);
        way.stream().skip(1).forEach(points::add);
    }

    public void append(List<Point> way)
    {
        way.stream().skip(1).forEach(points::add);
    }

    public Vec3 end()
    {
        return points.getLast().at();
    }

    /** Steps the head on, and forgets what everybody has long passed. */
    public double step(double pace)
    {
        double went = Math.min(pace, left());
        head += went;
        int gone = Mth.floor((head - KEPT) / MarchWay.STEP);
        if (gone > 0)
        {
            points.subList(0, gone).clear();
            head -= gone * MarchWay.STEP;
        }
        return went;
    }

    /** Takes the head back some way, to stand there with nothing laid before it. */
    public double back(double far)
    {
        double went = Math.clamp(far, 0, head);
        head -= went;
        points.subList(Math.min(points.size(), behind() + 2), points.size()).clear();
        return went;
    }

    private Vec3 middle(double along)
    {
        double at = Math.clamp(along / MarchWay.STEP, 0, points.size() - 1);
        int from = Math.min(points.size() - 1, Mth.floor(at)), to = Math.min(points.size() - 1, from + 1);
        return points.get(from).at().lerp(points.get(to).at(), at - from);
    }

    /** The way the column goes at a point of it, level and one long. */
    public Vec3 way(double behind)
    {
        double along = head - behind;
        var way = middle(along + 1).subtract(middle(along - 1)).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : way.normalize();
    }

    /** How narrow it is at a point, from 0 with room for two to 1 without. */
    double narrow(double behind)
    {
        double at = (head - behind) / MarchWay.STEP;
        int middle = (int) Math.round(at), narrow = 0;
        for (int near = middle - CLOSES; near <= middle + CLOSES; near++)
            narrow += points.get(Math.clamp(near, 0, points.size() - 1)).wide() ? 0 : 1;
        return Math.min(1, narrow / (double) CLOSES);
    }

    public Spot spot(MusterRanks.Slot slot)
    {
        double narrow = narrow(slot.behind());
        double behind = slot.behind() + (slot.side() > 0 ? narrow * MusterRanks.GAP / 2 : 0);
        var way = way(behind);
        double aside = slot.side() * MarchWay.FILE * (1 - narrow);
        var at = middle(head - behind).add(-way.z * aside, 0, way.x * aside);
        return new Spot(at, (float) Math.toDegrees(Math.atan2(-way.x, way.z)));
    }
}
