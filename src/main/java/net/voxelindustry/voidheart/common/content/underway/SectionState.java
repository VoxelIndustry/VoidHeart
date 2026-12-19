package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a section of a fort has been through: the cell in its cabinet, how much of its security an alarm or power has woken, and which of its units are wrecks.
 * <p>
 * Waking only ever grows. A unit that woke stays awake when the power goes, so powering a section is a commitment.
 */
public final class SectionState
{
    /** How much of a section's security is awake. */
    public enum Wake
    {
        /** Only its eyes watch. */
        NONE,
        /** An alarm woke what runs on the emergency circuit. */
        POST,
        /** Power woke everything. */
        ALL;

        private static final Wake[] VALUES = values();

        public static Wake of(int ordinal)
        {
            return VALUES[Math.clamp(ordinal, 0, VALUES.length - 1)];
        }
    }

    private boolean cell;
    private long charge;
    // The habit of the cell in the cabinet, handed back with it
    private CrystalHabit cellHabit = CrystalHabit.NONE;
    private Wake wake = Wake.NONE;
    private int alarm;
    // How long a blown fuse keeps its board dead
    private int blown;
    private final Set<Integer> destroyed = new TreeSet<>();
    // The wrecks already stripped for their rubrum, once the section was secured
    private final Set<Integer> stripped = new TreeSet<>();
    private UnderwayParty party = UnderwayParty.NONE;

    public SectionState()
    {
    }

    public SectionState(boolean cell, long charge, Wake wake, int alarm, Collection<Integer> destroyed)
    {
        this(cell, charge, CrystalHabit.NONE, wake, alarm, destroyed);
    }

    public SectionState(boolean cell, long charge, CrystalHabit cellHabit, Wake wake, int alarm, Collection<Integer> destroyed)
    {
        this(cell, charge, cellHabit, wake, alarm, destroyed, List.of());
    }

    public SectionState(boolean cell, long charge, CrystalHabit cellHabit, Wake wake, int alarm, Collection<Integer> destroyed, Collection<Integer> stripped)
    {
        this(cell, charge, cellHabit, wake, alarm, destroyed, stripped, UnderwayParty.NONE);
    }

    public SectionState(boolean cell, long charge, CrystalHabit cellHabit, Wake wake, int alarm, Collection<Integer> destroyed, Collection<Integer> stripped,
                        UnderwayParty party)
    {
        this.party = party;
        this.cell = cell;
        this.charge = cell ? Math.max(0, charge) : 0;
        this.cellHabit = cell ? cellHabit : CrystalHabit.NONE;
        this.wake = wake;
        this.alarm = Math.max(0, alarm);
        this.destroyed.addAll(destroyed);
        // Only a wreck can have been stripped
        for (var unit : stripped)
        {
            if (this.destroyed.contains(unit))
                this.stripped.add(unit);
        }
    }

    public boolean hasCell()
    {
        return cell;
    }

    public long charge()
    {
        return charge;
    }

    public CrystalHabit cellHabit()
    {
        return cellHabit;
    }

    public Wake wake()
    {
        return wake;
    }

    public int alarm()
    {
        return alarm;
    }

    public List<Integer> destroyed()
    {
        return List.copyOf(destroyed);
    }

    /** @return whether a cell with charge left powers it, its fuse whole */
    public boolean isLive()
    {
        return cell && charge > 0 && blown == 0;
    }

    /** @return whether a blown fuse holds its board dead */
    public boolean isBlown()
    {
        return blown > 0;
    }

    public int blown()
    {
        return blown;
    }

    /**
     * Blows its board out for a while: the alarm and lockdown drop and nothing it powers runs, the cell left as it was. What woke stays awake.
     *
     * @return whether it blew, which a board already blown doesn't
     */
    public boolean blow(int ticks)
    {
        if (blown > 0 || ticks <= 0)
            return false;
        blown = ticks;
        alarm = 0;
        return true;
    }

    /** @return whether the board just came back */
    public boolean tickBlown()
    {
        if (blown == 0)
            return false;
        return --blown == 0;
    }

