package dev.tntclient.modules;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Category 4: Movement (modules 31-40). */
public final class Movement {
    private Movement() {}

    // 31
    public static class PearlTrajectory extends Module {
        public PearlTrajectory() { super("Pearl Trajectory", "Smooth landing arc + landing box for Ender Pearls", Category.MOVEMENT); }
        @Override public void render3D(Render3D r) {
            if (!U.holds(Items.ENDER_PEARL)) return;
            PlayerEntity p = mc.player;
            Vec3d start = new Vec3d(p.getX(), p.getEyeY() - 0.1, p.getZ());
            Vec3d pv = p.getVelocity();
            Vec3d v = p.getRotationVec(1f).multiply(1.5).add(pv.x, p.isOnGround() ? 0 : pv.y, pv.z);
            U.Sim s = U.simulate(start, v, 0.03, 0.99, 160, false);
            r.poly(s.pts(), 0xFF55FFFF);
            if (s.hit() != null) {
                Vec3d h = s.hit().getPos();
                r.box(new Box(h.x - 0.3, h.y, h.z - 0.3, h.x + 0.3, h.y + 1.8, h.z + 0.3), 0xFF55FF77);
            }
        }
    }

    // 32
    public static class TntJumpSync extends Module {
        public TntJumpSync() { super("TNT-Jump Sync", "Timing bar peaking at 0.05s fuse for optimal TNT-jump boosts", Category.MOVEMENT); hud(150, 172, 130, 24); }
        @Override public void hud(DrawContext c, float dt) {
            TntEntity t = null;
            for (TntEntity e : BlastMath.tnt) if (e.squaredDistanceTo(mc.player) < 64) { t = e; break; }
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            if (t == null) { Theme.text(c, "TNT-Jump: no TNT", x + 5, y + 8, 0xFF808090); return; }
            float left = Math.max(0, t.getFuse() - dt);
            float prog = 1f - left / 80f;
            boolean go = left <= 2.5f;
            c.fill(x + 4, y + 14, x + hudW - 4, y + 19, 0xFF22222C);
            c.fill(x + 4, y + 14, x + 4 + (int) ((hudW - 8) * prog), y + 19, go ? 0xFF55FF77 : Theme.accent);
            c.fill(x + hudW - 6, y + 12, x + hudW - 4, y + 21, 0xFFFFFFFF);
            Theme.text(c, String.format("%.2fs %s", left / 20f, go ? "JUMP!" : ""), x + 5, y + 3, go ? 0xFF55FF77 : 0xFFE0E0EA);
        }
    }

    // 33
    public static class SprintResetIndicator extends Module {
        private static int lastHit = -100;
        public SprintResetIndicator() { super("Sprint-Reset Indicator", "Crosshair tick confirming sprint reset after a melee hit", Category.MOVEMENT); }
        public static void onAttack(PlayerEntity p) { lastHit = p.age; }
        @Override public void hud(DrawContext c, float dt) {
            int since = mc.player.age - lastHit;
            if (since < 0 || since > 8) return;
            boolean reset = !mc.player.isSprinting();
            int cx = c.getScaledWindowWidth() / 2 + 8, cy = c.getScaledWindowHeight() / 2 - 4;
            Theme.text(c, reset ? "\u2713" : "\u2717", cx, cy, Theme.a(reset ? 0xFF55FF77 : 0xFFFF3B3B, 1f - since / 9f));
        }
    }

    // 34
    public static class BridgeSpeedMeter extends Module {
        private static final ArrayDeque<Long> times = new ArrayDeque<>();
        private static double max;
        public BridgeSpeedMeter() { super("Bridge Speed Meter", "Block placements per second", Category.MOVEMENT); hud(6, 80, 110, 28); }
        public static void record(ItemStack s) {
            if (s.getItem() instanceof BlockItem && ModuleManager.on(BridgeSpeedMeter.class)) times.addLast(System.currentTimeMillis());
        }
        @Override public void hud(DrawContext c, float dt) {
            long now = System.currentTimeMillis();
            while (!times.isEmpty() && now - times.peekFirst() > 2000) times.pollFirst();
            double bps = times.size() / 2.0;
            max = Math.max(max, bps);
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            Theme.text(c, String.format("Bridge: %.1f b/s", bps), x + 5, y + 4, 0xFFE0E0EA);
            Theme.text(c, String.format("Best: %.1f b/s", max), x + 5, y + 16, 0xFF808090);
        }
    }

