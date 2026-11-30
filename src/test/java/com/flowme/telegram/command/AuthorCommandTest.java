package com.flowme.telegram.command;

import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class AuthorCommandTest {

    @Test
    public void testAuthorCommandReturnsCorrectText() {
        // 1. Создаем команду, которую будем тестировать
        AuthorCommand command = new AuthorCommand();

        // 2. Создаем "фейковое" сообщение от пользователя
        IncomingMessage fakeMessage = new IncomingMessage(123L, 456L, "/about", "");

        // 3. Запускаем команду
        BotReply reply = command.handle(fakeMessage);

        // Ожидаемый текст (приводим переводы строк к единому формату \n)
        String expectedText = ("Авторы бота: крутые челы").trim();

        // Фактический текст от бота (также заменяем \r\n на \n)
        String actualText = reply.text() != null ? reply.text().replace("\r\n", "\n").trim() : "";

        // 4. Проверяем, что ответ правильный
        assertEquals(expectedText, actualText);
    }
}