package dev.tntclient;

public enum Category {
    IGNITION("Ignition & Place"),
    BLAST("Blast Physics"),
    DEFENSE("Defense & Tank"),
    MOVEMENT("Movement"),
    SMP("SMP Utility"),
    VISUALS("Visuals & HUD");

    public final String label;
    Category(String label) { this.label = label; }
}
