package de.neptun.koth;

public final class PapiHook {
   private PapiHook() {
   }

   public static void register(KothPlugin var0) {
      new KothExpansion(var0).register();
   }
}
