package dev.physicspro.physics;

import java.util.ArrayList;
import java.util.List;

/**
 * Verlet point-and-stick humanoid ragdoll (replaces the cannon-es rigid-body skeleton
 * from the Bedrock add-on with something much lighter that is easy to run on a server).
 * Coordinates are world coordinates in blocks; time is in seconds.
 */
public final class Ragdoll {
    public enum Bone { HEAD, NECK, PELVIS, SHOULDER_L, SHOULDER_R, ELBOW_L, ELBOW_R,
        HAND_L, HAND_R, KNEE_L, KNEE_R, FOOT_L, FOOT_R }

    public static final double GRAVITY = 32.0;      // blocks/s^2 (vanilla: 0.08 b/tick^2)
    public static final double RADIUS = 0.12;       // collision radius of each joint
    private static final int SUBSTEPS = 4;
    private static final double MAX_STEP = 0.4;        // max blocks a joint may move per substep
    private static final int ITERATIONS = 8;

    private final double[] px, py, pz, ox, oy, oz;   // current / previous positions
    private final List<double[]> sticks = new ArrayList<>(); // {a, b, restLength}
    private final int n = Bone.values().length;
    private double impactSpeed;
    private int restTicks;
    private boolean inLiquidFlag;

    /** Builds a standing ragdoll with feet at (x, y, z) facing yaw (degrees, MC convention). */
    public Ragdoll(double x, double y, double z, double yawDeg) {
        px = new double[n]; py = new double[n]; pz = new double[n];
        ox = new double[n]; oy = new double[n]; oz = new double[n];
        double yaw = Math.toRadians(yawDeg);
        double rx = Math.cos(yaw), rz = Math.sin(yaw); // "right" vector on the XZ plane
        set(Bone.HEAD, x, y + 1.62, z, rx, rz, 0);
        set(Bone.NECK, x, y + 1.45, z, rx, rz, 0);
        set(Bone.PELVIS, x, y + 0.90, z, rx, rz, 0);
        set(Bone.SHOULDER_L, x, y + 1.40, z, rx, rz, -0.30);
        set(Bone.SHOULDER_R, x, y + 1.40, z, rx, rz, 0.30);
        set(Bone.ELBOW_L, x, y + 1.10, z, rx, rz, -0.34);
        set(Bone.ELBOW_R, x, y + 1.10, z, rx, rz, 0.34);
        set(Bone.HAND_L, x, y + 0.80, z, rx, rz, -0.34);
        set(Bone.HAND_R, x, y + 0.80, z, rx, rz, 0.34);
        set(Bone.KNEE_L, x, y + 0.45, z, rx, rz, -0.12);
        set(Bone.KNEE_R, x, y + 0.45, z, rx, rz, 0.12);
        set(Bone.FOOT_L, x, y + 0.12, z, rx, rz, -0.12);
        set(Bone.FOOT_R, x, y + 0.12, z, rx, rz, 0.12);
        stick(Bone.HEAD, Bone.NECK); stick(Bone.NECK, Bone.PELVIS);
        stick(Bone.NECK, Bone.SHOULDER_L); stick(Bone.NECK, Bone.SHOULDER_R);
        stick(Bone.SHOULDER_L, Bone.SHOULDER_R);
        stick(Bone.SHOULDER_L, Bone.PELVIS); stick(Bone.SHOULDER_R, Bone.PELVIS);
        stick(Bone.HEAD, Bone.PELVIS);
        stick(Bone.SHOULDER_L, Bone.ELBOW_L); stick(Bone.ELBOW_L, Bone.HAND_L);
        stick(Bone.SHOULDER_R, Bone.ELBOW_R); stick(Bone.ELBOW_R, Bone.HAND_R);
        stick(Bone.PELVIS, Bone.KNEE_L); stick(Bone.KNEE_L, Bone.FOOT_L);
        stick(Bone.PELVIS, Bone.KNEE_R); stick(Bone.KNEE_R, Bone.FOOT_R);
        stick(Bone.KNEE_L, Bone.KNEE_R);
    }

    private void set(Bone b, double x, double y, double z, double rx, double rz, double side) {
        int i = b.ordinal();
        px[i] = ox[i] = x + rx * side; py[i] = oy[i] = y; pz[i] = oz[i] = z + rz * side;
    }

    private void stick(Bone a, Bone b) {
        int i = a.ordinal(), j = b.ordinal();
        sticks.add(new double[]{i, j, Math.sqrt(sq(px[i] - px[j]) + sq(py[i] - py[j]) + sq(pz[i] - pz[j]))});
    }

    private static double sq(double v) { return v * v; }

    /** Adds the same velocity (blocks/second) to every joint. */
    public void addVelocity(double vx, double vy, double vz) {
        double dt = 1.0 / 20.0;
        for (int i = 0; i < n; i++) { ox[i] -= vx * dt; oy[i] -= vy * dt; oz[i] -= vz * dt; }
    }

