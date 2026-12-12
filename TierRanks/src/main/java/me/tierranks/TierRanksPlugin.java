package me.tierranks;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class TierRanksPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        RankManager rankManager = new RankManager(this);
        InvisManager invis = new InvisManager(this);

        ActiveAbilities actives = new ActiveAbilities(this, rankManager, invis);
        FreezeManager freeze = new FreezeManager(this);

        getServer().getPluginManager().registerEvents(new AbilityListener(rankManager, invis, actives, freeze), this);
        getServer().getPluginManager().registerEvents(freeze, this);
        getServer().getPluginManager().registerEvents(actives, this);
        getServer().getPluginManager().registerEvents(new TagListener(rankManager), this);

        // /ability is a backup for pressing F
        getCommand("ability").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player p) actives.use(p);
            return true;
        });

        RankCommand command = new RankCommand(rankManager, invis, actives);
        getCommand("rank").setExecutor(command);
        getCommand("rank").setTabCompleter(command);

        ControlCommand control = new ControlCommand(rankManager, invis);
        getCommand("control").setExecutor(control);
        getCommand("control").setTabCompleter(control);

        getLogger().info("TierRanks enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("TierRanks disabled.");
    }
}
