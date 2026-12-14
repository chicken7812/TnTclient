package dev.tntclient.modules;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Category 1: Ignition & Place (modules 1-10). */
public final class Ignition {
    private Ignition() {}

    static boolean lighter() { return U.holds(Items.FLINT_AND_STEEL) || U.holds(Items.FIRE_CHARGE); }
    static boolean holdingTnt() { return U.holds(Items.TNT); }
    static BlockPos aimedTnt() {
        BlockHitResult h = U.aimedHit(4.5);
        return h != null && U.mc.world.getBlockState(h.getBlockPos()).isOf(Blocks.TNT) ? h.getBlockPos() : null;
    }
    static BlockPos placeTarget() {
        BlockHitResult h = U.aimedHit(4.5);
        return h == null ? null : h.getBlockPos().offset(h.getSide());
    }
    static Box blk(BlockPos p) { return new Box(p).expand(0.002); }

    // 1
    public static class AutoIgnite extends Module {
        private BlockPos last;
        public AutoIgnite() { super("AutoIgnite", "Cue when aiming flint & steel / fire charge at unlit TNT (no automation)", Category.IGNITION); }
        @Override public void tick() {
            BlockPos t = lighter() ? aimedTnt() : null;
            if (t != null && !t.equals(last)) U.ping(1.6f);
            last = t;
        }
        @Override public void render3D(Render3D r) {
            if (last != null) { r.box(blk(last), 0xFFFFA030); r.fill(blk(last), 0x30FFA030); }
        }
        @Override public void hud(DrawContext c, float dt) {
            if (last != null) U.crosshairText(c, "IGNITE", 0xFFFFA030);
        }
    }

    // 2
    public static class FireChargeQuickLight extends Module {
        public FireChargeQuickLight() {
            super("FireCharge Quick-Light", "Blocks misclicked Fire Charges that would not light TNT", Category.IGNITION);
            intrusive();
        }
        /** Cancels fire placement next to TNT when the clicked block is not TNT itself. */
        public static ActionResult guardBlock(PlayerEntity p, World w, Hand h, BlockHitResult hit) {
            if (!ModuleManager.on(FireChargeQuickLight.class) || !p.getStackInHand(h).isOf(Items.FIRE_CHARGE)) return ActionResult.PASS;
            if (w.getBlockState(hit.getBlockPos()).isOf(Blocks.TNT)) return ActionResult.PASS;
            BlockPos at = hit.getBlockPos().offset(hit.getSide());
            for (BlockPos q : BlockPos.iterate(at.add(-2, -2, -2), at.add(2, 2, 2)))
                if (w.getBlockState(q).isOf(Blocks.TNT)) return ActionResult.FAIL;
            return ActionResult.PASS;
        }
        /** Cancels fire-charge use while the crosshair is on a TNT block that is out of reach. */
        public static ActionResult guardItem(PlayerEntity p, Hand h) {
            if (!ModuleManager.on(FireChargeQuickLight.class) || !p.getStackInHand(h).isOf(Items.FIRE_CHARGE)) return ActionResult.PASS;
            BlockHitResult far = U.aimedHit(12);
            if (far != null && p.getEntityWorld().getBlockState(far.getBlockPos()).isOf(Blocks.TNT)) return ActionResult.FAIL;
            return ActionResult.PASS;
        }
    }

    // 3
    public static class RapidTntChain extends Module {
        public RapidTntChain() { super("Rapid TNT Chain", "Rhythm pulse for sprint-placing TNT; turns red if it would self-trap", Category.IGNITION); }
        @Override public void hud(DrawContext c, float dt) {
            if (!holdingTnt() || !mc.player.isSprinting()) return;
            BlockPos p = placeTarget();
            boolean trap = p != null && (p.equals(mc.player.getBlockPos()) || p.equals(mc.player.getBlockPos().up()));
            float ph = ((mc.player.age + dt) % 4f) / 4f;
            int r = 5 + (int) (ph * 10), cx = c.getScaledWindowWidth() / 2, cy = c.getScaledWindowHeight() / 2;
            int col = trap ? 0xFFFF3B3B : 0xFF55FF77;
            c.drawStrokedRectangle(cx - r, cy - r, r * 2, r * 2, Theme.a(col, 1f - ph));
            if (trap) U.crosshairText(c, "SELF-TRAP", col);
        }
    }