    /** Applies an impulse to a single joint (e.g. a hit on the head). */
    public void addVelocity(Bone b, double vx, double vy, double vz) {
        int i = b.ordinal(); double dt = 1.0 / 20.0;
        ox[i] -= vx * dt; oy[i] -= vy * dt; oz[i] -= vz * dt;
    }

    /** Advances one game tick (1/20 s). */
    public void tick(CollisionWorld world) {
        double dt = 1.0 / 20.0 / SUBSTEPS;
        impactSpeed = 0;
        double before = 0;
        for (int i = 0; i < n; i++) before += (py[i] - oy[i]);
        for (int s = 0; s < SUBSTEPS; s++) {
            integrate(dt);
            for (int it = 0; it < ITERATIONS; it++) {
                solveSticks();
                for (int i = 0; i < n; i++) collide(world, i, dt);
            }
        }
        // resting detection: total motion over the tick is tiny
        double move = 0;
        for (int i = 0; i < n; i++) move += Math.abs(px[i] - ox[i]) + Math.abs(py[i] - oy[i]) + Math.abs(pz[i] - oz[i]);
        restTicks = move < 0.004 * n ? restTicks + 1 : 0;
    }

    private void integrate(double dt) {
        double drag = inLiquidFlag ? 0.90 : 0.995;
        for (int i = 0; i < n; i++) {
            double vx = (px[i] - ox[i]) * drag, vy = (py[i] - oy[i]) * drag, vz = (pz[i] - oz[i]) * drag;
            double sp = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (sp > MAX_STEP) { double k = MAX_STEP / sp; vx *= k; vy *= k; vz *= k; } // anti-tunneling
            ox[i] = px[i]; oy[i] = py[i]; oz[i] = pz[i];
            px[i] += vx; py[i] += vy - GRAVITY * dt * dt; pz[i] += vz;
        }
    }

    private void solveSticks() {
        for (double[] s : sticks) {
            int a = (int) s[0], b = (int) s[1];
            double dx = px[b] - px[a], dy = py[b] - py[a], dz = pz[b] - pz[a];
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < 1e-9) continue;
            double k = (d - s[2]) / d * 0.5;
            px[a] += dx * k; py[a] += dy * k; pz[a] += dz * k;
            px[b] -= dx * k; py[b] -= dy * k; pz[b] -= dz * k;
        }
    }

    /** Pushes joint i out of any solid block by the shortest exit through an open face. */
    private void collide(CollisionWorld w, int i, double dt) {
        int bx = (int) Math.floor(px[i]), by, bz = (int) Math.floor(pz[i]);
        // lower the sample slightly so joints rest ON the floor instead of inside it
        double cy = py[i] - RADIUS;
        by = (int) Math.floor(cy);
        if (!w.isSolid(bx, by, bz)) return;
        double fx = px[i] - bx, fy = cy - by, fz = pz[i] - bz;
        double best = Double.MAX_VALUE; int face = -1;
        double[] dist = {fx, 1 - fx, fy, 1 - fy, fz, 1 - fz};
        int[][] nb = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
        for (int f = 0; f < 6; f++) {
            if (w.isSolid(bx + nb[f][0], by + nb[f][1], bz + nb[f][2])) continue;
            if (dist[f] < best) { best = dist[f]; face = f; }
        }
        if (face < 0) { // buried with no open face: fall back to the last valid position
            px[i] = ox[i]; py[i] = oy[i]; pz[i] = oz[i];
            return;
        }
        double vx = px[i] - ox[i], vy = py[i] - oy[i], vz = pz[i] - oz[i];
        switch (face) {
            case 0 -> { px[i] -= best; ox[i] = px[i] + Math.abs(vx) * 0.2; }
            case 1 -> { px[i] += best; ox[i] = px[i] - Math.abs(vx) * 0.2; }
            case 4 -> { pz[i] -= best; oz[i] = pz[i] + Math.abs(vz) * 0.2; }
            case 5 -> { pz[i] += best; oz[i] = pz[i] - Math.abs(vz) * 0.2; }
            case 2 -> { py[i] -= best; oy[i] = py[i] + Math.abs(vy) * 0.2; }
            case 3 -> { // floor: restitution + friction
                impactSpeed = Math.max(impactSpeed, -vy / dt);
                py[i] += best;
                oy[i] = py[i] + Math.max(0, -vy) * 0.15;
                ox[i] = px[i] - (px[i] - ox[i]) * 0.75;
                oz[i] = pz[i] - (pz[i] - oz[i]) * 0.75;
            }
            default -> { }
        }
    }

    public void setInLiquid(boolean b) { inLiquidFlag = b; }
    public Vec3 get(Bone b) { int i = b.ordinal(); return new Vec3(px[i], py[i], pz[i]); }
    public Vec3 pelvis() { return get(Bone.PELVIS); }
    /** Fastest downward joint speed (blocks/s) that hit the floor during the last tick. */
    public double consumeImpactSpeed() { double v = impactSpeed; impactSpeed = 0; return v; }
    public boolean isResting() { return restTicks >= 10; }
    public int boneCount() { return n; }
}
