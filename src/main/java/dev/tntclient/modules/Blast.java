package dev.tntclient.modules;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;

/** Category 2: Blast Physics (modules 11-20). */
public final class Blast {
    private Blast() {}

    // 11
    public static class TNTFuseTimer extends Module {
        public TNTFuseTimer() { super("TNT Fuse Timer", "Color-coded countdown above primed TNT (4.00s -> 0.00s)", Category.BLAST); }
        @Override public void hud(DrawContext c, float dt) {
            if (ModuleManager.on(MultiTNTStacker.class)) return;
            for (TntEntity t : BlastMath.tnt) {
                double left = Math.max(0, t.getFuse() - dt);
                int col = left > 40 ? 0xFF55FF77 : left > 20 ? 0xFFFFD040 : 0xFFFF3B3B;
                Render3D.label(c, U.pos(t).add(0, 1.25, 0), String.format("%.2fs", left / 20.0), col);
            }
        }
    }

    // 12
    public static class BlastRadiusRings extends Module {
        public BlastRadiusRings() { super("Blast Radius Rings", "Ground rings at 4.0 (lethal) and 6.9 (damage cutoff) blocks", Category.BLAST); }
        @Override public void render3D(Render3D r) {
            for (TntEntity t : BlastMath.tnt) {
                Vec3d p = U.pos(t);
                Vec3d g = new Vec3d(p.x, U.groundY(p) + 0.05, p.z);
                r.circle(g, 4.0, 0xFFFF3B3B);
                r.circle(g, 6.9, 0xFFFFA030);
            }
        }
    }

