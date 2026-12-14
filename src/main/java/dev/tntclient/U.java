package dev.tntclient;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Shared helpers. */
public final class U {
    private U() {}
    public static final MinecraftClient mc = MinecraftClient.getInstance();

    public record Sim(List<Vec3d> pts, BlockHitResult hit) {}

    public static boolean ok() { return mc.player != null && mc.world != null; }
    public static float delta() { return mc.getRenderTickCounter().getTickProgress(false); }
    public static Vec3d pos(Entity e) { return e.getLerpedPos(delta()); }

    public static Box box(Entity e) {
        Vec3d p = pos(e);
        return e.getBoundingBox().offset(p.x - e.getX(), p.y - e.getY(), p.z - e.getZ());
    }

    public static void ping(float pitch) {
        mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), pitch, 0.6f));
    }

    public static boolean holds(Item i) {
        return mc.player != null && (mc.player.getMainHandStack().isOf(i) || mc.player.getOffHandStack().isOf(i));
    }

    public static BlockHitResult aimedHit(double reach) {
        if (mc.player == null) return null;
        HitResult h = mc.player.raycast(reach, delta(), false);
        return (h instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) ? b : null;
    }

    public static int count(Predicate<ItemStack> p) {
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isEmpty() && p.test(s)) n += s.getCount();
        }
        return n;
    }

    public static int hotbarSlot(Predicate<ItemStack> p) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (!s.isEmpty() && p.test(s)) return i;
        }
        return -1;
    }

    public static void crosshairText(DrawContext c, String s, int col) {
        Theme.textC(c, s, c.getScaledWindowWidth() / 2, c.getScaledWindowHeight() / 2 + 14, col);
    }

    public static void vignette(DrawContext c, float a) {
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        int s = Math.max(4, h / 60);
        for (int i = 0; i < 12; i++) {
            int col = Theme.a(0xFFFF2020, a * (1f - i / 12f) * 0.55f);
            c.fill(0, i * s, w, (i + 1) * s, col);
            c.fill(0, h - (i + 1) * s, w, h - i * s, col);
            c.fill(i * s, 0, (i + 1) * s, h, col);
            c.fill(w - (i + 1) * s, 0, w - i * s, h, col);
        }
    }

    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
    /** diff = yaw offset in degrees, positive = target to the right. */
    public static String arrow(float diff) { return ARROWS[(Math.round(diff / 45f) % 8 + 8) % 8]; }

    public static PlayerEntity nearestEnemy(double range) {
        PlayerEntity best = null; double bd = range * range;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isSpectator() || !p.isAlive()) continue;
            double d = p.squaredDistanceTo(mc.player);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    public static LivingEntity target() {
        if (mc.targetedEntity instanceof LivingEntity l) return l;
        return nearestEnemy(8);
    }

    public static int enchLevel(ItemStack s, RegistryKey<Enchantment> key) {
        if (s.isEmpty() || mc.world == null) return 0;
        var reg = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        return reg.getOptional(key).map(e -> EnchantmentHelper.getLevel(e, s)).orElse(0);
    }

    public static List<BlockPos> scan(BlockPos c, int r, Predicate<BlockState> p, int cap) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
            m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
            if (p.test(mc.world.getBlockState(m))) {
                out.add(m.toImmutable());
                if (out.size() >= cap) return out;
            }
        }
        return out;
    }

    public static double groundY(Vec3d p) {
        for (int y = (int) Math.floor(p.y); y > (int) p.y - 16; y--) {
            BlockPos q = BlockPos.ofFloored(p.x, y, p.z);
            if (!mc.world.getBlockState(q).getCollisionShape(mc.world, q).isEmpty()) return q.getY() + 1;
        }
        return p.y;
    }

    public static Sim simulate(Vec3d p, Vec3d v, double g, double drag, int max, boolean gravityFirst) {
        List<Vec3d> pts = new ArrayList<>();
        pts.add(p);
        BlockHitResult hit = null;
        for (int i = 0; i < max; i++) {
            if (gravityFirst) v = v.add(0, -g, 0);
            Vec3d n = p.add(v);
            BlockHitResult h = mc.world.raycast(new RaycastContext(p, n, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (h.getType() != HitResult.Type.MISS) { pts.add(h.getPos()); hit = h; break; }
            p = n; pts.add(p);
            v = v.multiply(drag);
            if (!gravityFirst) v = v.add(0, -g, 0);
            if (p.y < mc.world.getBottomY() - 10) break;
        }
        return new Sim(pts, hit);
    }

    public static String keyName(int key) {
        if (key <= 0) return "NONE";
        try { return InputUtil.fromKeyCode(key, 0).getLocalizedText().getString().toUpperCase(); }
        catch (Exception e) { return "KEY" + key; }
    }
}
