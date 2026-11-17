package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.User;

/**
 * Who a cart belongs to: a logged-in user, or a guest identified by a secret token.
 * Both null means an anonymous request that sent no token (it has no cart yet).
 */
public record CartOwner(User user, String guestToken) {

    public static CartOwner ofUser(User user) {
        return new CartOwner(user, null);
    }

    public boolean isUser() {
        return user != null;
    }

    public boolean isGuest() {
        return user == null && guestToken != null;
    }

    public boolean hasNoCart() {
        return user == null && guestToken == null;
    }
}
