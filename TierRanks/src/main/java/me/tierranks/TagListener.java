package me.tierranks;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Shows [S] / [A] / ... tags in chat and the tab list. */
public class TagListener implements Listener {

    private final RankManager ranks;

    public TagListener(RankManager ranks) {
        this.ranks = ranks;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ranks.refreshTag(event.getPlayer());
        ranks.applyStats(event.getPlayer());
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        event.renderer(ChatRenderer.viewerUnaware((source, name, message) -> {
            Component out = Component.empty();
            Rank r = ranks.get(source);
            if (r != null) out = out.append(r.tag()).append(Component.space());
            return out.append(name).append(Component.text(": ")).append(message);
        }));
    }
}
