package com.klef.soa.sdp.repository;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.User;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@DisplayName("User Repository Tests (JUnit 5 - No Mockito)")
public class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should save a new user and retrieve by ID")
    void testSaveAndFindById() {
        User user = User.builder()
                .name("Alex Mercer")
                .email("alex.mercer.repo@test.com")
                .password("$2a$10$hashedpasswordstringforuser")
                .contact("+1-555-0101")
                .role("CUSTOMER")
                .build();

        User saved = userRepository.save(user);

        assertNotNull(saved.getId(), "Generated user ID should not be null");
        Optional<User> found = userRepository.findById(saved.getId());
        assertTrue(found.isPresent(), "User should be present in database");
        assertEquals("Alex Mercer", found.get().getName());
        assertEquals("alex.mercer.repo@test.com", found.get().getEmail());
        assertEquals("CUSTOMER", found.get().getRole());
    }

    @Test
    @DisplayName("Should find user by email successfully")
    void testFindByEmail_Success() {
        User user = User.builder()
                .name("Sarah Connor")
                .email("sarah.connor.repo@test.com")
                .password("$2a$10$hashedpasswordstringforuser")
                .contact("+1-555-0102")
                .role("ADMIN")
                .build();

        userRepository.save(user);

        Optional<User> found = userRepository.findByEmail("sarah.connor.repo@test.com");
        assertTrue(found.isPresent(), "User should be found by email");
        assertEquals("Sarah Connor", found.get().getName());
        assertEquals("ADMIN", found.get().getRole());
    }

    @Test
    @DisplayName("Should return empty optional when user email does not exist")
    void testFindByEmail_NotFound() {
        Optional<User> found = userRepository.findByEmail("non.existent.email@driveease.com");
        assertFalse(found.isPresent(), "Non-existent email should return empty optional");
    }

    @Test
    @DisplayName("Should throw exception when saving user with duplicate email")
    void testSaveDuplicateEmail_ThrowsException() {
        User user1 = User.builder()
                .name("John Doe")
                .email("duplicate.email@test.com")
                .password("pass1")
                .contact("+1-555-0103")
                .role("CUSTOMER")
                .build();
        userRepository.saveAndFlush(user1);

        User user2 = User.builder()
                .name("Jane Doe")
                .email("duplicate.email@test.com") // Same email
                .password("pass2")
                .contact("+1-555-0104")
                .role("CUSTOMER")
                .build();

        assertThrows(DataIntegrityViolationException.class, () -> {
            userRepository.saveAndFlush(user2);
        }, "Saving user with duplicate unique email must throw DataIntegrityViolationException");
    }
}

