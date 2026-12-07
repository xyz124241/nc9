package de.neptun.chat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Spam limit and blocked words. */
public class ChatGuard {

    private static class State {
        String last = "";
        int count;
        long time;
    }

    private final Settings settings;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    public ChatGuard(Settings settings) {
        this.settings = settings;
    }

    /** Same message with small changes (caps, punctuation, "heyyy") counts as the same message. */
    private static String normalize(String message) {
        return Settings.clean(message).replaceAll("(.)\\1+", "$1");
    }

    /** Returns 0 if the message is allowed, otherwise the seconds the player still has to wait. */
    public long checkSpam(UUID id, String message) {
        String norm = normalize(message);
        long now = System.currentTimeMillis();
        State s = states.computeIfAbsent(id, k -> new State());
        synchronized (s) {
            if (!norm.equals(s.last)) {
                s.last = norm;
                s.count = 1;
                s.time = now;
                return 0;
            }
            if (s.count >= settings.maxRepeats) {
                long cooldownMs = settings.cooldownSeconds * 1000L;
                long elapsed = now - s.time;
                if (elapsed < cooldownMs) {
                    return (cooldownMs - elapsed + 999) / 1000;
                }
                s.count = 1;
                s.time = now;
                return 0;
            }
            s.count++;
            s.time = now;
            return 0;
        }
    }

    public boolean containsBlockedWord(String message) {
        String padded = " " + Settings.clean(message) + " ";
        for (String w : settings.words) {
            if (padded.contains(" " + w + " ")) {
                return true;
            }
        }
        return false;
    }

    public void forget(UUID id) {
        states.remove(id);
    }
}
