package dev.tntclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

/** Base class for every TNT Client module. */
public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    public final String name, desc;
    public final Category category;
    public boolean enabled;
    /** false = touches input / camera / rendering state; disabled by Anti-Cheat Safe Mode. */
    public boolean passive = true;
    public boolean keyDown;
    public int key = -1;

    public boolean hasHud;
    public float hudX, hudY;
    public int hudW, hudH;

    protected Module(String name, String desc, Category category) {
        this.name = name;
        this.desc = desc;
        this.category = category;
    }

    protected Module hud(float x, float y, int w, int h) {
        hasHud = true; hudX = x; hudY = y; hudW = w; hudH = h;
        return this;
    }

    protected Module intrusive() { passive = false; return this; }

    public boolean active() { return enabled && (passive || !ModuleManager.safeMode()); }

    public void setEnabled(boolean v) {
        if (v == enabled) return;
        enabled = v;
        if (v) onEnable(); else onDisable();
        ConfigManager.dirty();
    }

    public void toggle() { setEnabled(!enabled); }
    public void onKeyPress() { toggle(); }

    public void onEnable() {}
    public void onDisable() {}
    public void onShutdown() {}
    public void tick() {}
    public void render3D(Render3D r) {}
    public void hud(DrawContext c, float dt) {}

    /** ARGB highlight for a hotbar slot (0 = none). */
    public int hotbarColor(int slot, ItemStack s) { return 0; }
    /** ARGB highlight for a slot in an open container screen (0 = none). */
    public int slotColor(Slot slot, ItemStack s) { return 0; }
}
