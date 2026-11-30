package com.computrade.lite.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.computrade.lite.portfolio.UserEntity;
import com.computrade.lite.portfolio.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

class DatabaseUserDetailsServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final DatabaseUserDetailsService service = new DatabaseUserDetailsService(users);

    @Test
    void knownUserComesBackWithHash() {
        UserEntity entity = new UserEntity();
        ReflectionTestUtils.setField(entity, "username", "demo");
        ReflectionTestUtils.setField(entity, "passwordHash", "$2a$10$hash");
        when(users.findByUsername("demo")).thenReturn(Optional.of(entity));

        UserDetails details = service.loadUserByUsername("demo");

        assertThat(details.getUsername()).isEqualTo("demo");
        assertThat(details.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(details.getAuthorities()).isEmpty();
    }

    @Test
    void unknownUserThrows() {
        when(users.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nobody"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
