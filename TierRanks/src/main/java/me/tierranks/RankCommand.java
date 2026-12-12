package me.tierranks;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RankCommand implements TabExecutor {

    private static final String ADMIN = "tierranks.admin";
    private final RankManager ranks;
    private final InvisManager invis;
    private final ActiveAbilities actives;

    public RankCommand(RankManager ranks, InvisManager invis, ActiveAbilities actives) {
        this.ranks = ranks;
        this.invis = invis;
        this.actives = actives;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase();

        switch (sub) {
            case "list" -> {
                sender.sendMessage(Component.text("--- Tier Ranks ---", NamedTextColor.YELLOW));
                for (Rank r : Rank.values()) {
                    sender.sendMessage(r.tag()
                            .append(Component.text(" " + r.abilityName(), r.color()))
                            .append(Component.text(" - " + r.description(), NamedTextColor.GRAY)));
                    sender.sendMessage(Component.text("    Active (F): " + r.activeName() + " - " + r.activeDescription(), NamedTextColor.DARK_GRAY));
                }
            }

            case "info" -> {
                Player target;
                if (args.length >= 2) {
                    target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found.", NamedTextColor.RED));
                        return true;
                    }
                } else if (sender instanceof Player p) {
                    target = p;
                } else {
                    sender.sendMessage(Component.text("Usage: /rank info <player>", NamedTextColor.RED));
                    return true;
                }

                Rank rank = ranks.get(target);
                if (rank == Rank.NONE) {
                    sender.sendMessage(Component.text(target.getName() + " is unranked (?).", NamedTextColor.GRAY));
                } else {
                    sender.sendMessage(Component.text(target.getName() + " is ", NamedTextColor.YELLOW)
                            .append(rank.tag()));
                    sender.sendMessage(Component.text("Ability: ", NamedTextColor.YELLOW)
                            .append(Component.text(rank.abilityName(), rank.color()))
                            .append(Component.text(" - " + rank.description(), NamedTextColor.GRAY)));
                    sender.sendMessage(Component.text("Active (press F): ", NamedTextColor.YELLOW)
                            .append(Component.text(rank.activeName(), rank.color()))
                            .append(Component.text(" - " + rank.activeDescription(), NamedTextColor.GRAY)));
                }
            }

            case "set" -> {
                if (!sender.hasPermission(ADMIN)) return noPerm(sender);
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /rank set <player> <?|F|D|C|B|A|S>", NamedTextColor.RED));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Rank rank = Rank.fromString(args[2]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player must be online.", NamedTextColor.RED));
                    return true;
                }
                if (rank == null) {
                    sender.sendMessage(Component.text("Rank must be ?, F, D, C, B, A or S.", NamedTextColor.RED));
                    return true;
                }
                ranks.set(target, rank);
                ranks.refreshTag(target);
                ranks.applyStats(target);
                actives.unshrink(target);
                if (rank != Rank.S) invis.disable(target); // invis is S-only
                sender.sendMessage(Component.text("Set " + target.getName() + " to ", NamedTextColor.GREEN)
                        .append(rank.tag()));
                target.sendMessage(Component.text("You are now ", NamedTextColor.YELLOW)
                        .append(rank.tag())
                        .append(Component.text(" - " + rank.abilityName(), rank.color())));
            }

            case "clear" -> {
                if (!sender.hasPermission(ADMIN)) return noPerm(sender);
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage: /rank clear <player>", NamedTextColor.RED));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Component.text("Player must be online.", NamedTextColor.RED));
                    return true;
                }
                ranks.clear(target);
                ranks.refreshTag(target);
                ranks.applyStats(target);
                actives.unshrink(target);
                invis.disable(target);
                sender.sendMessage(Component.text("Cleared rank for " + target.getName() + ".", NamedTextColor.GREEN));
            }

            default -> sender.sendMessage(Component.text("Usage: /rank <info|list|set|clear>", NamedTextColor.RED));
        }
        return true;
    }

    private boolean noPerm(CommandSender sender) {
        sender.sendMessage(Component.text("You don't have permission.", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("info", "list"));
            if (sender.hasPermission(ADMIN)) out.addAll(List.of("set", "clear"));
        } else if (args.length == 2) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            Arrays.stream(Rank.values()).forEach(r -> out.add(r.display()));
        }
        String typed = args[args.length - 1].toLowerCase();
        out.removeIf(s -> !s.toLowerCase().startsWith(typed));
        return out;
    }
}
