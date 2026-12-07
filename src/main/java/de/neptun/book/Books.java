package de.neptun.book;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Saved books and the commands that open them. */
public class Books {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final NeptunBook plugin;
    private final File file;
    private final NamespacedKey editKey;
    private final Map<String, List<String>> books = new LinkedHashMap<>();
    private final Map<String, BookCommand> commands = new HashMap<>();

    public Books(NeptunBook plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "books.yml");
        this.editKey = new NamespacedKey(plugin.host(), "edit-book");
        load();
    }

    // ---------------------------------------------------------------- storage

    private void load() {
        books.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("books");
        if (sec == null) {
            return;
        }
        for (String name : sec.getKeys(false)) {
            List<String> pages = sec.getStringList(name);
            books.put(name, pages.isEmpty() ? new ArrayList<>(List.of("")) : pages);
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, List<String>> en : books.entrySet()) {
            y.set("books." + en.getKey(), en.getValue());
        }
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save books.yml: " + ex.getMessage());
        }
    }

    public void registerAll() {
        for (String name : books.keySet()) {
            register(name);
        }
        refreshPlayers();
    }

    public void unregisterAll() {
        for (String name : new ArrayList<>(commands.keySet())) {
            unregister(name);
        }
    }

    // ---------------------------------------------------------------- commands

    private void register(String name) {
        if (commands.containsKey(name)) {
            return;
        }
        BookCommand cmd = new BookCommand(this, name);
        Bukkit.getCommandMap().register("neptunbook", cmd);
        commands.put(name, cmd);
    }

    private void unregister(String name) {
        BookCommand cmd = commands.remove(name);
        if (cmd == null) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        cmd.unregister(map);
        map.getKnownCommands().values().removeIf(c -> c == cmd);
    }

    private static void refreshPlayers() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.updateCommands();
        }
    }

    /** Lowercase letters, digits, - and _ only. Returns null if the name is not usable. */
    public static String clean(String raw) {
        String n = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        return n.length() >= 2 && n.length() <= 24 ? n : null;
    }

    public boolean exists(String name) {
        return books.containsKey(name);
    }

    public List<String> names() {
        return new ArrayList<>(books.keySet());
    }

    /** True if another plugin or Minecraft already uses this command name. */
    public boolean taken(String name) {
        Command existing = Bukkit.getCommandMap().getCommand(name);
        return existing != null && !(existing instanceof BookCommand);
    }

    public void create(String name, List<String> pages) {
        books.put(name, pages);
        save();
        register(name);
        refreshPlayers();
    }

    public void update(String name, List<String> pages) {
        books.put(name, pages);
        save();
    }

    public boolean delete(String name) {
        if (books.remove(name) == null) {
            return false;
        }
        save();
        unregister(name);
        refreshPlayers();
        return true;
    }

    public List<String> pages(String name) {
        return books.get(name);
    }

    // ---------------------------------------------------------------- showing and editing

    public void show(Player p, String name) {
        List<String> pages = books.get(name);
        if (pages == null) {
            return;
        }
        List<Component> comps = new ArrayList<>();
        for (String s : pages) {
            comps.add(LEGACY.deserialize(s));
        }
        if (comps.isEmpty()) {
            comps.add(Component.empty());
        }
        p.openBook(Book.book(Component.text(name), Component.text("Server"), comps));
    }

    public static boolean isBook(ItemStack it) {
        return it != null && (it.getType() == Material.WRITABLE_BOOK || it.getType() == Material.WRITTEN_BOOK)
                && it.getItemMeta() instanceof BookMeta;
    }

    /** The text of a book as plain strings. Type &c, &l ... in the book for colors. */
    public static List<String> readPages(ItemStack book) {
        BookMeta meta = (BookMeta) book.getItemMeta();
        List<String> out = new ArrayList<>();
        for (Component c : meta.pages()) {
            out.add(PlainTextComponentSerializer.plainText().serialize(c));
        }
        while (out.size() > 1 && out.get(out.size() - 1).isBlank()) {
            out.remove(out.size() - 1);
        }
        if (out.isEmpty()) {
            out.add("");
        }
        return out;
    }

    /** A Book and Quill. With a name it is tagged so /book edit can save it back. */
    public ItemStack makeBook(String editName, List<String> pages) {
        ItemStack it = new ItemStack(Material.WRITABLE_BOOK);
        BookMeta meta = (BookMeta) it.getItemMeta();
        List<Component> comps = new ArrayList<>();
        for (String s : pages) {
            comps.add(Component.text(s));
        }
        meta.pages(comps);
        if (editName != null) {
            meta.getPersistentDataContainer().set(editKey, PersistentDataType.STRING, editName);
        }
        it.setItemMeta(meta);
        return it;
    }

    public String editTag(ItemStack it) {
        if (!isBook(it)) {
            return null;
        }
        return it.getItemMeta().getPersistentDataContainer().get(editKey, PersistentDataType.STRING);
    }
}
