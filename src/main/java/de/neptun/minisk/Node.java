package de.neptun.minisk;

import java.util.ArrayList;
import java.util.List;

public class Node {
   public final String text;
   public final List<Node> kids = new ArrayList<>();

   public Node(String text) {
      this.text = text;
   }

   public String key() {
      int i = this.text.indexOf(58);
      return (i < 0 ? this.text : this.text.substring(0, i)).trim().toLowerCase();
   }

   public String value() {
      int i = this.text.indexOf(58);
      return i < 0 ? "" : Util.unquote(this.text.substring(i + 1).trim());
   }
}