    // 4
    public static class SilentSwapHelper extends Module {
        public SilentSwapHelper() { super("Silent Swap Helper", "Hotbar highlights for TNT / Flint & Steel / Obsidian", Category.IGNITION); }
        @Override public int hotbarColor(int slot, ItemStack s) {
            if (s.isOf(Items.TNT)) return 0xFFFF5050;
            if (s.isOf(Items.FLINT_AND_STEEL)) return 0xFFFFA030;
            if (s.isOf(Items.OBSIDIAN)) return 0xFFB070FF;
            return 0;
        }
    }

    // 5
    public static class AutoLightUnprimed extends Module {
        private List<BlockPos> list = List.of();
        public AutoLightUnprimed() { super("Auto-Light Unprimed", "Highlights unlit TNT blocks within 4.5 blocks", Category.IGNITION); }
        @Override public void tick() {
            if (mc.player.age % 4 != 0) return;
            Vec3d eye = mc.player.getEyePos();
            List<BlockPos> out = new ArrayList<>();
            for (BlockPos p : U.scan(mc.player.getBlockPos(), 5, s -> s.isOf(Blocks.TNT), 60))
                if (Vec3d.ofCenter(p).distanceTo(eye) <= 4.5) out.add(p);
            list = out;
        }
        @Override public void render3D(Render3D r) {
            for (BlockPos p : list) { r.box(blk(p), 0xFFFFD040); r.fill(blk(p), 0x22FFD040); }
        }
    }

    // 6
    public static class FlintDurabilityGuard extends Module {
        private int lastLeft = -1;
        public FlintDurabilityGuard() { super("Flint Durability Guard", "Pings when Flint & Steel < 10 uses; highlights a backup", Category.IGNITION); }
        static int left(ItemStack s) { return s.getMaxDamage() - s.getDamage(); }
        private boolean anyLow() {
            var inv = mc.player.getInventory();
            for (int i = 0; i < inv.size(); i++) { ItemStack s = inv.getStack(i); if (s.isOf(Items.FLINT_AND_STEEL) && left(s) < 10) return true; }
            return false;
        }
        @Override public void tick() {
            ItemStack h = mc.player.getMainHandStack();
            if (h.isOf(Items.FLINT_AND_STEEL) && left(h) < 10 && left(h) != lastLeft) { U.ping(0.7f); lastLeft = left(h); }
            if (!h.isOf(Items.FLINT_AND_STEEL)) lastLeft = -1;
        }
        private int color(ItemStack s) {
            if (!s.isOf(Items.FLINT_AND_STEEL)) return 0;
            if (left(s) < 10) return 0xFFFF3B3B;
            return anyLow() ? 0xFF55FF77 : 0;
        }
        @Override public int hotbarColor(int slot, ItemStack s) { return color(s); }
        @Override public int slotColor(Slot slot, ItemStack s) { return color(s); }
        @Override public void hud(DrawContext c, float dt) {
            ItemStack h = mc.player.getMainHandStack();
            if (h.isOf(Items.FLINT_AND_STEEL) && left(h) < 10) U.crosshairText(c, "FLINT LOW (" + left(h) + ")", 0xFFFF3B3B);
        }
    }

    // 7
    public static class WaterAntiExtinguish extends Module {
        private BlockPos warn; private boolean was;
        public WaterAntiExtinguish() { super("Water Anti-Extinguish", "Warns before placing TNT in water / waterlogged blocks", Category.IGNITION); }
        @Override public void tick() {
            warn = null;
            if (holdingTnt()) {
                BlockHitResult h = U.aimedHit(4.5);
                if (h != null) {
                    BlockPos p = h.getBlockPos().offset(h.getSide());
                    BlockState hit = mc.world.getBlockState(h.getBlockPos());
                    BlockState at = mc.world.getBlockState(p);
                    boolean wet = !mc.world.getFluidState(p).isEmpty()
                            || (at.contains(Properties.WATERLOGGED) && at.get(Properties.WATERLOGGED))
                            || (hit.contains(Properties.WATERLOGGED) && hit.get(Properties.WATERLOGGED));
                    if (wet) warn = p;
                }
            }
            if (warn != null && !was) U.ping(0.5f);
            was = warn != null;
        }
        @Override public void render3D(Render3D r) { if (warn != null) { r.box(blk(warn), 0xFF3BA0FF); r.fill(blk(warn), 0x303BA0FF); } }
        @Override public void hud(DrawContext c, float dt) { if (warn != null) U.crosshairText(c, "WATER - TNT WON'T IGNITE", 0xFF3BA0FF); }
    }

