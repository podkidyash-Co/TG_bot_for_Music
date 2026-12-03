package com.flowme.telegram.command;

import com.flowme.core.report.ProblemType;
import com.flowme.core.report.ReportDialog;
import com.flowme.core.user.UserRegistry;
import com.flowme.core.user.UserState;
import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CommandReportTest {

    private static final long CHAT_ID = 123L;
    private static final long USER_ID = 456L;

    private UserRegistry users;
    private List<ReportDialog.Report> sentReports;
    private ReportDialog dialog;
    private CommandReport command;

    @BeforeEach
    public void setUp() {
        // Новые объекты перед каждым тестом, чтобы тесты не влияли друг на друга
        users = new UserRegistry();
        sentReports = new ArrayList<>();
        dialog = new ReportDialog(users, sentReports::add);
        command = new CommandReport(dialog);
    }

    @Test
    public void testReportCommandReturnsMenu() {
        // 1. Создаем "фейковое" сообщение от пользователя
        IncomingMessage fakeMessage = new IncomingMessage(CHAT_ID, USER_ID, "/report", "");

        // 2. Запускаем команду
        BotReply reply = command.handle(fakeMessage);

        // 3. Ожидаемый текст: вопрос, список проблем и подсказка про отмену
        String expectedText = ("Какая проблема?\n"
                + ProblemType.menu()
                + "\n\nОтправьте номер (/cancel для отмены)")
                .replace("\r\n", "\n")
                .trim();
        String actualText = reply.text() != null ? reply.text().replace("\r\n", "\n").trim() : "";

        // 4. Проверяем, что ответ правильный
        assertEquals(expectedText, actualText);
    }

    @Test
    public void testReportCommandStartsDialog() {
        command.handle(new IncomingMessage(CHAT_ID, USER_ID, "/report", ""));

        // После команды пользователь должен оказаться в состоянии выбора проблемы
        assertEquals(UserState.CHOOSING, users.get(USER_ID).state());
        assertTrue(dialog.isActive(USER_ID));
    }

    @Test
    public void testReportCommandNameAndDescription() {
        assertEquals("/report", command.name());
        assertFalse(command.description().isBlank());
    }

    @Test
    public void testFullReportThroughCommand() {
        // 1. Запускаем диалог командой /report
        command.handle(new IncomingMessage(CHAT_ID, USER_ID, "/report", ""));

        // 2. Проходим диалог: выбор проблемы, описание, подтверждение
        dialog.handle(USER_ID, "2");
        dialog.handle(USER_ID, "Неверный год выхода");
        dialog.handle(USER_ID, "да");

        // 3. Жалоба должна дойти до обработчика
        assertEquals(1, sentReports.size());
        assertEquals(ProblemType.WRONG_TRACK_INFO, sentReports.get(0).problem());
        assertEquals("Неверный год выхода", sentReports.get(0).description());
        assertEquals(USER_ID, sentReports.get(0).userId());
        assertEquals(UserState.IDLE, users.get(USER_ID).state());
    }

    @Test
    public void testSecondReportCommandRestartsDialog() {
        command.handle(new IncomingMessage(CHAT_ID, USER_ID, "/report", ""));
        dialog.handle(USER_ID, "1");

        // Повторный /report посреди диалога начинает его заново
        command.handle(new IncomingMessage(CHAT_ID, USER_ID, "/report", ""));

        assertEquals(UserState.CHOOSING, users.get(USER_ID).state());
    }
}