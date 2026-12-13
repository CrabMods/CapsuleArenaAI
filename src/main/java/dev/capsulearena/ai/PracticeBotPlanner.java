package dev.capsulearena.ai;
import dev.capsulearena.api.PilotInput;

import dev.capsulearena.battle.*;

import java.util.List;

/** Explicit MC practice policy, not recovered native NPC AI. Selects INPUTS,
 * never HP, cooldown, ammunition or direct damage. Actual source FSMs own those. */
public final class PracticeBotPlanner {
    public record Weapon(int slot, boolean closeContact, double range, boolean ready) {
        public Weapon {
            if (slot < 0 || slot > 3 || !Double.isFinite(range) || range <= 0)
                throw new IllegalArgumentException("live weapon carrier");
        }
    }
    public static PilotInput choose(double distance, boolean lineOfSight, int currentSlot, List<Weapon> weapons) {
        if (!Double.isFinite(distance) || distance < 0 || weapons == null)
            throw new IllegalArgumentException("practice geometry");
        Weapon chosen = null;
        for (var w : weapons) if (w.ready() && w.closeContact() && distance <= w.range()) { chosen=w; break; }
        if (chosen == null) for (var w : weapons)
            if (w.ready() && !w.closeContact() && w.slot()==currentSlot) { chosen=w; break; }
        if (chosen == null) for (var w : weapons)
            if (w.ready() && !w.closeContact() && (chosen==null || w.range()>chosen.range())) chosen=w;
        if (chosen == null) for (var w : weapons)
            if (w.ready() && (chosen==null || w.range()>chosen.range())) chosen=w;
        if (chosen == null) return PilotInput.NEUTRAL; // source reload runs naturally while waiting
        boolean inRange=distance<=chosen.range();
        // No guessed source speed: policy produces commands; per-form MovementFSM integrates them.
        float forward=distance>chosen.range()*.7 || !lineOfSight ? 1 : 0;
        return new PilotInput(chosen.slot(),forward,forward>0 && distance>chosen.range()*1.5,
                inRange && lineOfSight);
    }
    private PracticeBotPlanner() {}
}
