package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

public enum Rank {
    NONE(NamedTextColor.GRAY,
            "None", "No abilities",
            "None", "No active ability"),
    F(NamedTextColor.GRAY,
            "Last Stand", "Drop below 2 hearts: Regeneration I for 3s (90s cooldown)",
            "Iron Will", "Resistance I + Absorption for 5s (120s cooldown)"),
    D(NamedTextColor.GREEN,
            "Adrenaline", "30% chance to gain Speed I for 5s when you take damage",
            "Dash", "Launch yourself forward (12s cooldown)"),
    C(NamedTextColor.YELLOW,
            "Featherfall", "Take 50% less fall damage",
            "Shrink", "Shrink to half size for 10s with Speed I - harder to hit (30s cooldown)"),
    B(NamedTextColor.AQUA,
            "Bloodlust", "Every 7th hit (within 3s of each other) deals +30% damage",
            "Shockwave", "Blast nearby enemies away for 2.5 hearts of damage (25s cooldown)"),
    A(NamedTextColor.LIGHT_PURPLE,
            "Vampiric Crits", "12 hearts (2 extra). Critical hits heal you 1.5 hearts (20s cooldown)",
            "Blink", "Teleport up to 5 blocks where you look (30s cooldown)"),
    S(NamedTextColor.GOLD,
            "Combo Rush", "5-hit combo = Strength III for 7s (20s recharge). 6 axe shield stuns on one target = frozen for 5s (black screen + beeping, 30s cooldown). Plus /control invis for unlimited invisibility",
            "Thunder Smite", "Strike the target you're looking at (25 blocks) with lightning for 4 hearts (30s cooldown)");

    private final NamedTextColor color;
    private final String abilityName;
    private final String description;
    private final String activeName;
    private final String activeDescription;

    Rank(NamedTextColor color, String abilityName, String description,
         String activeName, String activeDescription) {
        this.color = color;
        this.abilityName = abilityName;
        this.description = description;
        this.activeName = activeName;
        this.activeDescription = activeDescription;
    }

    /** Name shown in tags/messages: "?" for the no-rank tier, otherwise F/D/C/B/A/S. */
    public String display() { return this == NONE ? "?" : name(); }

    public NamedTextColor color() { return color; }
    public String abilityName() { return abilityName; }
    public String description() { return description; }
    public String activeName() { return activeName; }
    public String activeDescription() { return activeDescription; }

    /** e.g. a bold coloured "[S]" tag */
    public Component tag() {
        return Component.text("[" + display() + "]", color, TextDecoration.BOLD);
    }

    public static Rank fromString(String s) {
        if (s == null) return null;
        if (s.equals("?") || s.equalsIgnoreCase("none") || s.equalsIgnoreCase("unranked")) return NONE;
        try {
            return valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
