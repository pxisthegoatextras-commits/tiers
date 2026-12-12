package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class AbilityListener implements Listener {

    // ====== TWEAK THESE TO BALANCE ======
    // F - Last Stand
    private static final double F_HEALTH_THRESHOLD = 6.0;      // 3 hearts
    private static final long   F_COOLDOWN_MS = 45_000;
    private static final int    F_REGEN_TICKS = 100;           // 5s
    private static final int    F_REGEN_AMPLIFIER = 1;         // Regen II

    // D - Adrenaline
    private static final double D_CHANCE = 0.30;
    private static final int    D_SPEED_TICKS = 100;           // 5s

    // C - Featherfall
    private static final double C_FALL_MULTIPLIER = 0.5;

    // B - Bloodlust
    private static final int    B_HITS_NEEDED = 5;
    private static final long   B_RESET_MS = 4_000;            // counter resets if you stop hitting
    private static final double B_BONUS_MULTIPLIER = 1.5;

    // A - Vampiric Crits
    private static final double A_HEAL_AMOUNT = 3.0;           // 1.5 hearts
    private static final long   A_COOLDOWN_MS = 3_000;

    // S - Combo Strength + Shield Breaker
    private static final int    S_COMBO_HITS = 5;
    private static final long   S_COMBO_WINDOW_MS = 3_000;     // max gap between hits to keep the combo
    private static final int    S_STRENGTH_TICKS = 140;        // 7s
    private static final long   S_STRENGTH_MS = 7_000;
    private static final int    S_STRENGTH_AMPLIFIER = 2;      // Strength III
    private static final long   S_RECHARGE_MS = 20_000;        // after Strength ends

    private static final int    S_STUNS_NEEDED = 6;            // shield stuns on the same target
    private static final long   S_STUN_WINDOW_MS = 20_000;     // stun count resets if you stall
    private static final int    S_FREEZE_TICKS = 100;          // 5s
    private static final long   S_FREEZE_COOLDOWN_MS = 30_000; // after a freeze is triggered
    // =====================================

    private final RankManager ranks;
    private final InvisManager invis;
    private final ActiveAbilities actives;
    private final FreezeManager freeze;

    private final Map<UUID, Integer> hitCounter = new HashMap<>();
    private final Map<UUID, Long> lastHit = new HashMap<>();
    private final Map<UUID, Integer> comboCount = new HashMap<>();
    private final Map<UUID, Long> lastComboHit = new HashMap<>();
    private final Map<UUID, Long> strengthUntil = new HashMap<>();
    private final Map<UUID, Long> strengthReadyAt = new HashMap<>();
    private final Map<String, Integer> stunCount = new HashMap<>();   // key = attacker:victim
    private final Map<String, Long> lastStun = new HashMap<>();
    private final Map<UUID, Long> freezeReadyAt = new HashMap<>();
    private final Map<String, Long> cooldownByKey = new HashMap<>();

    public AbilityListener(RankManager ranks, InvisManager invis, ActiveAbilities actives, FreezeManager freeze) {
        this.ranks = ranks;
        this.invis = invis;
        this.actives = actives;
        this.freeze = freeze;
    }

    // ---------- Attacker abilities (B, A, S) ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (actives.isDealingAbilityDamage()) return; // active abilities don't feed passives
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity)) return;

        Rank rank = ranks.get(player);
        if (rank == null) return;

        UUID id = player.getUniqueId();
        boolean crit = isCrit(player);
        long now = System.currentTimeMillis();

        switch (rank) {
            case B -> {
                Long last = lastHit.get(id);
                if (last != null && now - last > B_RESET_MS) hitCounter.put(id, 0);
                lastHit.put(id, now);

                int hits = hitCounter.merge(id, 1, Integer::sum);
                if (hits >= B_HITS_NEEDED) {
                    hitCounter.put(id, 0);
                    event.setDamage(event.getDamage() * B_BONUS_MULTIPLIER);
                    player.sendActionBar(Component.text("BLOODLUST! +50% damage", NamedTextColor.AQUA));
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1f, 0.8f);
                    event.getEntity().getWorld().spawnParticle(Particle.DAMAGE_INDICATOR,
                            event.getEntity().getLocation().add(0, 1, 0), 8, 0.3, 0.3, 0.3);
                } else {
                    player.sendActionBar(Component.text("Bloodlust: " + hits + "/" + B_HITS_NEEDED,
                            NamedTextColor.DARK_AQUA));
                }
            }

            case A -> {
                if (crit && offCooldown(id, "A", now, A_COOLDOWN_MS)) {
                    double max = player.getAttribute(Attribute.MAX_HEALTH).getValue();
                    player.setHealth(Math.min(max, player.getHealth() + A_HEAL_AMOUNT));
                    player.getWorld().spawnParticle(Particle.HEART,
                            player.getLocation().add(0, 2, 0), 5, 0.3, 0.2, 0.3);
                    player.sendActionBar(Component.text("Vampiric Crit! +1.5 hearts", NamedTextColor.LIGHT_PURPLE));
                }
            }

            case S -> {
                // Attacking breaks invisibility for a few seconds (see InvisManager)
                invis.revealOnAttack(player);

                // --- Shield Breaker: 6 shield stuns on the same target = freeze ---
                if (event.getEntity() instanceof Player victim && victim.isBlocking() && isAxe(player)) {
                    handleShieldStun(player, victim, now);
                }

                // --- Combo Strength: 5-hit combo = Strength III for 7s ---
                if (now < strengthUntil.getOrDefault(id, 0L)) {
                    // Strength is active, nothing to count
                } else if (now >= strengthReadyAt.getOrDefault(id, 0L)) {
                    Long last = lastComboHit.get(id);
                    if (last != null && now - last > S_COMBO_WINDOW_MS) comboCount.put(id, 0);
                    lastComboHit.put(id, now);

                    int hits = comboCount.merge(id, 1, Integer::sum);
                    if (hits >= S_COMBO_HITS) {
                        comboCount.put(id, 0);
                        strengthUntil.put(id, now + S_STRENGTH_MS);
                        strengthReadyAt.put(id, now + S_STRENGTH_MS + S_RECHARGE_MS);
                        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH,
                                S_STRENGTH_TICKS, S_STRENGTH_AMPLIFIER));
                        player.sendActionBar(Component.text("5-HIT COMBO! Strength III for 7s", NamedTextColor.GOLD));
                        player.playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 0.7f);
                        player.getWorld().spawnParticle(Particle.FLAME,
                                player.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
                    } else {
                        player.sendActionBar(Component.text("Combo: " + hits + "/" + S_COMBO_HITS,
                                NamedTextColor.YELLOW));
                    }
                }
            }

            default -> { }
        }
    }

    // ---------- Defender abilities (F, D) ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        Rank rank = ranks.get(player);
        if (rank == null) return;

        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();

        if (rank == Rank.F) {
            double healthAfter = player.getHealth() - event.getFinalDamage();
            if (healthAfter > 0 && healthAfter <= F_HEALTH_THRESHOLD
                    && offCooldown(id, "F", now, F_COOLDOWN_MS)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,
                        F_REGEN_TICKS, F_REGEN_AMPLIFIER));
                player.sendActionBar(Component.text("Last Stand! Regeneration II", NamedTextColor.GRAY));
                player.playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 1f, 1f);
            }
        } else if (rank == Rank.C) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                event.setDamage(event.getDamage() * C_FALL_MULTIPLIER);
            }
        } else if (rank == Rank.D) {
            if (ThreadLocalRandom.current().nextDouble() < D_CHANCE) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, D_SPEED_TICKS, 0));
                player.sendActionBar(Component.text("Adrenaline! Speed boost", NamedTextColor.GREEN));
            }
        }
    }

    // ---------- Helpers ----------

    /** Vanilla-style crit check: falling, not on ground, not sprinting, full charge, etc. */
    private boolean isCrit(Player p) {
        return p.getFallDistance() > 0.0F
                && !p.isOnGround()
                && !p.isClimbing()
                && !p.isInWater()
                && !p.isSprinting()
                && !p.isInsideVehicle()
                && !p.hasPotionEffect(PotionEffectType.BLINDNESS)
                && p.getAttackCooldown() >= 0.9F;
    }

    private boolean isAxe(Player p) {
        return Tag.ITEMS_AXES.isTagged(p.getInventory().getItemInMainHand().getType());
    }

    /** Counts shield stuns (axe hit on a blocking player). 6 on the same target = freeze. */
    private void handleShieldStun(Player attacker, Player victim, long now) {
        UUID a = attacker.getUniqueId();
        if (now < freezeReadyAt.getOrDefault(a, 0L)) return; // freeze is on cooldown

        String key = a + ":" + victim.getUniqueId();
        Long last = lastStun.get(key);
        if (last != null && now - last > S_STUN_WINDOW_MS) stunCount.put(key, 0);
        lastStun.put(key, now);

        int stuns = stunCount.merge(key, 1, Integer::sum);
        if (stuns >= S_STUNS_NEEDED) {
            stunCount.remove(key);
            lastStun.remove(key);
            freezeReadyAt.put(a, now + S_FREEZE_TICKS * 50L + S_FREEZE_COOLDOWN_MS);
            freeze.freeze(victim, S_FREEZE_TICKS);
            attacker.sendActionBar(Component.text(victim.getName() + " is FROZEN!", NamedTextColor.GOLD));
            attacker.playSound(attacker.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
        } else {
            attacker.sendActionBar(Component.text("Shield stuns: " + stuns + "/" + S_STUNS_NEEDED,
                    NamedTextColor.YELLOW));
        }
    }

    /** Returns true (and starts the cooldown) if the ability is ready. */
    private boolean offCooldown(UUID id, String abilityKey, long now, long cooldownMs) {
        String key = id + ":" + abilityKey;
        Long last = cooldownByKey.get(key);
        if (last != null && now - last < cooldownMs) return false;
        cooldownByKey.put(key, now);
        return true;
    }

    private void clearState(Player p) {
        UUID id = p.getUniqueId();
        hitCounter.remove(id);
        lastHit.remove(id);
        comboCount.remove(id);
        lastComboHit.remove(id);
        strengthUntil.remove(id);
        strengthReadyAt.remove(id);
        freezeReadyAt.remove(id);
        stunCount.keySet().removeIf(k -> k.startsWith(id.toString()));
        lastStun.keySet().removeIf(k -> k.startsWith(id.toString()));
        cooldownByKey.keySet().removeIf(k -> k.startsWith(id.toString()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clearState(event.getPlayer());
        invis.disable(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        // Potion effects are wiped on death, so reset the invis toggle too
        invis.disable(event.getEntity());
    }
}
