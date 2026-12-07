package de.neptun.messages;

import net.kyori.adventure.text.format.TextColor;

public final class Draft {
   public String text = "";
   public boolean legacy = false;
   public TextColor color = null;
   public boolean bold;
   public boolean italic;
   public boolean underlined;
   public boolean strikethrough;
   public boolean obfuscated;
   public boolean prefix = true;
   public boolean sound = true;
   public Draft.Display display = Draft.Display.CHAT;

   public Draft() {
   }

   public boolean hasText() {
      return this.text != null && !this.text.isBlank();
   }

   public void resetStyle() {
      this.color = null;
      this.bold = false;
      this.italic = false;
      this.underlined = false;
      this.strikethrough = false;
      this.obfuscated = false;
   }

   public static enum Display {
      CHAT("Chat"),
      TITLE("Titel"),
      ACTIONBAR("Actionbar");

      private final String label;

      private Display(String label) {
         this.label = label;
      }

      public String label() {
         return this.label;
      }

      public Draft.Display next() {
         Draft.Display[] all = values();
         return all[(this.ordinal() + 1) % all.length];
      }
   }
}
