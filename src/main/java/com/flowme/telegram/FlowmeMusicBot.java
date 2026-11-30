package com.flowme.telegram;

import com.flowme.core.report.ReportDialog;
import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

/** Адаптер к Telegram: единственное место, где используются типы библиотеки. */
@Component
public class FlowmeMusicBot implements LongPollingSingleThreadUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(FlowmeMusicBot.class);
    private final TelegramClient telegramClient;
    private final CommandRouter router;
    private final ReportDialog dialog;

    public FlowmeMusicBot(TelegramClient telegramClient, CommandRouter router,ReportDialog dialog) {
        this.telegramClient = telegramClient;
        this.router = router;
        this.dialog = dialog;
    }

    @Override
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        Message message = update.getMessage();
        String text = message.getText();
        long chatId = message.getChatId();
        long userId = message.getFrom().getId();

        // 1. Если идёт диалог /report, сообщение отдаём ему
        if (dialog.isActive(userId)) {
            String reply = dialog.handle(userId, text);
            if (reply != null) {
                send(chatId, reply);
            }
            return;
        }

        // 2. Обычные команды
        if (!text.startsWith("/")) {
            return;
        }
        BotReply reply = router.route(IncomingMessage.from(chatId, userId, text));
        send(chatId, reply.text());
    }

    private void send(long chatId, String text) {
        try {
            telegramClient.execute(SendMessage.builder().chatId(chatId).text(text).build());
        } catch (TelegramApiException e) {
            log.error("Не удалось отправить сообщение в чат {}", chatId, e);
        }
    }
}
