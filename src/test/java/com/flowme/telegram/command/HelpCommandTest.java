package com.flowme.telegram.command;

import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class HelpCommandTest {

    private HelpCommand helpCommand;

    // Этот метод запускается ПЕРЕД каждым тестом, чтобы подготовить данные
    @BeforeEach
    public void setUp() {
        // Создаем список команд, которые как будто уже есть у бота
        List<CommandHandler> handlers = new ArrayList<>();
        handlers.add(new StartCommand());
        handlers.add(new AuthorCommand());
        handlers.add(new AboutCommand());
        handlers.add(new HelpCommand(handlers));

        helpCommand = new HelpCommand(handlers);
    }

    @Test
    public void testHelpWithoutArgsShowsAllCommands() {
        // Пишем просто /help
        IncomingMessage message = new IncomingMessage(123L, 456L, "/help", "");
        BotReply reply = helpCommand.handle(message);

        // Проверяем, что в ответе есть названия всех команд
        assertTrue(reply.text().contains("/start"));
        assertTrue(reply.text().contains("/author"));
        assertTrue(reply.text().contains("/about"));
        assertTrue(reply.text().contains("/help"));
    }

    @Test
    public void testHelpWithArgsShowsSpecificCommand() {
        // Пишем /help author (в аргументах передаем "author")
        IncomingMessage message = new IncomingMessage(123L, 456L, "/help", "author");
        BotReply reply = helpCommand.handle(message);

        // Проверяем, что бот показал инфу только про /author
        assertTrue(reply.text().contains("/author"));
        assertTrue(reply.text().toLowerCase().contains("автор"));
        // И не показал /start
        assertTrue(!reply.text().contains("/start"));
    }

    @Test
    public void testHelpWithUnknownArgsShowsError() {
        // Пишем /help бла-бла-бла
        IncomingMessage message = new IncomingMessage(123L, 456L, "/help", "бла-бла-бла");
        BotReply reply = helpCommand.handle(message);

        // Проверяем, что бот ответил, что такой команды нет
        assertTrue(reply.text().contains("Такой команды нет"));
    }
}