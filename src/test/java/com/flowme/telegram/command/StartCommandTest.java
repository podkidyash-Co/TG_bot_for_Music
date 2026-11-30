package com.flowme.telegram.command;

import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class StartCommandTest {

    @Test
    public void testStartCommandReturnsGreeting() {
        StartCommand command = new StartCommand();
        IncomingMessage fakeMessage = new IncomingMessage(123L, 456L, "/start", "");

        BotReply reply = command.handle(fakeMessage);

        // Проверяем, что бот поздоровался
        assertEquals("Привет! Я музыкальный помощник. Список команд: /help", reply.text());
    }
}