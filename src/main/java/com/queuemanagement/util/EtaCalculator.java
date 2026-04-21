package com.queuemanagement.util;

import org.springframework.stereotype.Component;

@Component
public class EtaCalculator {

    /**
     * Core formula from the spec:
     *   waitMinutes = (position - 1) × avgServiceTimeMinutes
     *
     * Position is 1-based:
     *   position 1 = you are next         → 0 minutes wait
     *   position 2 = one person ahead     → 1 × avgServiceTime
     *   position 3 = two people ahead     → 2 × avgServiceTime
     *
     * @param position            1-based position in the WAITING list
     * @param avgServiceTimeMinutes  average time per customer for this queue
     */
    public int calculate(long position, int avgServiceTimeMinutes) {
        if (position <= 1) return 0;
        return (int) (position - 1) * avgServiceTimeMinutes;
    }

    /**
     * Convenience overload — calculates from tokensAhead count directly.
     * tokensAhead = position - 1, so: waitMinutes = tokensAhead × avgServiceTime
     */
    public int calculateFromAhead(long tokensAhead, int avgServiceTimeMinutes) {
        if (tokensAhead <= 0) return 0;
        return (int) tokensAhead * avgServiceTimeMinutes;
    }
}