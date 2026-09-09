package com.xx.blbl.rayneo;

public final class ModeConfirmGateTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError("mode confirmation intent"); }
    public static void main(String[] args) {
        ModeConfirmGate g = new ModeConfirmGate();
        check(g.unchanged());
        g.move(2, -2); check(g.unchanged());
        g.move(-2, 2); check(g.unchanged());
        g.move(0, -20); check(!g.unchanged());
        g.move(0, 20); check(!g.unchanged());
        g.reset(); check(g.unchanged());
        g.move(20, 0); check(!g.unchanged());
        g.reset(); g.markMoved(); check(!g.unchanged());
        System.out.println("PASS: stationary entry, tap jitter, deliberate selection and reentry");
    }
}
