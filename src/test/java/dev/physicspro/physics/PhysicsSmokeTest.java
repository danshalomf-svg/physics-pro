package dev.physicspro.physics;

public class PhysicsSmokeTest {
    static void check(boolean ok, String msg) {
        System.out.println((ok ? "PASS " : "FAIL ") + msg);
        if (!ok) System.exit(1);
    }

    public static void main(String[] a) {
        // flat floor: everything at y <= 63 is solid
        CollisionWorld floor = (x, y, z) -> y <= 63;

        // ragdoll dropped from 10 blocks above the floor surface (y=64)
        Ragdoll r = new Ragdoll(0.5, 74, 0.5, 0);
        double maxImpact = 0; int ticks = 0;
        while (!r.isResting() && ticks < 400) {
            r.tick(floor);
            maxImpact = Math.max(maxImpact, r.consumeImpactSpeed());
            ticks++;
        }
        double lowest = Double.MAX_VALUE, highest = -Double.MAX_VALUE;
        for (Ragdoll.Bone b : Ragdoll.Bone.values()) {
            double y = r.get(b).y();
            lowest = Math.min(lowest, y); highest = Math.max(highest, y);
        }
        System.out.printf("ragdoll settled in %d ticks, impact %.1f b/s, y-range %.2f..%.2f%n", ticks, maxImpact, lowest, highest);
        check(ticks < 400, "ragdoll comes to rest");
        check(lowest > 63.9, "no joint falls through the floor");
        check(maxImpact > 15, "impact speed reported (~sqrt(2*32*10)=25 b/s expected)");
        check(highest - lowest < 2.0, "skeleton stayed connected (no explosion)");

        // ragdoll in a 1-wide wall corridor should not tunnel out
        CollisionWorld box = (x, y, z) -> y <= 63 || x < -2 || x > 2 || z < -2 || z > 2;
        Ragdoll r2 = new Ragdoll(0.5, 66, 0.5, 45);
        r2.addVelocity(30, 5, 30);
        for (int i = 0; i < 200; i++) r2.tick(box);
        Vec3 p = r2.pelvis();
        check(Math.abs(p.x()) < 3 && Math.abs(p.z()) < 3, "ragdoll stays inside walls");

        // tumbling item
        TumbleBody t = new TumbleBody(0.5, 66, 0.5, 2, 3, 0, 0, 8, 5);
        int n = 0;
        while (!t.isResting() && n < 300) { t.tick(floor); n++; }
        System.out.printf("item rested after %d ticks at y=%.3f pitch=%.3f%n", n, t.y, t.pitch);
        check(n < 300, "item comes to rest");
        check(Math.abs(t.y - 64.125) < 0.02, "item rests on the floor surface");
        double k = t.pitch / (Math.PI / 2);
        check(Math.abs(k - Math.round(k)) < 0.05, "item settles flat (multiple of 90 degrees)");
        System.out.println("ALL OK");
    }
}
