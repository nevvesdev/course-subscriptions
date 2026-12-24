package br.com.nevvesdev.coursesubs.controller.identity;

import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.identity.User;

public record UserResponse(UUID id, String name, String email) {

    static UserResponse de(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}