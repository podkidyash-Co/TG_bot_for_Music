package com.flowme.core.user;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserRegistry {

    private final Map<Long, User> users = new ConcurrentHashMap<>();

    public User get(long userId) {
        return users.computeIfAbsent(userId, User::new);
    }
}
