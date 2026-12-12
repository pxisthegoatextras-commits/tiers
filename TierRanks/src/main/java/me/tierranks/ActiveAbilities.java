package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Active abilities. Press F (swap-hands key) or use /ability.
 */
public class ActiveAbilities implements Listener {

    // ====== TWEAK THESE TO BALANCE ======
    private static final long F_COOLDOWN_MS = 120_000;
    private static final int  F_TICKS = 100;                  // 5s

    private static final long D_COOLDOWN_MS = 12_000;
    private static final double D_DASH_POWER = 1.5;

    private static final long B_COOLDOWN_MS = 25_000;
    private static final double B_RADIUS = 5.0;
    private static final double B_DAMAGE = 5.0;               // 2.5 hearts

    private static final long A_COOLDOWN_MS = 30_000;
    private static final double A_BLINK_DISTANCE = 5.0;

    private static final long S_COOLDOWN_MS = 30_000;
    private static final double S_RANGE = 25.0;
    private static final double S_DAMAGE = 8.0;               // 4 hearts

    private static final long C_COOLDOWN_MS = 30_000;
    private static final long C_DURATION_MS = 10_000;
    private static final double C_SCALE = 0.5;
    // =====================================

    private final JavaPlugin plugin;
    private final RankManager ranks;
    private final InvisManager invis;
    private final Map<UUID, Long> lastUsed = new HashMap<>();
    private final Map<UUID, Long> shrunkUntil = new HashMap<>();

    /** True while an ability is dealing damage, so passives (Bloodlust, Overdrive...) ignore it. */
    private boolean dealingAbilityDamage = false;

    public ActiveAbilities(JavaPlugin plugin, RankManager ranks, InvisManager invis) {
        this.plugin = plugin;
        this.ranks = ranks;
        this.invis = invis;
    }

