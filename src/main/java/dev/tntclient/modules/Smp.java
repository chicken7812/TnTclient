package dev.tntclient.modules;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;
import java.util.regex.Pattern;

/** Category 5: SMP Utility (modules 41-50). */
public final class Smp {
    private Smp() {}

    // 41
    public static class HotbarTntRefill extends Module {
        public HotbarTntRefill() { super("Hotbar TNT Refill", "Highlights spare TNT stacks when your hotbar has no TNT", Category.SMP); }
        private static boolean hotbarEmpty() {
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).isOf(Items.TNT)) return false;
            return true;
        }
        @Override public int slotColor(Slot slot, ItemStack s) {
            return s.isOf(Items.TNT) && slot.inventory == mc.player.getInventory() && slot.getIndex() >= 9 && slot.getIndex() < 36 && hotbarEmpty() ? 0xFFFFD040 : 0;
        }
        @Override public void hud(DrawContext c, float dt) {
            if (hotbarEmpty() && U.count(s -> s.isOf(Items.TNT)) > 0) U.crosshairText(c, "HOTBAR OUT OF TNT - REFILL FROM INVENTORY", 0xFFFFD040);
        }
    }

    // 42
    public static class KitRestockChecker extends Module {
        public KitRestockChecker() { super("Kit Restock Checker", "Inventory vs. your TNT PvP kit checklist (edit 'kit' in default.json)", Category.SMP); hud(6, 134, 120, 96); }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            int row = 0;
            for (var e : ConfigManager.data.kit.entrySet()) {
                if (row >= 8) break;
                Item it = Registries.ITEM.get(Identifier.of(e.getKey()));
                int have = U.count(s -> s.isOf(it)), need = e.getValue();
                String name = it.getName().getString();
                if (name.length() > 14) name = name.substring(0, 13) + ".";
                Theme.text(c, name, x + 5, y + 4 + row * 11, have >= need ? 0xFF55FF77 : have > 0 ? 0xFFFFD040 : 0xFFFF3B3B);
                String cnt = have + "/" + need;
                Theme.text(c, cnt, x + hudW - 5 - Theme.w(cnt), y + 4 + row * 11, 0xFFE0E0EA);
                row++;
            }
        }
    }

    // 43
    public static class AntiTrapRedstoneESP extends Module {
        private record Hit(BlockPos pos, int col) {}
        private List<Hit> hits = List.of();
        public AntiTrapRedstoneESP() { super("Anti-Trap Redstone ESP", "Highlights plates, tripwires, sculk, observers and redstone within 12 blocks", Category.SMP); }
        private static int classify(BlockState s) {
            if (s.isIn(BlockTags.PRESSURE_PLATES) || s.isOf(Blocks.TRIPWIRE) || s.isOf(Blocks.TRIPWIRE_HOOK)
                    || s.isOf(Blocks.SCULK_SENSOR) || s.isOf(Blocks.CALIBRATED_SCULK_SENSOR)) return 0xFFFF3B3B;
            if (s.isOf(Blocks.DISPENSER) || s.isOf(Blocks.DROPPER) || s.isOf(Blocks.OBSERVER) || s.isOf(Blocks.PISTON) || s.isOf(Blocks.STICKY_PISTON)) return 0xFFFFA030;
            if (s.isOf(Blocks.REDSTONE_WIRE) || s.isOf(Blocks.REPEATER) || s.isOf(Blocks.COMPARATOR) || s.isOf(Blocks.REDSTONE_BLOCK) || s.isOf(Blocks.TARGET)) return 0xFFB0B0C0;
            return 0;
        }
        @Override public void tick() {
            if (mc.player.age % 20 != 0) return;
            List<Hit> out = new ArrayList<>();
            for (BlockPos p : U.scan(mc.player.getBlockPos(), 12, s -> classify(s) != 0, 250)) out.add(new Hit(p, classify(mc.world.getBlockState(p))));
            hits = out;
        }
        @Override public void render3D(Render3D r) {
            for (Hit h : hits) r.box(new Box(h.pos()).expand(-0.02), h.col());
        }
    }

    // 44
    public static class DispenserTrapAlert extends Module {
        private final Set<Long> fired = new HashSet<>();
        private final Set<Integer> seen = new HashSet<>();
        private String alert = ""; private int alertTicks;
        public DispenserTrapAlert() { super("Dispenser Trap Alert", "Alerts when a dispenser fires or TNT primes behind a wall within 8 blocks", Category.SMP); }
        private void raise(String s) { alert = s; alertTicks = 60; U.ping(0.5f); }
        @Override public void tick() {
            if (alertTicks > 0) alertTicks--;
            if (mc.player.age % 2 == 0) {
                Set<Long> now = new HashSet<>();
                for (BlockPos p : U.scan(mc.player.getBlockPos(), 8, s -> s.isOf(Blocks.DISPENSER) && s.get(Properties.TRIGGERED), 12)) {
                    now.add(p.asLong());
                    if (fired.add(p.asLong())) raise(String.format("DISPENSER FIRED (%.1fm)", Math.sqrt(mc.player.getBlockPos().getSquaredDistance(p))));
                }
                fired.retainAll(now);
            }
            if (BlastMath.tnt.isEmpty()) { seen.clear(); return; }
            for (TntEntity t : BlastMath.tnt) {
                if (t.squaredDistanceTo(mc.player) > 64 || !seen.add(t.getId())) continue;
                HitResult h = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), t.getEntityPos().add(0, 0.5, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                if (h.getType() == HitResult.Type.BLOCK) raise(String.format("HIDDEN TNT PRIMED (%.1fm)", t.distanceTo(mc.player)));
            }
        }
        @Override public void hud(DrawContext c, float dt) {
            if (alertTicks <= 0) return;
            Theme.textC(c, "\u26A0 " + alert, c.getScaledWindowWidth() / 2, 40, alertTicks % 10 < 5 ? 0xFFFF3B3B : 0xFFFFD040);
        }
    }

    // 45
    public static class PotionTimerCue extends Module {
        public PotionTimerCue() { super("Potion Timer & Cue", "Fire Resistance / Speed / Strength timers; flash under 10s", Category.SMP); hud(330, 6, 110, 40); }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            var effs = List.of(StatusEffects.FIRE_RESISTANCE, StatusEffects.SPEED, StatusEffects.STRENGTH);
            var names = List.of("Fire Res", "Speed", "Strength");
            int row = 0;
            for (int i = 0; i < effs.size(); i++) {
                StatusEffectInstance e = mc.player.getStatusEffect(effs.get(i));
                String t = "-"; int col = 0xFF606070;
                if (e != null) {
                    int s = e.isInfinite() ? -1 : e.getDuration() / 20;
                    t = s < 0 ? "inf" : String.format("%d:%02d", s / 60, s % 60);
                    col = (s >= 0 && s < 10 && (System.currentTimeMillis() / 250) % 2 == 0) ? 0xFFFF3B3B : 0xFF55FF77;
                }
                Theme.text(c, names.get(i), x + 5, y + 4 + row * 11, 0xFFE0E0EA);
                Theme.text(c, t, x + hudW - 5 - Theme.w(t), y + 4 + row * 11, col);
                row++;
            }
        }
    }

    // 46
    public static class GappleCounter extends Module {
        public GappleCounter() { super("Gapple Counter", "Golden / Enchanted Golden Apples and absorption hearts", Category.SMP); hud(330, 50, 110, 28); }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            Theme.text(c, "Gapples: " + U.count(s -> s.isOf(Items.GOLDEN_APPLE)) + "  Notch: " + U.count(s -> s.isOf(Items.ENCHANTED_GOLDEN_APPLE)), x + 5, y + 4, 0xFFFFD040);
            Theme.text(c, String.format("Absorption: %.1f hearts", mc.player.getAbsorptionAmount() / 2f), x + 5, y + 16, 0xFFE0E0EA);
        }
    }

    // 47
    public static class LootVacuumFilter extends Module {
        private List<ItemEntity> loot = List.of();
        public LootVacuumFilter() { super("Loot Vacuum Filter", "Highlights dropped Totems, Netherite armor, TNT and Pearls", Category.SMP); }
        private static boolean wanted(ItemStack s) {
            return s.isOf(Items.TOTEM_OF_UNDYING) || s.isOf(Items.TNT) || s.isOf(Items.ENDER_PEARL)
                    || s.isOf(Items.NETHERITE_HELMET) || s.isOf(Items.NETHERITE_CHESTPLATE) || s.isOf(Items.NETHERITE_LEGGINGS) || s.isOf(Items.NETHERITE_BOOTS);
        }
        @Override public void tick() {
            if (mc.player.age % 5 == 0) loot = mc.world.getEntitiesByClass(ItemEntity.class, mc.player.getBoundingBox().expand(48), e -> wanted(e.getStack()));
        }
        @Override public void render3D(Render3D r) {
            for (ItemEntity e : loot) { Box b = U.box(e).expand(0.1); r.box(b, 0xFFFFD040); r.fill(b, 0x30FFD040); }
        }
        @Override public void hud(DrawContext c, float dt) {
            for (ItemEntity e : loot)
                Render3D.label(c, U.pos(e).add(0, 0.7, 0), e.getStack().getName().getString() + (e.getStack().getCount() > 1 ? " x" + e.getStack().getCount() : ""), 0xFFFFD040);
        }
    }

    // 48
    public static class SessionKillTracker extends Module {
        private static int kills, deaths;
        private boolean wasDead;
        private static final String[] DEATH_WORDS = {" was ", " fell ", " burned", " drowned", " died", " blew up", " hit the ground", " tried to", " withered", " starved", " suffocated", " went up in flames", " walked into", " experienced", " discovered", " froze", " didn't want"};
        public SessionKillTracker() { super("Session Kill Tracker", "Session kills, deaths, K/D and enemy totem pops", Category.SMP); hud(330, 82, 120, 40); }
        public static void onMessage(String s) {
            if (U.mc.player == null || !ModuleManager.on(SessionKillTracker.class)) return;
            String me = U.mc.getSession().getUsername();
            if (!s.startsWith(me + " ") && Pattern.compile("\\b(by|using|whilst fighting|trying to escape) " + Pattern.quote(me) + "\\b").matcher(s).find()) kills++;
        }
        @Override public void tick() {
            boolean dead = mc.player.getHealth() <= 0;
            if (dead && !wasDead) deaths++;
            wasDead = dead;
        }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            Theme.text(c, "Kills " + kills + "  Deaths " + deaths, x + 5, y + 4, 0xFFE0E0EA);
            Theme.text(c, String.format("K/D %.2f", deaths == 0 ? (double) kills : (double) kills / deaths), x + 5, y + 16, 0xFF55FF77);
            Theme.text(c, "Enemy pops " + Defense.TotemPopCounter.enemyPops, x + 5, y + 28, 0xFFFFD040);
        }
    }

    // 49
    public static class ConfigProfileSwitcher extends Module {
        private static final String[] PROFILES = {"Arena", "SMP", "Nether"};
        public ConfigProfileSwitcher() { super("Config Profile Switcher", "Keybind cycles named JSON presets: Arena / SMP / Nether", Category.SMP); hud(6, 236, 120, 16); }
        @Override public void onKeyPress() {
            ConfigManager.saveProfile(ConfigManager.data.profile);
            int i = Arrays.asList(PROFILES).indexOf(ConfigManager.data.profile);
            String next = PROFILES[(i + 1) % PROFILES.length];
            boolean existed = ConfigManager.loadProfile(next);
            if (mc.inGameHud != null)
                mc.inGameHud.getChatHud().addMessage(Text.literal("\u00A7c[TNT] \u00A7fProfile: \u00A7e" + next + (existed ? "" : " (new)")));
        }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            Theme.text(c, "Profile: " + ConfigManager.data.profile, x + 5, y + 4, 0xFFE0E0EA);
        }
    }

    // 50
    public static class AntiCheatSafeMode extends Module {
        public AntiCheatSafeMode() { super("Anti-Cheat Safe Mode", "Master switch: disables everything except passive HUD / ESP modules", Category.SMP); }
    }
}