    /** Sets a cell in its cabinet. With any charge in it the whole section wakes, for good. */
    public void insert(long cellCharge)
    {
        insert(cellCharge, CrystalHabit.NONE);
    }

    public void insert(long cellCharge, CrystalHabit habit)
    {
        cell = true;
        charge = Math.max(0, cellCharge);
        cellHabit = habit;
        // A cell set in while the board is blown still wakes everything, but a dead board sounds nothing
        if (charge > 0)
        {
            wake = Wake.ALL;
            if (blown == 0)
                alarm = SecurityBalance.ALARM_TICKS;
        }
    }

    /** @return the charge left in the cell taken out of its cabinet */
    public long remove()
    {
        long left = charge;
        cell = false;
        charge = 0;
        cellHabit = CrystalHabit.NONE;
        return left;
    }

    /** @return whether the cell just ran dry */
    public boolean drain()
    {
        if (!isLive())
            return false;
        charge = Math.max(0, charge - SecurityBalance.DRAIN_PER_TICK);
        return charge == 0;
    }

    /**
     * Burns more of its cell at once, as a Stoker does while it fights.
     *
     * @return whether the cell just ran dry
     */
    public boolean burn(long amount)
    {
        if (!isLive() || amount <= 0)
            return false;
        charge = Math.max(0, charge - amount);
        return charge == 0;
    }

    /** Sounds the alarm: without power it wakes the emergency circuit, and it never puts anything back to sleep. A blown board sounds nothing. */
    public void raiseAlarm()
    {
        if (blown > 0)
            return;
        alarm = SecurityBalance.ALARM_TICKS;
        if (wake == Wake.NONE)
            wake = Wake.POST;
    }

    public void tick()
    {
        if (alarm > 0)
            alarm--;
    }

    public boolean isAlarmed()
    {
        return alarm > 0;
    }

    /** @return whether a unit is awake, given whether it runs on the emergency circuit */
    public boolean isAwake(boolean emergency)
    {
        return wake == Wake.ALL || wake == Wake.POST && emergency;
    }

    /** @return whether that unit was not a wreck already */
    public boolean destroy(int unit)
    {
        return destroyed.add(unit);
    }

    public List<Integer> stripped()
    {
        return List.copyOf(stripped);
    }

    /** @return whether that unit is a wreck not stripped yet, which it now is */
    public boolean strip(int unit)
    {
        return destroyed.contains(unit) && stripped.add(unit);
    }

    /** @return whether that unit was a wreck, which a fitter just rebuilt */
    public boolean restore(int unit)
    {
        stripped.remove(unit);
        return destroyed.remove(unit);
    }

    /** @return whether its armoured doors are held shut: it has power and its alarm sounds */
    public boolean isLockedDown()
    {
        return isLive() && isAlarmed();
    }

    public UnderwayParty party()
    {
        return party;
    }

    public void party(UnderwayParty party)
    {
        this.party = party;
    }

    /**
     * @return whether nothing of its security is left, given how many units it was built with: those, and every unit its party's waves stood up,
     * are wrecks, and no wave is still owed
     */
    public boolean isSecured(int unitCount)
    {
        return destroyed.size() >= unitCount + party.stood().size() && party.owed().isEmpty();
    }

    /**
     * Once everything that stood in the section is a wreck, what its waves still owed will never come: it was too late to stand with the rest.
     *
     * @return whether it withdrew anything
     */
    public boolean withdrawIfCleared(int unitCount)
    {
        if (party.owed().isEmpty() || destroyed.size() < unitCount + party.stood().size())
            return false;
        party = party.withdrawnAll();
        return true;
    }

    /** Stops the klaxon once nothing is left to sound it for. */
    public void standDown()
    {
        alarm = 0;
    }

    /** @return whether it holds nothing worth saving */
    public boolean isBlank()
    {
        return !cell && wake == Wake.NONE && alarm == 0 && blown == 0 && destroyed.isEmpty() && party.isBlank();
    }
}
