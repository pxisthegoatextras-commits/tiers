package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Freezes a player: can't move, attack, or interact, screen goes black, and they hear beeping.
 * Used by S-tier's shield-stun finisher.
 */
public class FreezeManager implements Listener {

    private final JavaPlugin plugin;
    private final Map<UUID, Long> frozenUntil = new HashMap<>();

    public FreezeManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isFrozen(Player p) {
        Long until = frozenUntil.get(p.getUniqueId());
        return until != null && System.currentTimeMillis() < until;
    }

    public void freeze(Player victim, int ticks) {
        UUID id = victim.getUniqueId();
        frozenUntil.put(id, System.currentTimeMillis() + ticks * 50L);

        // Black screen
        victim.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 0, false, false, false));
        victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0, false, false, false));
        victim.setVelocity(new Vector(0, 0, 0));
        victim.sendActionBar(Component.text("YOU ARE FROZEN", NamedTextColor.RED));

        // Beeping: every 0.5s, then rapid beeps for the final second
        new BukkitRunnable() {
            int elapsed = 0;

            @Override
            public void run() {
                if (!victim.isOnline() || !isFrozen(victim)) {
                    cancel();
                    return;
                }
                boolean finalSecond = elapsed >= ticks - 20;
                if (elapsed % 10 == 0 || finalSecond) {
                    victim.playSound(victim.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2f);
                }
                elapsed += 5;
                if (elapsed >= ticks) {
                    frozenUntil.remove(id);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    // ---------- Freeze enforcement ----------

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!isFrozen(e.getPlayer())) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;
        if (from.getX() == to.getX() && from.getZ() == to.getZ() && to.getY() <= from.getY()) return;

        // Block walking/jumping, but allow falling and looking around
        double y = Math.min(to.getY(), from.getY());
        e.setTo(new Location(from.getWorld(), from.getX(), y, from.getZ(), to.getYaw(), to.getPitch()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && isFrozen(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (isFrozen(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        frozenUntil.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        frozenUntil.remove(e.getEntity().getUniqueId());
    }
}
