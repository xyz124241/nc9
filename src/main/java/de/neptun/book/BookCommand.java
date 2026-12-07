package de.neptun.book;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** One command created with /book add. It opens the saved book for the player. */
public class BookCommand extends Command {

    private final Books books;
    private final String key;

    public BookCommand(Books books, String key) {
        super(key);
        this.books = books;
        this.key = key;
        setDescription("Opens the book " + key);
        setUsage("/" + key);
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Only players can open books.");
            return true;
        }
        if (!Features.enabled(p.getWorld().getName(), "book-commands")) {
            p.sendMessage(Component.text("You can't use this here.", NamedTextColor.GRAY));
            return true;
        }
        books.show(p, key);
        return true;
    }
}