    // 13
    public static class LiveDamageCalc extends Module {
        public LiveDamageCalc() {
            super("Live Damage Calc", "HUD: incoming TNT damage with distance, Blast Prot and occlusion", Category.BLAST);
            hud(6, 6, 170, 32);
        }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            float hp = BlastMath.effectiveHp(mc.player), d = BlastMath.incoming;
            int col = d >= hp ? 0xFFFF3B3B : d >= hp / 2 ? 0xFFFFD040 : 0xFF55FF77;
            Theme.text(c, d <= 0 ? "Blast damage: none" : String.format("Incoming: %.1f HP (%.1f hearts)", d, d / 2), x + 6, y + 6, col);
            Theme.text(c, String.format("HP %.1f -> %.1f  [%s]", hp, Math.max(0, hp - d), d >= hp ? "LETHAL" : "SAFE"), x + 6, y + 18, 0xFFE0E0EA);
        }
    }

    // 14
    public static class SelfLethalWarning extends Module {
        private boolean lethal;
        public SelfLethalWarning() { super("Self-Lethal Warning", "Crimson vignette + sound when TNT will pop your Totem or kill you", Category.BLAST); }
        @Override public void tick() {
            lethal = BlastMath.incoming > 0 && BlastMath.incoming >= BlastMath.effectiveHp(mc.player);
            if (lethal && mc.player.age % 10 == 0) U.ping(0.5f);
        }
        @Override public void hud(DrawContext c, float dt) {
            if (!lethal) return;
            float p = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 90.0);
            U.vignette(c, p);
            U.crosshairText(c, U.holds(Items.TOTEM_OF_UNDYING) ? "TNT WILL POP YOUR TOTEM" : "LETHAL TNT", 0xFFFF3B3B);
        }
    }

    // 15
    public static class EnemyLethalIndicator extends Module {
        public EnemyLethalIndicator() { super("Enemy Lethal Indicator", "Red highlight on enemies the active TNT will kill", Category.BLAST); }
        @Override public void render3D(Render3D r) {
            for (var e : BlastMath.enemy.entrySet()) {
                PlayerEntity p = e.getKey();
                if (e.getValue() >= BlastMath.effectiveHp(p)) {
                    Box b = U.box(p).expand(0.05);
                    r.box(b, 0xFFFF3B3B); r.fill(b, 0x40FF3B3B);
                }
            }
        }
    }

    // 16
    public static class KnockbackVector extends Module {
        public KnockbackVector() { super("Knockback Vector", "3D arrow showing where nearby primed TNT will launch you", Category.BLAST); }
        @Override public void render3D(Render3D r) {
            Vec3d sum = Vec3d.ZERO;
            for (TntEntity t : BlastMath.tnt) sum = sum.add(BlastMath.knockback(BlastMath.center(t), mc.player));
            if (sum.length() < 0.05) return;
            Vec3d from = U.pos(mc.player).add(0, 1.0, 0);
            r.arrow(from, from.add(sum.multiply(6.0)), 0xFF3BC8FF);
        }
    }

    // 17
    public static class ChainReactionSim extends Module {
        public ChainReactionSim() { super("Chain-Reaction Sim", "Predicts trajectories of TNT pushed by another explosion", Category.BLAST); }
        @Override public void render3D(Render3D r) {
            if (BlastMath.tnt.size() < 2) return;
            List<TntEntity> l = new ArrayList<>(BlastMath.tnt);
            l.sort(Comparator.comparingInt(TntEntity::getFuse));
            TntEntity a = l.get(0);
            Vec3d c = BlastMath.center(a);
            for (TntEntity b : l.subList(1, Math.min(l.size(), 7))) {
                double dist = Math.sqrt(b.squaredDistanceTo(c)) / (BlastMath.POWER * 2);
                if (dist > 1) continue;
                Vec3d dir = new Vec3d(b.getX() - c.x, b.getEyeY() - c.y, b.getZ() - c.z);
                if (dir.lengthSquared() < 1e-6) continue;
                Vec3d v = b.getVelocity().add(dir.normalize().multiply((1 - dist) * BlastMath.exposure(c, b)));
                int ticks = Math.max(1, b.getFuse() - a.getFuse());
                U.Sim s = U.simulate(b.getEntityPos(), v, 0.04, 0.98, ticks, true);
                r.poly(s.pts(), 0xFFB070FF);
                Vec3d end = s.pts().get(s.pts().size() - 1);
                r.box(new Box(end.x - 0.49, end.y, end.z - 0.49, end.x + 0.49, end.y + 0.98, end.z + 0.49), 0xFFB070FF);
            }
        }
    }

    // 18
    public static class BlastProtScanner extends Module {
        private final Map<UUID, Integer> pct = new HashMap<>();
        public BlastProtScanner() { super("Blast-Prot Scanner", "Shows enemies' total Blast Protection % above their nametag", Category.BLAST); }
        @Override public void tick() {
            if (mc.player.age % 10 != 0) return;
            pct.clear();
            for (PlayerEntity p : mc.world.getPlayers())
                if (p != mc.player && p.squaredDistanceTo(mc.player) < 48 * 48) pct.put(p.getUuid(), BlastMath.blastPct(p));
        }
        @Override public void hud(DrawContext c, float dt) {
            for (PlayerEntity p : mc.world.getPlayers()) {
                Integer v = pct.get(p.getUuid());
                if (v == null) continue;
                int col = v >= 80 ? 0xFFFF3B3B : v >= 40 ? 0xFFFFD040 : 0xFF55FF77;
                Render3D.label(c, U.pos(p).add(0, p.getHeight() + 0.85, 0), "BP " + v + "%", col);
            }
        }
    }

    // 19
    public static class OcclusionRaycaster extends Module {
        private final Set<BlockPos> blocks = new HashSet<>();
        public OcclusionRaycaster() { super("Occlusion Raycaster", "Highlights blocks absorbing rays between you and lit TNT", Category.BLAST); }
        @Override public void tick() {
            if (mc.player.age % 2 != 0) return;
            blocks.clear();
            if (BlastMath.tnt.isEmpty()) return;
            TntEntity t = BlastMath.tnt.get(0);
            if (t.squaredDistanceTo(mc.player) > 14 * 14) return;
            Vec3d c = BlastMath.center(t);
            Box b = mc.player.getBoundingBox();
            double[] xs = {b.minX, (b.minX + b.maxX) / 2, b.maxX}, ys = {b.minY, (b.minY + b.maxY) / 2, b.maxY}, zs = {b.minZ, (b.minZ + b.maxZ) / 2, b.maxZ};
            for (double x : xs) for (double y : ys) for (double z : zs) {
                BlockHitResult h = mc.world.raycast(new RaycastContext(new Vec3d(x, y, z), c, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                if (h.getType() == HitResult.Type.BLOCK) blocks.add(h.getBlockPos());
            }
        }
        @Override public void render3D(Render3D r) {
            for (BlockPos p : blocks) { Box b = new Box(p).expand(0.002); r.box(b, 0xFFFFA030); r.fill(b, 0x40FFA030); }
        }
    }

    // 20
    public static class MultiTNTStacker extends Module {
        public MultiTNTStacker() { super("Multi-TNT Stacker", "Groups overlapping primed TNT into one badge (x4 TNT - 1.20s)", Category.BLAST); }
        @Override public void hud(DrawContext c, float dt) {
            Map<String, List<TntEntity>> g = new LinkedHashMap<>();
            for (TntEntity t : BlastMath.tnt) {
                String k = Math.round(t.getX() * 2) + "," + Math.round(t.getY() * 2) + "," + Math.round(t.getZ() * 2);
                g.computeIfAbsent(k, x -> new ArrayList<>()).add(t);
            }
            for (List<TntEntity> l : g.values()) {
                int min = l.stream().mapToInt(TntEntity::getFuse).min().orElse(0);
                double left = Math.max(0, min - dt);
                int col = left > 40 ? 0xFF55FF77 : left > 20 ? 0xFFFFD040 : 0xFFFF3B3B;
                String s = (l.size() > 1 ? "x" + l.size() + " TNT - " : "") + String.format("%.2fs", left / 20.0);
                Render3D.label(c, U.pos(l.get(0)).add(0, 1.25, 0), s, col);
            }
        }
    }
}
