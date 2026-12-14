package dev.tntclient.modules;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;

/** Category 3: Defense & Tank (modules 21-30). */
public final class Defense {
    private Defense() {}

    private static Box blk(BlockPos p) { return new Box(p).expand(0.002); }

    // 21
    public static class FeetBlockHighlight extends Module {
        private final List<BlockPos> spots = new ArrayList<>();
        public FeetBlockHighlight() { super("Feet-Block Highlight", "Best block to place between you and TNT to cut 80%+ of the damage", Category.DEFENSE); }
        @Override public void tick() {
            spots.clear();
            if (BlastMath.tnt.isEmpty()) return;
            TntEntity t = BlastMath.tnt.get(0);
            BlockPos feet = mc.player.getBlockPos();
            double dx = t.getX() - mc.player.getX(), dz = t.getZ() - mc.player.getZ(), dy = t.getY() - mc.player.getY();
            if (Math.hypot(dx, dz) < 1.2) { spots.add(dy > 0 ? feet.up(2) : feet.down()); }
            else {
                Direction d = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
                spots.add(feet.offset(d)); spots.add(feet.offset(d).up());
            }
            spots.removeIf(p -> !mc.world.getBlockState(p).isReplaceable());
        }
        @Override public void render3D(Render3D r) {
            for (BlockPos p : spots) { r.box(blk(p), 0xFF55FF77); r.fill(blk(p), 0x3055FF77); }
        }
        @Override public void hud(DrawContext c, float dt) { if (!spots.isEmpty()) U.crosshairText(c, "PLACE OBSIDIAN / COBBLE HERE", 0xFF55FF77); }
    }

    // 22
    public static class SmartShieldAngle extends Module {
        public SmartShieldAngle() { super("Smart Shield Angle", "Arrow showing the yaw to face the highest-damage TNT", Category.DEFENSE); hud(190, 110, 70, 44); }
        @Override public void hud(DrawContext c, float dt) {
            TntEntity w = BlastMath.worst;
            if (w == null) return;
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            double dx = w.getX() - mc.player.getX(), dz = w.getZ() - mc.player.getZ();
            float diff = MathHelper.wrapDegrees((float) (-Math.toDegrees(Math.atan2(dx, dz))) - mc.player.getYaw());
            boolean aligned = Math.abs(diff) < 12;
            c.getMatrices().push();
            c.getMatrices().translate(x + hudW / 2f - 8, y + 6, 0);
            c.getMatrices().scale(2.5f, 2.5f, 1f);
            Theme.text(c, U.arrow(diff), 0, 0, aligned ? 0xFF55FF77 : 0xFFFF3B3B);
            c.getMatrices().pop();
            Theme.textC(c, String.format("%+.0f\u00B0", diff), x + hudW / 2, y + 32, 0xFFE0E0EA);
        }
    }

    // 23
    public static class ShieldDisableTimer extends Module {
        private static int left;
        public ShieldDisableTimer() { super("Shield Disable Timer", "5.0s bar when an axe disables your shield", Category.DEFENSE); hud(150, 150, 130, 20); }
        public static void trigger() { left = 100; }
        @Override public void tick() { if (left > 0) left--; }
        @Override public void hud(DrawContext c, float dt) {
            if (left <= 0) return;
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            float f = Math.max(0, left - dt) / 100f;
            c.fill(x + 4, y + 13, x + 4 + (int) ((hudW - 8) * f), y + 17, Theme.accent);
            Theme.text(c, String.format("Shield disabled %.1fs", Math.max(0, left - dt) / 20f), x + 4, y + 3, 0xFFFFD040);
        }
    }

