package br.com.ecommerce.backend.config;

import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.security.GuestTokens;
import br.com.ecommerce.backend.service.CartOwner;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Lets controllers declare a {@link CartOwner} parameter. A logged-in user always wins; otherwise the
 * X-Cart-Token header identifies the guest cart.
 */
public class CartOwnerArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CartOwner.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest request, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof User user) {
            return CartOwner.ofUser(user);
        }

        String token = request.getHeader(GuestTokens.HEADER);
        if (token == null || token.isBlank()) {
            return new CartOwner(null, null);
        }
        if (!GuestTokens.isValid(token)) {
            throw new BadRequestException("Invalid " + GuestTokens.HEADER + " header");
        }
        return new CartOwner(null, token);
    }
}
