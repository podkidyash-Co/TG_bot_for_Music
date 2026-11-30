package com.flowme.core.report;

import com.flowme.core.user.User;
import com.flowme.core.user.UserRegistry;
import com.flowme.core.user.UserState;

import java.util.function.Consumer;

/**
 * Диалог /report. Ничего не знает про Telegram: принимает id пользователя и текст,
 * возвращает текст ответа (или null, если диалога нет).
 */
public class ReportDialog {

    /** Готовая жалоба, которую получает sink (сохранение в файл, отправка админу и т. д.). */
    public record Report(long userId, ProblemType problem, String description) { }

    private static final int MAX_DESCRIPTION = 1000;

    private final UserRegistry users;
    private final Consumer<Report> sink;

    public ReportDialog(UserRegistry users, Consumer<Report> sink) {
        this.users = users;
        this.sink = sink;
    }

    public boolean isActive(long userId) {
        return users.get(userId).state() != UserState.IDLE;
    }

    /** Вызывается командой /report. Если диалог уже шёл, начинается заново. */
    public String start(long userId) {
        User user = users.get(userId);
        user.reset();
        user.startReport();
        return "Какая проблема?\n" + ProblemType.menu()
                + "\n\nОтправьте номер (/cancel для отмены)";
    }

    /** Обрабатывает обычное сообщение, пока диалог активен. */
    public String handle(long userId, String text) {
        User user = users.get(userId);
        String input = text.trim();

        if (input.equalsIgnoreCase("/cancel")) {
            user.reset();
            return "Отменено";
        }
        if (input.startsWith("/")) {
            return "Сначала завершите отправку или напишите /cancel";
        }

        switch (user.state()) {
            case CHOOSING -> {
                ProblemType type = ProblemType.fromNumber(input).orElse(null);
                if (type == null) {
                    return "Введите номер от 1 до " + ProblemType.values().length
                            + ":\n" + ProblemType.menu();
                }
                user.choose(type);
                return "Опишите проблему одним сообщением (/cancel для отмены)";
            }
            case DESCRIBING -> {
                if (input.length() > MAX_DESCRIPTION) {
                    return "Слишком длинно, не больше " + MAX_DESCRIPTION + " символов";
                }
                user.describe(input);
                return "Проблема: " + user.problem().title()
                        + "\nОписание: " + user.description()
                        + "\n\nОтправить? (да/нет)";
            }
            case CONFIRMING -> {
                if (input.equalsIgnoreCase("да")) {
                    sink.accept(new Report(userId, user.problem(), user.description()));
                    user.reset();
                    return "Спасибо! Мы получили ваше сообщение";
                }
                if (input.equalsIgnoreCase("нет")) {
                    user.reset();
                    return "Отменено";
                }
                return "Ответьте «да» или «нет»";
            }
            default -> {
                return null;
            }
        }
    }
}
