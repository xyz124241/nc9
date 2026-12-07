package de.neptun.clans;

public enum Rank {
   MEMBER("Member", "<#d9d9d9>"),
   MOD("Mod", "<#9cc0ff>"),
   ADMIN("Admin", "<#5c8dff>"),
   OWNER("Owner", "<#ff6b6b>");

   public final String display;
   public final String color;

   private Rank(String display, String color) {
      this.display = display;
      this.color = color;
   }

   public boolean atLeast(Rank other) {
      return this.ordinal() >= other.ordinal();
   }

   public Rank next() {
      return values()[Math.min(this.ordinal() + 1, values().length - 1)];
   }

   public Rank prev() {
      return values()[Math.max(this.ordinal() - 1, 0)];
   }

   public String colored() {
      return this.color + this.display + "<reset>";
   }
}
