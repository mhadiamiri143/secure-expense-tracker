package com.example.expenses;

import com.example.expenses.model.User;
import org.springframework.test.util.ReflectionTestUtils;

/** Builds users with a fixed id, because the id is normally assigned by the database. */
final class TestUsers {

    private TestUsers() {
    }

    static User withId(Long id, String username) {
        User user = new User(username, "hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
