package com.flowme.core.user;

/** Состояния пользователя в диалоге /report. */
public enum UserState {
    IDLE,         // диалога нет
    CHOOSING,     // выбирает тип проблемы (номер из списка)
    DESCRIBING,   // пишет описание
    CONFIRMING    // подтверждает отправку (да/нет)
}
