package com.knockerhorror.knocker.dialogue;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Разбор реплик игрока в чате. Чистая Java, без зависимостей от Minecraft — поэтому её можно
 * тестировать отдельно. Порт функций normChat / dispatchChat / CHAT_TRIGGERS из main.js.
 */
public final class ChatMatcher {

    /** Одно правило: регулярка, действие и «слышит ли он, даже если не рядом». */
    public record Trigger(Pattern pattern, String action, boolean anywhere) {}

    /** Результат сопоставления. action == null — ничего не распознано. */
    public record Match(String action, boolean anywhere) {
        public boolean recognized() { return action != null; }
    }

    private static final Pattern COMBINING = Pattern.compile("[\\u0300-\\u036f]");
    private static final Pattern PUNCT = Pattern.compile("[¿?¡!.,;:()\"'«»*_~\\-]");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern YES = Pattern.compile("^(да|ага|угу|конечно|разумеется|ладно|ок|океи|хорошо|давай)$");
    private static final Pattern NO = Pattern.compile("^(нет|неа|не|ни за что|вовсе нет|нет уж)$");

    private final List<Trigger> triggers;

    public ChatMatcher(List<Trigger> triggers) {
        this.triggers = List.copyOf(triggers);
    }

    /**
     * То же, что normChat в оригинале. Важная деталь: после NFD убираются диакритики, поэтому «й» превращается
     * в «и», а «ё» — в «е». Именно поэтому в правилах написано «наиди», «следуи» и т.п.
     */
    public static String normalize(String msg) {
        String s = String.valueOf(msg).toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        s = COMBINING.matcher(s).replaceAll("");
        s = PUNCT.matcher(s).replaceAll(" ");
        s = SPACES.matcher(s).replaceAll(" ").trim();
        return s;
    }

    /** @param normalized уже нормализованный текст (см. {@link #normalize}) */
    public Match match(String normalized) {
        if (normalized.isEmpty()) return new Match(null, false);
        if (YES.matcher(normalized).find()) return new Match("q_yes", false);
        if (NO.matcher(normalized).find()) return new Match("q_no", false);
        for (Trigger t : triggers) {
            if (t.pattern().matcher(normalized).find()) {
                return new Match(t.action(), t.anywhere());
            }
        }
        return new Match(null, false);
    }
}
