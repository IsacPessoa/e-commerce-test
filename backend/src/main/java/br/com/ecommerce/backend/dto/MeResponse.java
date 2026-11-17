package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Role;
import br.com.ecommerce.backend.entity.User;

public record MeResponse(
        Long id,
        String name,
        String email,
        Role role
) {

    public static MeResponse from(User user) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