    // 35
    public static class HoleCraterESP extends Module {
        private List<BlockPos> holes = List.of();
        public HoleCraterESP() { super("Hole / Crater ESP", "Highlights safe 1x1 obsidian / bedrock holes within 15 blocks", Category.MOVEMENT); }
        private static boolean hard(BlockState s) { return !s.isAir() && s.getBlock().getBlastResistance() >= 1200f; }
        @Override public void tick() {
            if (mc.player.age % 20 != 0) return;
            List<BlockPos> out = new ArrayList<>();
            for (BlockPos p : U.scan(mc.player.getBlockPos(), 15, s -> s.isAir(), 6000)) {
                if (!mc.world.getBlockState(p.up()).isAir() || !hard(mc.world.getBlockState(p.down()))) continue;
                boolean ok = true;
                for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.Type.HORIZONTAL)
                    if (!hard(mc.world.getBlockState(p.offset(d)))) { ok = false; break; }
                if (ok) { out.add(p); if (out.size() >= 30) break; }
            }
            holes = out;
        }
        @Override public void render3D(Render3D r) {
            for (BlockPos p : holes) { Box b = new Box(p).expand(-0.05); r.box(b, 0xFF55FF77); r.fill(new Box(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 0.05, p.getZ() + 1), 0x4055FF77); }
        }
    }

    // 36
    public static class EdgeGuardWarning extends Module {
        private String warn;
        public EdgeGuardWarning() { super("Edge-Guard Warning", "Warns when retreating from lit TNT toward a cliff or void", Category.MOVEMENT); }
        @Override public void tick() {
            warn = null;
            if (BlastMath.tnt.isEmpty()) return;
            TntEntity t = BlastMath.tnt.get(0);
            if (t.squaredDistanceTo(mc.player) > 100) return;
            Vec3d v = mc.player.getVelocity();
            Vec3d away = new Vec3d(mc.player.getX() - t.getX(), 0, mc.player.getZ() - t.getZ());
            Vec3d mv = new Vec3d(v.x, 0, v.z);
            if (mv.length() < 0.05 || away.lengthSquared() < 1e-6 || mv.dotProduct(away.normalize()) <= 0.03) return;
            Vec3d dir = mv.normalize();
            for (int i = 1; i <= 3; i++) {
                BlockPos col = BlockPos.ofFloored(mc.player.getX() + dir.x * i, mc.player.getY(), mc.player.getZ() + dir.z * i);
                int depth = 0;
                while (depth < 64 && mc.world.getBlockState(col.down(depth + 1)).isAir() && col.getY() - depth > mc.world.getBottomY()) depth++;
                if (depth >= 64) { warn = "VOID AHEAD"; return; }
                if (depth >= 3) { warn = "DROP AHEAD (" + depth + " blocks)"; return; }
            }
        }
        @Override public void hud(DrawContext c, float dt) { if (warn != null) U.crosshairText(c, warn, 0xFFFF3B3B); }
    }

    // 37
    public static class ElytraSwapHelper extends Module {
        public ElytraSwapHelper() { super("Elytra Swap Helper", "Highlights Elytra / Chestplate in your inventory while airborne", Category.MOVEMENT); }
        private boolean air() { return !mc.player.isOnGround() && !mc.player.isTouchingWater() && mc.player.fallDistance > 1.5; }
        @Override public int slotColor(Slot slot, ItemStack s) {
            if (!air()) return 0;
            if (s.isOf(Items.ELYTRA)) return 0xFF55FF77;
            return s.isIn(ItemTags.CHEST_ARMOR) ? 0xFF3BC8FF : 0;
        }
        @Override public int hotbarColor(int slot, ItemStack s) { return slotColor(null, s); }
    }

    // 38
    public static class WindChargeArc extends Module {
        public WindChargeArc() { super("Wind Charge Arc", "Predicts Wind Charge flight, burst radius and your launch vector", Category.MOVEMENT); }
        @Override public void render3D(Render3D r) {
            if (!U.holds(Items.WIND_CHARGE)) return;
            Vec3d start = new Vec3d(mc.player.getX(), mc.player.getEyeY() - 0.1, mc.player.getZ());
            U.Sim s = U.simulate(start, mc.player.getRotationVec(1f).multiply(1.5), 0.0, 1.0, 60, false);
            r.poly(s.pts(), 0xFFB0F0FF);
            if (s.hit() == null) return;
            BlockHitResult h = s.hit();
            Vec3d p = h.getPos();
            r.circle(p, 1.2, 0xFFB0F0FF);
            r.circle(p.add(0, 0.6, 0), 1.0, 0xFF80D0FF);
            Vec3d out = new Vec3d(h.getSide().getOffsetX(), h.getSide().getOffsetY(), h.getSide().getOffsetZ());
            r.line(p, p.add(out.multiply(1.5)), 0xFFB0F0FF);
            Vec3d me = U.pos(mc.player).add(0, 0.9, 0);
            double d = me.distanceTo(p);
            if (d < 3.2) { Vec3d l = me.subtract(p).normalize(); r.arrow(me, me.add(l.multiply(2.2 * (1 - d / 3.5))), 0xFF55FF77); }
        }
    }

    // 39
    public static class CombatTagTimer extends Module {
        private static int ticks;
        private int prevHurt;
        public CombatTagTimer() { super("Combat-Tag Timer", "SMP combat-tag countdown (30s)", Category.MOVEMENT); hud(6, 112, 110, 16); }
        public static void trigger() { ticks = 600; }
        @Override public void tick() {
            if (ticks > 0) ticks--;
            if (mc.player.hurtTime > 0 && prevHurt == 0 && U.nearestEnemy(8) != null) trigger();
            prevHurt = mc.player.hurtTime;
        }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            if (ticks <= 0) { Theme.text(c, "Combat: clear", x + 5, y + 4, 0xFF55FF77); return; }
            Theme.text(c, String.format("COMBAT %.1fs", Math.max(0, ticks - dt) / 20f), x + 5, y + 4, ticks < 100 ? 0xFFFFD040 : 0xFFFF3B3B);
        }
    }

    // 40
    public static class StrafeOrbitGuide extends Module {
        public StrafeOrbitGuide() { super("Strafe Orbit Guide", "3.0-block melee reach circle around your target", Category.MOVEMENT); }
        @Override public void render3D(Render3D r) {
            LivingEntity t = U.target();
            if (t == null) return;
            Vec3d p = U.pos(t);
            boolean in = mc.player.distanceTo(t) <= 3.0;
            r.circle(new Vec3d(p.x, p.y + 0.05, p.z), 3.0, in ? 0xFF55FF77 : 0xFF3BC8FF);
        }
    }
}
