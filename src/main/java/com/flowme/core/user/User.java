package com.flowme.core.user;

import com.flowme.core.report.ProblemType;

import java.util.Objects;

/** Пользователь бота и его текущее состояние в диалоге /report. */
public class User {

    private final long id;
    private UserState state = UserState.IDLE;
    private ProblemType problem;
    private String description;

    public User(long id) {
        this.id = id;
    }

    public long id() {
        return id;
    }

    public UserState state() {
        return state;
    }

    public ProblemType problem() {
        return problem;
    }

    public String description() {
        return description;
    }

    /** IDLE -> CHOOSING */
    public void startReport() {
        requireState(UserState.IDLE);
        state = UserState.CHOOSING;
    }

    /** CHOOSING -> DESCRIBING */
    public void choose(ProblemType problem) {
        requireState(UserState.CHOOSING);
        this.problem = Objects.requireNonNull(problem);
        state = UserState.DESCRIBING;
    }

    /** DESCRIBING -> CONFIRMING */
    public void describe(String text) {
        requireState(UserState.DESCRIBING);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Описание не может быть пустым");
        }
        this.description = text.trim();
        state = UserState.CONFIRMING;
    }

    /** Любое состояние -> IDLE (отмена или завершение). */
    public void reset() {
        state = UserState.IDLE;
        problem = null;
        description = null;
    }

    private void requireState(UserState expected) {
        if (state != expected) {
            throw new IllegalStateException(
                    "Ожидалось состояние " + expected + ", а сейчас " + state);
        }
    }
}
