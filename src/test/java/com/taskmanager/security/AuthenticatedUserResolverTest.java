package com.taskmanager.security;

import com.taskmanager.entity.User;
import com.taskmanager.enums.Role;
import com.taskmanager.exception.AuthenticationRequiredException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticatedUserResolver Tests")
class AuthenticatedUserResolverTest {

    private AuthenticatedUserResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new AuthenticatedUserResolver();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should support CurrentUser with @AuthenticatedUser")
    void shouldSupportCurrentUserWithAnnotation() throws Exception {
        Method method = TestController.class.getMethod("methodWithCurrentUser", CurrentUser.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        assertTrue(resolver.supportsParameter(parameter));
    }

    @Test
    @DisplayName("Should not support parameter without annotation")
    void shouldNotSupportParameterWithoutAnnotation() throws Exception {
        Method method = TestController.class.getMethod("methodWithoutAnnotation", String.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        assertFalse(resolver.supportsParameter(parameter));
    }

    @Test
    @DisplayName("Should throw when not authenticated")
    void shouldThrowWhenNotAuthenticated() throws Exception {
        Method method = TestController.class.getMethod("methodWithCurrentUser", CurrentUser.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        assertThrows(AuthenticationRequiredException.class, () ->
                resolver.resolveArgument(parameter, null, null, null));
    }

    @Test
    @DisplayName("Should resolve CurrentUser when authenticated")
    void shouldResolveCurrentUserWhenAuthenticated() throws Exception {
        User user = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@test.com")
                .password("encoded")
                .role(Role.USER)
                .build();
        UserPrincipal principal = new UserPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        Method method = TestController.class.getMethod("methodWithCurrentUser", CurrentUser.class);
        MethodParameter parameter = new MethodParameter(method, 0);

        Object result = resolver.resolveArgument(parameter, new ModelAndViewContainer(), null, null);

        assertInstanceOf(CurrentUser.class, result);
        CurrentUser currentUser = (CurrentUser) result;
        assertEquals(1L, currentUser.id());
        assertEquals("testuser", currentUser.username());
        assertEquals(Role.USER, currentUser.role());
    }

    static class TestController {
        public void methodWithCurrentUser(@AuthenticatedUser CurrentUser user) {}
        public void methodWithoutAnnotation(String param) {}
    }
}
