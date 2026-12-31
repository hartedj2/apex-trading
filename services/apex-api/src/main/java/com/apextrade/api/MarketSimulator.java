package com.apextrade.api;

import com.apextrade.domain.MarketSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Seeded random-walk market. Deterministic for a given seed, so API tests and demos are reproducible. */
final class MarketSimulator {

    record Spec(String sym, String name, long bidE4, long askE4, long openE4, long adv, long tickE4, int decimals) {}

    static final List<Spec> SPECS = List.of(
            new Spec("AAPL", "Apple Inc.", 2_284_400, 2_284_600, 2_256_500, 50_000_000L, 200, 2),
            new Spec("MSFT", "Microsoft Corp.", 4_321_000, 4_321_800, 4_284_600, 22_000_000L, 800, 2),
            new Spec("NVDA", "NVIDIA Corp.", 1_389_000, 1_389_400, 1_394_800, 190_000_000L, 400, 2),
            new Spec("SPY", "SPDR S&P 500 ETF", 5_982_000, 5_982_200, 5_963_500, 70_000_000L, 200, 2),
            new Spec("JPM", "JPMorgan Chase", 2_445_000, 2_445_500, 2_428_700, 9_000_000L, 500, 2),
            new Spec("EURUSD", "Euro / US Dollar", 10_842, 10_843, 10_829, 5_000_000_000L, 1, 4));

    private final Random rng;
    private final double[] midE4;

    MarketSimulator(long seed) {
        this.rng = new Random(seed);
        this.midE4 = new double[SPECS.size()];
        for (int i = 0; i < SPECS.size(); i++) {
            midE4[i] = (SPECS.get(i).bidE4() + SPECS.get(i).askE4()) / 2.0;
        }
    }

    /** Initial snapshots, before any tick. */
    List<MarketSnapshot> initial() {
        List<MarketSnapshot> out = new ArrayList<>();
        for (Spec s : SPECS) {
            out.add(new MarketSnapshot(
                    s.sym(), s.bidE4(), s.askE4(), (s.bidE4() + s.askE4()) / 2, s.adv(), false));
        }
        return out;
    }

    /** Advances every symbol one random-walk step and returns the new snapshots. */
    List<MarketSnapshot> step() {
        List<MarketSnapshot> out = new ArrayList<>();
        for (int i = 0; i < SPECS.size(); i++) {
            Spec s = SPECS.get(i);
            midE4[i] *= 1 + rng.nextGaussian() * 0.0003;
            long bid = Math.round(midE4[i] - s.tickE4() / 2.0);
            long ask = bid + s.tickE4();
            out.add(new MarketSnapshot(s.sym(), bid, ask, Math.round(midE4[i]), s.adv(), false));
        }
        return out;
    }
}