    // 24
    public static class TotemPopCounter extends Module {
        private static final Map<UUID, Integer> pops = new HashMap<>();
        public static int enemyPops, selfPops;
        public TotemPopCounter() { super("Totem Pop Counter", "Counts and announces your and enemy Totem pops", Category.DEFENSE); hud(6, 44, 140, 30); }
        public static void pop(Entity e) {
            if (!(e instanceof PlayerEntity p) || U.mc.player == null) return;
            int n = pops.merge(p.getUuid(), 1, Integer::sum);
            if (p == U.mc.player) selfPops++; else enemyPops++;
            if (ModuleManager.on(TotemPopCounter.class))
                U.mc.inGameHud.getChatHud().addMessage(Text.literal("\u00A7c[TNT] \u00A7f" + p.getName().getString() + " popped a totem (#" + n + ")"));
        }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            Theme.text(c, "Your pops: " + selfPops, x + 6, y + 5, 0xFFFFD040);
            Theme.text(c, "Enemy pops: " + enemyPops, x + 6, y + 17, 0xFFFF3B3B);
        }
    }

    // 25
    public static class QuickTotemHighlight extends Module {
        public QuickTotemHighlight() { super("Quick-Totem Highlight", "Pulses spare Totems when your offhand is empty", Category.DEFENSE); }
        private boolean need(ItemStack s) { return s.isOf(Items.TOTEM_OF_UNDYING) && mc.player.getOffHandStack().isEmpty(); }
        @Override public int hotbarColor(int slot, ItemStack s) { return need(s) ? 0xFFFFD040 : 0; }
        @Override public int slotColor(Slot slot, ItemStack s) { return need(s) ? 0xFFFFD040 : 0; }
    }

    // 26
    public static class WaterClutchAssist extends Module {
        private BlockHitResult landing; private double dmg; private boolean water, air;
        public WaterClutchAssist() { super("Water-Clutch Assist", "Landing block + fall-damage prediction after being launched", Category.DEFENSE); }
        @Override public void tick() {
            air = !mc.player.isOnGround() && !mc.player.isTouchingWater() && !mc.player.isFallFlying() && mc.player.getVelocity().y < -0.2;
            landing = null;
            if (!air) return;
            Vec3d p = mc.player.getEntityPos();
            landing = mc.world.raycast(new RaycastContext(p, p.add(0, -256, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, mc.player));
            if (landing.getType() != HitResult.Type.BLOCK) { landing = null; return; }
            water = !mc.world.getFluidState(landing.getBlockPos()).isEmpty();
            double fall = (double) mc.player.fallDistance + (p.y - landing.getPos().y);
            dmg = water ? 0 : Math.max(0, Math.ceil(fall - 3.0));
        }
        @Override public void render3D(Render3D r) {
            if (landing == null) return;
            int col = dmg >= BlastMath.effectiveHp(mc.player) ? 0xFFFF3B3B : dmg > 0 ? 0xFFFFD040 : 0xFF55FF77;
            r.box(blk(landing.getBlockPos()), col); r.fill(blk(landing.getBlockPos()), Theme.a(col, 0.2f));
        }
        @Override public void hud(DrawContext c, float dt) {
            if (landing != null) U.crosshairText(c, water ? "WATER LANDING - 0 dmg" : String.format("Fall damage ~%.0f HP", dmg), dmg > 0 ? 0xFFFFD040 : 0xFF55FF77);
        }
        @Override public int hotbarColor(int slot, ItemStack s) { return air && s.isOf(Items.WATER_BUCKET) ? 0xFF3BA0FF : 0; }
    }

    // 27
    public static class AutoExtinguishCue extends Module {
        public AutoExtinguishCue() { super("Auto-Extinguish Cue", "Highlights Water Bucket / Fire Resistance potion while burning", Category.DEFENSE); }
        private static boolean fireRes(ItemStack s) {
            PotionContentsComponent pc = s.get(DataComponentTypes.POTION_CONTENTS);
            if (pc == null) return false;
            for (StatusEffectInstance e : pc.getEffects()) if (e.getEffectType().equals(StatusEffects.FIRE_RESISTANCE)) return true;
            return false;
        }
        private int col(ItemStack s) { return mc.player.isOnFire() && (s.isOf(Items.WATER_BUCKET) || fireRes(s)) ? 0xFF3BA0FF : 0; }
        @Override public int hotbarColor(int slot, ItemStack s) { return col(s); }
        @Override public int slotColor(Slot slot, ItemStack s) { return col(s); }
        @Override public void hud(DrawContext c, float dt) { if (mc.player.isOnFire()) U.crosshairText(c, "BURNING - WATER / FIRE RES", 0xFFFFA030); }
    }

    // 28
    public static class CobwebEscapeHelper extends Module {
        private final List<BlockPos> webs = new ArrayList<>();
        private boolean trapped;
        public CobwebEscapeHelper() { super("Cobweb Escape Helper", "Highlights trapping cobwebs and your Water Bucket / Sword slot", Category.DEFENSE); }
        @Override public void tick() {
            webs.clear();
            BlockPos f = mc.player.getBlockPos();
            trapped = mc.world.getBlockState(f).isOf(Blocks.COBWEB) || mc.world.getBlockState(f.up()).isOf(Blocks.COBWEB);
            if (trapped) webs.addAll(U.scan(f, 2, s -> s.isOf(Blocks.COBWEB), 30));
        }
        @Override public void render3D(Render3D r) { for (BlockPos p : webs) { r.box(blk(p), 0xFFFFFFFF); r.fill(blk(p), 0x30FFFFFF); } }
        @Override public int hotbarColor(int slot, ItemStack s) { return trapped && (s.isOf(Items.WATER_BUCKET) || s.isIn(ItemTags.SWORDS)) ? 0xFF55FFFF : 0; }
        @Override public void hud(DrawContext c, float dt) { if (trapped) U.crosshairText(c, "IN COBWEB - WATER / SWORD", 0xFF55FFFF); }
    }

    // 29
    public static class BlastBoxExitFinder extends Module {
        private BlockPos best; private String bestName = "";
        public BlastBoxExitFinder() { super("Blast-Box Exit Finder", "Marks the lowest blast-resistance block to mine out of a box", Category.DEFENSE); }
        @Override public void tick() {
            best = null;
            BlockPos f = mc.player.getBlockPos();
            List<BlockPos> n = new ArrayList<>();
            for (int dy = 0; dy < 2; dy++) for (Direction d : Direction.Type.HORIZONTAL) n.add(f.offset(d).up(dy));
            n.add(f.up(2)); n.add(f.down());
            int solid = 0; float bestRes = Float.MAX_VALUE, bestHard = Float.MAX_VALUE;
            for (BlockPos p : n) {
                BlockState s = mc.world.getBlockState(p);
                if (s.isAir()) continue;
                solid++;
                float hard = s.getHardness(mc.world, p);
                if (hard < 0) continue;
                float res = s.getBlock().getBlastResistance();
                if (res < bestRes || (res == bestRes && hard < bestHard)) { bestRes = res; bestHard = hard; best = p; bestName = s.getBlock().getName().getString(); }
            }
            if (solid < 7) best = null;
        }
        @Override public void render3D(Render3D r) { if (best != null) { r.box(blk(best), 0xFF55FF77); r.fill(blk(best), 0x4055FF77); } }
        @Override public void hud(DrawContext c, float dt) { if (best != null) U.crosshairText(c, "MINE OUT: " + bestName, 0xFF55FF77); }
    }

    // 30
    public static class SafeZonePathfinder extends Module {
        private BlockPos goal;
        public SafeZonePathfinder() { super("Safe-Zone Pathfinder", "Floor line to the nearest tile outside all TNT blast radii", Category.DEFENSE); }
        private static boolean safe(Vec3d p) {
            for (TntEntity t : BlastMath.tnt) if (t.getEntityPos().distanceTo(p) < BlastMath.POWER * 2 + 0.6) return false;
            return true;
        }
        @Override public void tick() {
            if (mc.player.age % 5 != 0) return;
            goal = null;
            if (BlastMath.tnt.isEmpty() || safe(mc.player.getEntityPos())) return;
            BlockPos me = mc.player.getBlockPos();
            double best = Double.MAX_VALUE;
            for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) for (int dy = -3; dy <= 3; dy++) {
                BlockPos p = me.add(dx, dy, dz);
                double d = dx * dx + dz * dz + dy * dy;
                if (d >= best) continue;
                if (!mc.world.getBlockState(p).isAir() || !mc.world.getBlockState(p.up()).isAir()) continue;
                if (!mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down())) continue;
                if (safe(Vec3d.ofBottomCenter(p))) { best = d; goal = p; }
            }
        }
        @Override public void render3D(Render3D r) {
            if (goal == null) return;
            Vec3d from = U.pos(mc.player).add(0, 0.05, 0), to = Vec3d.ofBottomCenter(goal).add(0, 0.05, 0);
            r.line(from, to, 0xFF55FF77);
            r.box(blk(goal.down()), 0xFF55FF77); r.fill(new Box(goal), 0x2055FF77);
        }
        @Override public void hud(DrawContext c, float dt) {
            if (goal != null) U.crosshairText(c, String.format("SAFE ZONE %.1fm", Math.sqrt(mc.player.getBlockPos().getSquaredDistance(goal))), 0xFF55FF77);
        }
    }
}
