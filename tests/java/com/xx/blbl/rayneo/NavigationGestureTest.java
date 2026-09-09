package com.xx.blbl.rayneo;

public final class NavigationGestureTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError("navigation session boundary"); }
    public static void main(String[] args) {
        NavigationGesture n = new NavigationGesture();
        n.event(0,1,100,100); check(n.event(2,1,100,50) == 0); check(n.event(1,1,100,50) == 19);
        n.event(9,1,100,100); check(n.event(7,1,150,100) == 0); check(n.event(10,1,0,0) == 22);
        check(n.event(10,1,0,0) == 0);
        n.event(7,1,100,100); n.event(7,1,50,100); check(n.event(10,1,0,0) == 21);
        n.event(9,1,100,100); n.event(7,1,100,150); check(n.event(10,1,0,0) == 20);
        n.event(9,1,100,100); n.event(7,1,102,102); check(n.event(10,1,0,0) == 0);
        n.event(0,1,100,100); n.event(2,1,160,100); n.event(3,1,160,100); check(n.event(1,1,160,100) == 0);
        n.event(0,1,100,100); n.event(5,2,100,100); n.event(2,2,180,100); n.event(6,2,180,100); n.event(2,1,300,100); check(n.event(1,1,300,100) == 0);
        n.event(0,1,100,100); check(n.event(1,1,100,100) == 0);
        n.event(9,1,100,100); n.event(7,1,300,100); n.cancel(); check(n.event(10,1,300,100) == 0);
        n.event(0,1,100,100); n.event(2,1,108,100); check(n.event(1,1,150,100) == 22);
        System.out.println("PASS: 11 touch/hover navigation, cancellation and multi-finger scenarios");
    }
}
