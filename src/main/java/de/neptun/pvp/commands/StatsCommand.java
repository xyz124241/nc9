package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.stats.StatsManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** /stats [player]  and  /pvptop [kills|deaths|kd|streak|wins|losses] */
public class StatsCommand implements TabExecutor {
    private static final List<String> BY = List.of("kills", "deaths", "kd", "streak", "wins", "losses");
    private final NeptunPvp plugin;
    private final boolean top;

    public StatsCommand(NeptunPvp plugin, boolean top) {
        this.plugin = plugin;
        this.top = top;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (this.top) {
            this.showTop(sender, args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "kills");
        } else {
            this.show(sender, args);
        }
        return true;
    }

    private void show(CommandSender sender, String[] args) {
        OfflinePlayer target;
        if (args.length >= 1) {
            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                target = Bukkit.getOfflinePlayer(args[0]);
            }
        } else if (sender instanceof Player) {
            target = (Player)sender;
        } else {
            this.plugin.send(sender, "general.players-only");
            return;
        }
        if (!this.plugin.stats().has(target.getUniqueId())) {
            this.plugin.send(sender, "stats.none", "%player%", String.valueOf(target.getName()));
            return;
        }
        StatsManager.Stat s = this.plugin.stats().get(target.getUniqueId());
        this.plugin.send(sender, "stats.line", "%player%", s.name, "%kills%", String.valueOf(s.kills), "%deaths%", String.valueOf(s.deaths),
            "%kd%", String.format(Locale.ROOT, "%.2f", s.kd()), "%streak%", String.valueOf(s.streak), "%best%", String.valueOf(s.bestStreak),
            "%wins%", String.valueOf(s.wins), "%losses%", String.valueOf(s.losses));
    }

    private void showTop(CommandSender sender, String by) {
        if (!BY.contains(by)) {
            this.plugin.send(sender, "stats.top-usage");
            return;
        }
        List<Map.Entry<UUID, StatsManager.Stat>> list = this.plugin.stats().top(by, 10);
        if (list.isEmpty()) {
            this.plugin.send(sender, "stats.none-yet");
            return;
        }
        this.plugin.send(sender, "stats.top-title", "%by%", by);
        int rank = 1;
        for (Map.Entry<UUID, StatsManager.Stat> e : list) {
            double v = StatsManager.value(e.getValue(), by);
            String value = by.equals("kd") ? String.format(Locale.ROOT, "%.2f", v) : String.valueOf((int)v);
            this.plugin.send(sender, "stats.top-line", "%rank%", String.valueOf(rank++), "%player%", e.getValue().name, "%value%", value);
        }
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> out = new ArrayList<String>();
        if (args.length == 1) {
            if (this.top) {
                out.addAll(BY);
            } else {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    out.add(p.getName());
                }
            }
            out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)));
        }
        return out;
    }
}
