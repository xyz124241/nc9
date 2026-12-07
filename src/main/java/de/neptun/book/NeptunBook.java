package de.neptun.book;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NeptunBook extends Module implements org.bukkit.command.TabCompleter {
   public NeptunBook(NeptunCore host) {
      super(host, "book");
   }

   @Override
   public String[] commands() {
      return new String[]{"book"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunBook";
   }


    private Books books;

    @Override
    public void onEnable() {
        books = new Books(this);
        books.registerAll();
    }

    @Override
    public void onDisable() {
        if (books != null) {
            books.unregisterAll();
        }
    }

    private static Component gray(String s) {
        return Component.text(s, NamedTextColor.GRAY);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(gray("/book add <name>, /book edit <name>, /book delete <name>, /book list"));
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("list")) {
            List<String> names = books.names();
            sender.sendMessage(gray(names.isEmpty() ? "No books yet." : "Books: /" + String.join(", /", names)));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(gray("Usage: /book " + sub + " <name>"));
            return true;
        }
        String name = Books.clean(args[1]);
        if (name == null) {
            sender.sendMessage(gray("The name needs 2 to 24 letters, digits, - or _."));
            return true;
        }

        if (sub.equals("delete")) {
            sender.sendMessage(gray(books.delete(name) ? "Deleted /" + name + "." : "There is no book called " + name + "."));
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage(gray("Only players can write books."));
            return true;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();

        if (sub.equals("add")) {
            if (books.exists(name)) {
                p.sendMessage(gray("/" + name + " already exists. Use /book edit " + name + "."));
                return true;
            }
            if (books.taken(name)) {
                p.sendMessage(gray("The command /" + name + " is already used by something else."));
                return true;
            }
            if (!Books.isBook(hand)) {
                p.getInventory().addItem(books.makeBook(null, new ArrayList<>(List.of(""))));
                p.sendMessage(gray("Write your text in this book. Keep it in your hand and run /book add " + name
                        + " again. Use &c, &l and so on for colors."));
                return true;
            }
            books.create(name, Books.readPages(hand));
            p.sendMessage(gray("Created /" + name + "."));
            return true;
        }

        if (sub.equals("edit")) {
            if (!books.exists(name)) {
                p.sendMessage(gray("There is no book called " + name + "."));
                return true;
            }
            if (name.equals(books.editTag(hand))) {
                books.update(name, Books.readPages(hand));
                p.sendMessage(gray("Saved /" + name + "."));
                return true;
            }
            p.getInventory().addItem(books.makeBook(name, books.pages(name)));
            p.sendMessage(gray("Edit the book, keep it in your hand and run /book edit " + name + " again to save."));
            return true;
        }

        sender.sendMessage(gray("/book add <name>, /book edit <name>, /book delete <name>, /book list"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("add", "edit", "delete", "list")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("edit") || args[0].equalsIgnoreCase("delete"))) {
            for (String n : books.names()) {
                if (n.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(n);
                }
            }
        }
        return out;
    }
}