    // 8
    public static class AutoTrapBlueprint extends Module {
        public AutoTrapBlueprint() { super("Auto-Trap Blueprint", "Ghost outlines for a 1x1x2 obsidian trap around the nearest enemy", Category.IGNITION); }
        @Override public void render3D(Render3D r) {
            PlayerEntity t = U.nearestEnemy(12);
            if (t == null) return;
            BlockPos b = t.getBlockPos();
            List<BlockPos> ps = new ArrayList<>();
            for (int dy = 0; dy < 2; dy++) for (Direction d : Direction.Type.HORIZONTAL) ps.add(b.offset(d).up(dy));
            ps.add(b.up(2));
            for (BlockPos p : ps)
                if (mc.world.getBlockState(p).isReplaceable()) { r.box(blk(p), 0xFFB070FF); r.fill(blk(p), 0x20B070FF); }
        }
    }

    // 9
    public static class TowerDropAssist extends Module {
        private PlayerEntity tgt;
        public TowerDropAssist() { super("Tower-Drop Assist", "Alignment guide for dropping TNT on enemies below you", Category.IGNITION); }
        @Override public void tick() {
            tgt = null;
            if (!holdingTnt()) return;
            double best = 64;
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || p.isSpectator()) continue;
                double dy = mc.player.getY() - p.getY();
                double h2 = (p.getX() - mc.player.getX()) * (p.getX() - mc.player.getX()) + (p.getZ() - mc.player.getZ()) * (p.getZ() - mc.player.getZ());
                if (dy >= 2.5 && h2 < best) { best = h2; tgt = p; }
            }
        }
        @Override public void render3D(Render3D r) {
            if (tgt == null) return;
            Vec3d t = U.pos(tgt), me = U.pos(mc.player);
            r.line(new Vec3d(t.x, t.y + tgt.getHeight(), t.z), new Vec3d(t.x, me.y, t.z), 0xFF55FFFF);
            r.circle(new Vec3d(t.x, me.y + 0.02, t.z), 1.0, 0xFF55FFFF);
        }
        @Override public void hud(DrawContext c, float dt) {
            if (tgt == null) return;
            double dx = tgt.getX() - mc.player.getX(), dz = tgt.getZ() - mc.player.getZ();
            double yaw = Math.toRadians(mc.player.getYaw());
            double fwd = dx * -Math.sin(yaw) + dz * Math.cos(yaw), right = dx * -Math.cos(yaw) + dz * -Math.sin(yaw);
            boolean ok = Math.hypot(dx, dz) < 0.6;
            String s = ok ? "DROP!" : String.format("%s %.1f   %s %.1f", right >= 0 ? "\u2192" : "\u2190", Math.abs(right), fwd >= 0 ? "\u2191" : "\u2193", Math.abs(fwd));
            U.crosshairText(c, s, ok ? 0xFF55FF77 : 0xFF55FFFF);
        }
    }

    // 10
    public static class RedstoneBackup extends Module {
        public RedstoneBackup() { super("Redstone Backup", "Highlights redstone torches / levers when you have no Flint & Steel", Category.IGNITION); }
        private static boolean noFlint() { return U.hotbarSlot(s -> s.isOf(Items.FLINT_AND_STEEL)) < 0; }
        private static boolean backup(ItemStack s) { return s.isOf(Items.REDSTONE_TORCH) || s.isOf(Items.LEVER); }
        @Override public int hotbarColor(int slot, ItemStack s) { return noFlint() && backup(s) ? 0xFFFF5050 : 0; }
        @Override public int slotColor(Slot slot, ItemStack s) { return noFlint() && backup(s) ? 0xFFFF5050 : 0; }
        @Override public void hud(DrawContext c, float dt) {
            if (!noFlint()) return;
            int i = U.hotbarSlot(RedstoneBackup::backup);
            if (i >= 0) U.crosshairText(c, "NO FLINT - REDSTONE BACKUP: SLOT " + (i + 1), 0xFFFF5050);
        }
    }
}
