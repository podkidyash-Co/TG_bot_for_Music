package com.flowme.core.report;

import java.util.Optional;

/** Список проблем, о которых можно сообщить через /report. */
public enum ProblemType {
    TRACK_NOT_FOUND("Трек не найден"),
    WRONG_TRACK_INFO("Неверная информация о треке"),
    BAD_RECOMMENDATIONS("Подборка не подходит по настроению"),
    BOT_ERROR("Бот не отвечает или выдаёт ошибку"),
    SUGGESTION("Предложение или идея"),
    OTHER("Другое");

    private final String title;

    ProblemType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    /** Номер в меню: от 1 до values().length. */
    public int number() {
        return ordinal() + 1;
    }

    public static Optional<ProblemType> fromNumber(String text) {
        try {
            int n = Integer.parseInt(text.trim());
            if (n >= 1 && n <= values().length) {
                return Optional.of(values()[n - 1]);
            }
        } catch (NumberFormatException ignored) {
            // не число: вернём пустой результат
        }
        return Optional.empty();
    }

    public static String menu() {
        StringBuilder sb = new StringBuilder();
        for (ProblemType type : values()) {
            sb.append(type.number()).append(". ").append(type.title).append('\n');
        }
        return sb.toString().trim();
    }
}
