package com.klef.soa.sdp.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.User;

@SpringBootTest
@Transactional
@DisplayName("User Repository Integration Tests (JUnit 5 + AssertJ)")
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

        assertThat(saved.getId()).isNotNull();
        Optional<User> found = userRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Alex Mercer");
        assertThat(found.get().getEmail()).isEqualTo("alex.mercer.repo@test.com");
        assertThat(found.get().getRole()).isEqualTo("CUSTOMER");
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
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Sarah Connor");
        assertThat(found.get().getRole()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Should return empty optional when user email does not exist")
    void testFindByEmail_NotFound() {
        Optional<User> found = userRepository.findByEmail("non.existent.email@driveease.com");
        assertThat(found).isEmpty();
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
                .email("duplicate.email@test.com")
                .password("pass2")
                .contact("+1-555-0104")
                .role("CUSTOMER")
                .build();

        assertThatThrownBy(() -> userRepository.saveAndFlush(user2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