    public boolean isDealingAbilityDamage() {
        return dealingAbilityDamage;
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player p = event.getPlayer();
        if (ranks.get(p) == Rank.NONE) return; // unranked players swap hands normally
        event.setCancelled(true);
        use(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastUsed.remove(event.getPlayer().getUniqueId());
        unshrink(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        unshrink(event.getEntity());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Safety net: if the server crashed mid-shrink, a C-tier player could be stuck small
        Player p = event.getPlayer();
        AttributeInstance scale = p.getAttribute(Attribute.SCALE);
        if (ranks.get(p) == Rank.C && scale != null && scale.getBaseValue() != 1.0) {
            scale.setBaseValue(1.0);
        }
    }

    public void use(Player p) {
        Rank rank = ranks.get(p);
        if (rank == Rank.NONE) {
            p.sendMessage(Component.text("Rank ? has no abilities.", NamedTextColor.RED));
            return;
        }

        long now = System.currentTimeMillis();
        long cooldown = cooldownFor(rank);
        long last = lastUsed.getOrDefault(p.getUniqueId(), 0L);
        if (now - last < cooldown) {
            long secs = (cooldown - (now - last) + 999) / 1000;
            p.sendActionBar(Component.text(rank.activeName() + " recharging: " + secs + "s", NamedTextColor.RED));
            return;
        }

        boolean used = switch (rank) {
            case NONE -> false;
            case F -> ironWill(p);
            case D -> dash(p);
            case C -> shrink(p);
            case B -> shockwave(p);
            case A -> blink(p);
            case S -> thunderSmite(p);
        };

        if (used) {
            lastUsed.put(p.getUniqueId(), now);
            p.sendActionBar(Component.text(rank.activeName().toUpperCase() + "!", rank.color()));
        }
    }

    private long cooldownFor(Rank rank) {
        return switch (rank) {
            case NONE -> 0L;
            case F -> F_COOLDOWN_MS;
            case D -> D_COOLDOWN_MS;
            case C -> C_COOLDOWN_MS;
            case B -> B_COOLDOWN_MS;
            case A -> A_COOLDOWN_MS;
            case S -> S_COOLDOWN_MS;
        };
    }

    // ---------- F: Iron Will ----------
    private boolean ironWill(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, F_TICKS, 0));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, F_TICKS, 0));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.8f);
        p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0.1);
        return true;
    }

    // ---------- D: Dash ----------
    private boolean dash(Player p) {
        Vector v = p.getLocation().getDirection();
        v.setY(Math.max(v.getY() * 0.4, 0.25));
        v.normalize().multiply(D_DASH_POWER);
        p.setVelocity(v);
        p.setFallDistance(0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.2f);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 20, 0.3, 0.2, 0.3, 0.05);
        return true;
    }

    // ---------- B: Shockwave ----------
    private boolean shockwave(Player p) {
        int hit = 0;
        for (Entity e : p.getNearbyEntities(B_RADIUS, 3, B_RADIUS)) {
            if (!(e instanceof LivingEntity target) || !valid(target)) continue;

            hurt(target, B_DAMAGE, p);

            Vector push = target.getLocation().toVector().subtract(p.getLocation().toVector());
            push.setY(0);
            if (push.lengthSquared() < 0.01) push = new Vector(0, 0, 1);
            push.normalize().multiply(1.4).setY(0.5);
            target.setVelocity(push);
            hit++;
        }
        if (hit == 0) {
            p.sendActionBar(Component.text("No enemies nearby", NamedTextColor.RED));
            return false;
        }
        Location loc = p.getLocation().add(0, 0.3, 0);
        p.getWorld().spawnParticle(Particle.EXPLOSION, loc, 1);
        p.getWorld().spawnParticle(Particle.CLOUD, loc, 60, B_RADIUS / 2, 0.2, B_RADIUS / 2, 0.1);
        p.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.2f);
        invis.revealOnAttack(p);
        return true;
    }

    // ---------- A: Blink ----------
    private boolean blink(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult res = p.rayTraceBlocks(A_BLINK_DISTANCE);
        double dist = res == null
                ? A_BLINK_DISTANCE
                : Math.max(0, eye.toVector().distance(res.getHitPosition()) - 0.6);

        Location dest = null;
        for (double d = dist; d >= 1.0; d -= 0.5) {
            Location c = p.getLocation().add(dir.clone().multiply(d));
            if (c.getBlock().isPassable() && c.clone().add(0, 1, 0).getBlock().isPassable()) {
                dest = c;
                break;
            }
        }
        if (dest == null) {
            p.sendActionBar(Component.text("Blocked!", NamedTextColor.RED));
            return false;
        }

        Location from = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.PORTAL, from, 40, 0.3, 0.5, 0.3, 0.5);
        p.teleport(dest);
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, dest.clone().add(0, 1, 0), 40, 0.3, 0.5, 0.3, 0.1);
        p.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        return true;
    }

    // ---------- S: Thunder Smite ----------
    private boolean thunderSmite(Player p) {
        Location eye = p.getEyeLocation();
        RayTraceResult res = p.getWorld().rayTraceEntities(eye, eye.getDirection(), S_RANGE, 0.6,
                e -> e instanceof LivingEntity le && !e.equals(p) && valid(le));
        if (res == null || !(res.getHitEntity() instanceof LivingEntity target)) {
            p.sendActionBar(Component.text("No target in sight", NamedTextColor.RED));
            return false;
        }

        p.getWorld().strikeLightningEffect(target.getLocation()); // visual only, no fire
        hurt(target, S_DAMAGE, p);
        target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,
                target.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.2);
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.2f);
        invis.revealOnAttack(p);
        return true;
    }

    // ---------- C: Shrink ----------
    private boolean shrink(Player p) {
        AttributeInstance scale = p.getAttribute(Attribute.SCALE);
        if (scale == null) {
            p.sendActionBar(Component.text("Shrink isn't supported on this server version", NamedTextColor.RED));
            return false;
        }
        UUID id = p.getUniqueId();
        long until = System.currentTimeMillis() + C_DURATION_MS;
        shrunkUntil.put(id, until);

        scale.setBaseValue(C_SCALE);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, (int) (C_DURATION_MS / 50), 0));
        p.getWorld().spawnParticle(Particle.POOF, p.getLocation().add(0, 0.5, 0), 20, 0.3, 0.3, 0.3, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 2f);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Long current = shrunkUntil.get(id);
            if (current != null && current == until) unshrink(p);
        }, C_DURATION_MS / 50);
        return true;
    }

    /** Returns a shrunk player to normal size. Safe to call any time. */
    public void unshrink(Player p) {
        shrunkUntil.remove(p.getUniqueId());
        AttributeInstance scale = p.getAttribute(Attribute.SCALE);
        if (scale != null && scale.getBaseValue() == C_SCALE) {
            scale.setBaseValue(1.0);
            if (p.isOnline()) {
                p.getWorld().spawnParticle(Particle.POOF, p.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.05);
            }
        }
    }

    // ---------- Helpers ----------

    private boolean valid(LivingEntity e) {
        if (e instanceof ArmorStand) return false;
        if (e instanceof Player op) {
            GameMode gm = op.getGameMode();
            return gm != GameMode.SPECTATOR && gm != GameMode.CREATIVE;
        }
        return true;
    }

    private void hurt(LivingEntity target, double amount, Player source) {
        dealingAbilityDamage = true;
        try {
            target.damage(amount, source);
        } finally {
            dealingAbilityDamage = false;
        }
    }
}
