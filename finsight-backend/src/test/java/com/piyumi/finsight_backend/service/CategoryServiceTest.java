package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.CategoryRequest;
import com.piyumi.finsight_backend.dto.CategoryResponse;
import com.piyumi.finsight_backend.entity.Category;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.BudgetRepository;
import com.piyumi.finsight_backend.repository.CategoryRepository;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private BudgetRepository budgetRepository;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void create_savesCategoryForUser() {
        when(categoryRepository.existsByNameAndUserEmail("Food", "piyumi@test.com")).thenReturn(false);
        when(userRepository.findByEmail("piyumi@test.com"))
                .thenReturn(Optional.of(User.builder().email("piyumi@test.com").build()));

        CategoryResponse response = categoryService.create("piyumi@test.com", new CategoryRequest("Food", null, null));

        assertThat(response.name()).isEqualTo("Food");
        verify(categoryRepository).save(any(Category.class));
    }

    @Test
    void create_rejectsDuplicateName() {
        when(categoryRepository.existsByNameAndUserEmail("Food", "piyumi@test.com")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create("piyumi@test.com", new CategoryRequest("Food", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Category already exists");

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void delete_removesOwnCategory() {
        var category = Category.builder().id(1L).name("Food").build();
        when(categoryRepository.findByIdAndUserEmail(1L, "piyumi@test.com"))
                .thenReturn(Optional.of(category));

        categoryService.delete("piyumi@test.com", 1L);

        verify(categoryRepository).delete(category);
    }

    @Test
    void delete_throwsNotFoundForOtherUsersCategory() {
        when(categoryRepository.findByIdAndUserEmail(1L, "stranger@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete("stranger@test.com", 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Category not found");

        // Nothing belonging to the real owner may change
        verify(categoryRepository, never()).delete(any());
        verifyNoInteractions(transactionRepository, budgetRepository);
    }
}