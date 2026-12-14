package com.example.cloudnestbackend.service;

import com.example.cloudnestbackend.dto.SignupRequest;
import com.example.cloudnestbackend.entity.Role;
import com.example.cloudnestbackend.entity.User;
import com.example.cloudnestbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private AuthService authService;

    @Test
    void signupEncodesPasswordAndAssignsDefaultUserRole() {
        SignupRequest request = new SignupRequest();
        request.setFullName("Test User");
        request.setEmail("test@cloudnest.test");
        request.setPassword("plain-password");

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode("plain-password")).thenReturn("encoded-password");

        authService.signup(request);

        verify(passwordEncoder).encode("plain-password");
        verify(userRepository).save(argThat(user ->
                user.getFullName().equals("Test User")
                        && user.getEmail().equals("test@cloudnest.test")
                        && user.getPassword().equals("encoded-password")
                        && user.getRole() == Role.USER));
    }

    @Test
    void signupRejectsAnAlreadyRegisteredEmail() {
        SignupRequest request = new SignupRequest();
        request.setFullName("Existing User");
        request.setEmail("existing@cloudnest.test");
        request.setPassword("plain-password");

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.signup(request));

        assertEquals("Email already registered", exception.getMessage());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void authenticateReturnsUserWhenPasswordMatches() {
        User user = new User();
        user.setEmail("test@cloudnest.test");
        user.setPassword("encoded-password");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "encoded-password"))
                .thenReturn(true);

        assertSame(user, authService.authenticate(user.getEmail(), "correct-password"));
    }

    @Test
    void authenticateRejectsAnIncorrectPassword() {
        User user = new User();
        user.setEmail("test@cloudnest.test");
        user.setPassword("encoded-password");

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded-password"))
                .thenReturn(false);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> authService.authenticate(user.getEmail(), "wrong-password"));

        assertEquals("Invalid credentials", exception.getMessage());
    }
}
