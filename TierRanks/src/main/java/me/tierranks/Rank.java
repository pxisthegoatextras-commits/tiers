package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

public enum Rank {
    F(NamedTextColor.GRAY,
            "Last Stand", "Drop below 3 hearts: Regeneration II for 5s (45s cooldown)",
            "Iron Will", "Resistance I + Absorption for 8s (60s cooldown)"),
    D(NamedTextColor.GREEN,
            "Adrenaline", "30% chance to gain Speed I for 5s when you take damage",
            "Dash", "Launch yourself forward (12s cooldown)"),
    C(NamedTextColor.YELLOW,
            "Featherfall", "Take 50% less fall damage",
            "Shrink", "Shrink to half size for 10s with Speed I - harder to hit (30s cooldown)"),
    B(NamedTextColor.AQUA,
            "Bloodlust", "Every 5th hit (within 4s of each other) deals +50% damage",
            "Shockwave", "Blast nearby enemies away for 2.5 hearts of damage (25s cooldown)"),
    A(NamedTextColor.LIGHT_PURPLE,
            "Vampiric Crits", "12 hearts (2 extra). Critical hits heal you 1.5 hearts (3s cooldown)",
            "Blink", "Teleport up to 8 blocks where you look (20s cooldown)"),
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

    public NamedTextColor color() { return color; }
    public String abilityName() { return abilityName; }
    public String description() { return description; }
    public String activeName() { return activeName; }
    public String activeDescription() { return activeDescription; }

    /** e.g. a bold coloured "[S]" tag */
    public Component tag() {
        return Component.text("[" + name() + "]", color, TextDecoration.BOLD);
    }

    public static Rank fromString(String s) {
        if (s == null) return null;
        try {
            return valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
