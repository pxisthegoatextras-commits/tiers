package me.tierranks;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles S-tier's toggleable, unlimited invisibility.
 */
public class InvisManager {

    // ====== TWEAK ======
    /** How long you are visible after attacking. Set to 0 to disable this fairness rule. */
    public static final long REVEAL_AFTER_ATTACK_MS = 3_000;
    // ===================

    private final JavaPlugin plugin;
    private final Set<UUID> enabled = new HashSet<>();
    private final Map<UUID, Long> revealedUntil = new HashMap<>();

    public InvisManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled(Player p) {
        return enabled.contains(p.getUniqueId());
    }

    public void enable(Player p) {
        enabled.add(p.getUniqueId());
        applyEffect(p);
    }

    public void disable(Player p) {
        if (enabled.remove(p.getUniqueId())) {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
        }
        revealedUntil.remove(p.getUniqueId());
    }

    /** Called when an invisible S-tier attacks: they flicker into view for a few seconds. */
    public void revealOnAttack(Player p) {
        if (REVEAL_AFTER_ATTACK_MS <= 0 || !isEnabled(p)) return;

        UUID id = p.getUniqueId();
        long until = System.currentTimeMillis() + REVEAL_AFTER_ATTACK_MS;
        revealedUntil.put(id, until);
        p.removePotionEffect(PotionEffectType.INVISIBILITY);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            // only re-hide if no newer attack extended the reveal, and it's still toggled on
            if (p.isOnline() && enabled.contains(id)
                    && System.currentTimeMillis() >= revealedUntil.getOrDefault(id, 0L)) {
                applyEffect(p);
            }
        }, REVEAL_AFTER_ATTACK_MS / 50 + 1);
    }

    private void applyEffect(Player p) {
        // infinite duration, no swirly particles, icon shown so you know it's on
        p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                PotionEffect.INFINITE_DURATION, 0, false, false, true));
    }
}
