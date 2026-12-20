package realm.kingdoms;

import java.util.List;

/** Rebuild this against the named baseline, not the latest development classes. */
public final class IdleEconomyProbe {
    public static void main(String[] args) {
        var geo = new Survey(42L, List.of(), List.of(new Survey.Hub(0, 0, 0, 287, 0)));
        for (boolean permit : new boolean[]{false, true}) {
            var sim = new Expanse();
            sim.permit(permit);
            var r = sim.realms[0];
            for (int i = 0; i < 10; i++) sim.advance(geo, town -> true, false);
            var totals = List.of(r.grain, r.wood, r.stone, r.treasury, r.men);
            System.out.printf("seed=42 permit=%s %s towns=%d harvested=%d delivered=%d%n",
                permit, totals, sim.towns.size(), r.harvest, r.received);
            var expected = permit ? List.of(112,106,65,46,14) : List.of(80,76,45,42,13);
            if (!totals.equals(expected) || !sim.towns.isEmpty() || r.harvest != 0 || r.received != 0)
                throw new AssertionError("Unexpected historical balance");
        }
    }
}
