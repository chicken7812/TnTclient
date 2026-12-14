package dev.tntclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;

import java.util.*;

/** Vanilla-accurate TNT explosion damage / knockback model (power 4.0) + per-tick cache. */
public final class BlastMath {
    private BlastMath() {}
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    public static final double POWER = 4.0;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static final List<TntEntity> tnt = new ArrayList<>();
    public static float incoming, worstDmg;
    public static TntEntity worst;
    public static final Map<PlayerEntity, Float> enemy = new HashMap<>();

    public static Vec3d center(TntEntity t) { return t.getEntityPos().add(0, 0.0612, 0); }
    public static float effectiveHp(LivingEntity e) { return e.getHealth() + e.getAbsorptionAmount(); }

    public static void update() {
        tnt.clear(); incoming = 0; worst = null; worstDmg = 0;
        if (!U.ok()) { enemy.clear(); return; }
        List<TntEntity> all = mc.world.getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(40), t -> true);
        all.sort(Comparator.comparingDouble((TntEntity t) -> t.squaredDistanceTo(mc.player)));
        for (int i = 0; i < Math.min(all.size(), 10); i++) tnt.add(all.get(i));
        if (tnt.isEmpty()) { enemy.clear(); return; }
        for (TntEntity t : tnt) {
            float d = damage(center(t), mc.player);
            incoming += d;
            if (d > worstDmg) { worstDmg = d; worst = t; }
        }
        if (mc.player.age % 2 == 0) {
            enemy.clear();
            int n = 0;
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || p.isSpectator() || n >= 6) continue;
                if (p.squaredDistanceTo(mc.player) > 1600) continue;
                float s = 0;
                for (TntEntity t : tnt) if (p.squaredDistanceTo(t) <= 72) s += damage(center(t), p);
                if (s > 0) { enemy.put(p, s); n++; }
            }
        }
    }

    /** Fraction of sample rays from the entity's box to the blast centre that are not blocked. */
    public static double exposure(Vec3d src, Entity e) {
        Box b = e.getBoundingBox();
        double dx = 1.0 / ((b.maxX - b.minX) * 2.0 + 1.0), dy = 1.0 / ((b.maxY - b.minY) * 2.0 + 1.0), dz = 1.0 / ((b.maxZ - b.minZ) * 2.0 + 1.0);
        double ox = (1.0 - Math.floor(1.0 / dx) * dx) / 2.0, oz = (1.0 - Math.floor(1.0 / dz) * dz) / 2.0;
        if (dx < 0 || dy < 0 || dz < 0) return 0;
        int hit = 0, total = 0;
        for (double x = 0; x <= 1; x += dx) for (double y = 0; y <= 1; y += dy) for (double z = 0; z <= 1; z += dz) {
            Vec3d p = new Vec3d(MathHelper.lerp(x, b.minX, b.maxX) + ox, MathHelper.lerp(y, b.minY, b.maxY), MathHelper.lerp(z, b.minZ, b.maxZ) + oz);
            if (mc.world.raycast(new RaycastContext(p, src, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e)).getType() == HitResult.Type.MISS) hit++;
            total++;
        }
        return total == 0 ? 0 : (double) hit / total;
    }

    public static int blastLevels(LivingEntity e) {
        int n = 0;
        for (EquipmentSlot s : ARMOR) n += U.enchLevel(e.getEquippedStack(s), Enchantments.BLAST_PROTECTION);
        return n;
    }

    private static int protLevels(LivingEntity e) {
        int n = 0;
        for (EquipmentSlot s : ARMOR) n += U.enchLevel(e.getEquippedStack(s), Enchantments.PROTECTION);
        return n;
    }

    /** Enchantment protection factor (capped at 20, i.e. 80 % reduction). */
    public static int epf(LivingEntity e) { return Math.min(20, blastLevels(e) * 2 + protLevels(e)); }
    public static int blastPct(LivingEntity e) { return epf(e) * 4; }

    public static float damage(Vec3d c, LivingEntity e) {
        double dist = Math.sqrt(e.squaredDistanceTo(c)) / (POWER * 2);
        if (dist > 1) return 0;
        double imp = (1 - dist) * exposure(c, e);
        if (imp <= 0) return 0;
        float raw = (float) ((imp * imp + imp) / 2 * 7 * (POWER * 2) + 1);
        Difficulty d = mc.world.getDifficulty();
        if (d == Difficulty.PEACEFUL) raw = 0;
        else if (d == Difficulty.EASY) raw = Math.min(raw / 2 + 1, raw);
        else if (d == Difficulty.HARD) raw *= 1.5f;
        float armor = e.getArmor();
        float tough = (float) e.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float f = 2 + tough / 4;
        float g = MathHelper.clamp(armor - raw / f, armor * 0.2f, 20f);
        raw *= 1 - g / 25f;
        raw *= 1 - epf(e) / 25f;
        StatusEffectInstance r = e.getStatusEffect(StatusEffects.RESISTANCE);
        if (r != null) raw *= Math.max(0, 1 - 0.2f * (r.getAmplifier() + 1));
        return Math.max(0, raw);
    }

    /** Velocity an explosion at c would add to e. */
    public static Vec3d knockback(Vec3d c, LivingEntity e) {
        double dist = Math.sqrt(e.squaredDistanceTo(c)) / (POWER * 2);
        if (dist > 1) return Vec3d.ZERO;
        Vec3d dir = new Vec3d(e.getX() - c.x, e.getEyeY() - c.y, e.getZ() - c.z);
        double len = dir.length();
        if (len < 1e-6) return Vec3d.ZERO;
        double imp = (1 - dist) * exposure(c, e) * Math.max(0, 1 - blastLevels(e) * 0.15);
        return dir.multiply(imp / len);
    }
}
