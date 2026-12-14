# TNT Client (tntclient) - Fabric 1.21.11

Client-side visual / HUD / math helpers for SMP block-TNT PvP. No packets, no automation, no reach/hitbox changes.

## Build
Requires JDK 21 and Gradle 9.2+ (Loom 1.14).
    gradle wrapper --gradle-version 9.2.1
    ./gradlew build
Jar: build/libs/tntclient-1.0.1.jar (drop into mods/ with Fabric API 0.141.1+1.21.11).

## Use
- RSHIFT: ClickGUI (left-click toggle, right-click a row to bind a key, ESC clears, type to search).
- "HUD Layout Editor" row key (bind one in the ClickGUI) opens the drag/snap editor.
- Config: .minecraft/config/tntclient/default.json (profiles: arena.json, smp.json, nether.json). Edit "kit" for the checklist.
- /tntwp add|remove|list <name> for waypoints. ALT = freelook, C = zoom.
- Modules marked * in the GUI (Fire Charge guard, Low Fire/No-Smoke, Fullbright, Freelook, Zoom) are disabled by Anti-Cheat Safe Mode.

## Files
Core: TNTClient, Module, ModuleManager, ConfigManager, BlastMath, Render3D, Theme, U
GUI: gui/ClickGuiScreen, gui/HudEditorScreen
Modules: modules/{Ignition,Blast,Defense,Movement,Smp,Visuals} (10 module classes each, nested)
Mixins: GameRenderer (zoom), InGameOverlayRenderer (low fire), ParticleManager (no smoke), Entity+Camera (freelook),
        ClientPlayNetworkHandler (totem pop / shield break), SimpleOption + HandledScreen accessors

## 1.21.11 port notes
- ESP/world rendering now goes through vanilla gizmos (ignoreOcclusion) submitted on WorldRenderEvents.BEFORE_DEBUG_RENDER.
- Versions in gradle.properties should be confirmed at https://fabricmc.net/develop (1.21.11 is the last Yarn release).
- Ported without a compile; expect to fix small mapping nits on first build.
