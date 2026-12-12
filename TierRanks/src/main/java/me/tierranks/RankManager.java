package me.tierranks;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Stores each player's rank in their persistent data container,
 * so it survives restarts with no extra files needed.
 * (Ranks can only be changed while the player is online.)
 */
public class RankManager {

    public static final double DEFAULT_MAX_HEALTH = 20.0;
    public static final double A_MAX_HEALTH = 24.0; // 12 hearts

    private final NamespacedKey key;

    public RankManager(JavaPlugin plugin) {
        this.key = new NamespacedKey(plugin, "tier_rank");
    }

    /** @return the player's rank, or null if they have none */
    public Rank get(Player player) {
        String value = player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return Rank.fromString(value);
    }

    public void set(Player player, Rank rank) {
        player.getPersistentDataContainer().set(key, PersistentDataType.STRING, rank.name());
    }

    public void clear(Player player) {
        player.getPersistentDataContainer().remove(key);
    }

    /** Updates the tab-list name to include the rank tag. */
    public void refreshTag(Player player) {
        Rank rank = get(player);
        if (rank == null) {
            player.playerListName(null);
        } else {
            player.playerListName(rank.tag().append(Component.space()).append(Component.text(player.getName())));
        }
    }

    /** Applies rank-based max health (A-tier = 12 hearts). Safe to call any time. */
    public void applyStats(Player player) {
        AttributeInstance hp = player.getAttribute(Attribute.MAX_HEALTH);
        if (hp == null) return;
        if (get(player) == Rank.A) {
            hp.setBaseValue(A_MAX_HEALTH);
        } else if (hp.getBaseValue() == A_MAX_HEALTH) {
            hp.setBaseValue(DEFAULT_MAX_HEALTH);
            if (player.getHealth() > DEFAULT_MAX_HEALTH) player.setHealth(DEFAULT_MAX_HEALTH);
        }
    }
}
