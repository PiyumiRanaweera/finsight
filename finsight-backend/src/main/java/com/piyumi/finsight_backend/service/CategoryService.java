package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.repository.BudgetRepository;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import org.springframework.transaction.annotation.Transactional;
import com.piyumi.finsight_backend.dto.CategoryRequest;
import com.piyumi.finsight_backend.dto.CategoryResponse;
import com.piyumi.finsight_backend.entity.Category;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.CategoryRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;

    // The frontend picks each one's icon from its name
    private static final List<String> EXPENSES = List.of(
            "Food", "Groceries", "Transport", "Bills", "Rent", "Shopping", "Phone", "Health",
            "Clothing", "Beauty", "Entertainment", "Sports", "Education", "Travel", "Kids", "Gifts");
    private static final List<String> INCOME = List.of(
            "Salary", "Bonus", "Investments", "Part-time", "Other income");

    /** New accounts start with categories, because AI suggestions can only pick from existing ones. */
    public void createDefaults(User user) {
        categoryRepository.saveAll(Stream.concat(
                EXPENSES.stream().map(name -> Category.builder().name(name).user(user).build()),
                INCOME.stream().map(name -> Category.builder().name(name).type(Transaction.Type.INCOME).user(user).build())
        ).toList());
    }

    public List<CategoryResponse> getAll(String email) {
        return categoryRepository.findByUserEmailOrderById(email).stream()
                .map(c -> toResponse(c))
                .toList();
    }

    public CategoryResponse create(String email, CategoryRequest request) {
        if (categoryRepository.existsByNameAndUserEmail(request.name(), email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
        }
        User user = userRepository.findByEmail(email).orElseThrow();
        Category category = Category.builder()
                .name(request.name())
                .type(request.type() != null ? request.type() : Transaction.Type.EXPENSE)
                .icon(request.icon())
                .user(user)
                .build();
        categoryRepository.save(category);
        return toResponse(category);
    }

    public CategoryResponse update(String email, Long id, CategoryRequest request) {
        Category category = categoryRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        if (!category.getName().equals(request.name())
                && categoryRepository.existsByNameAndUserEmail(request.name(), email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
        }
        category.setName(request.name());
        category.setIcon(request.icon());
        categoryRepository.save(category);
        return toResponse(category);
    }

    /** The category a request refers to, or null when it names none. */
    Category resolve(String email, Long id) {
        if (id == null) return null;
        return categoryRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category"));
    }

    private static CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getType(), c.getIcon());
    }

    /** Keeps the category's transactions (they become uncategorized) and drops its budget. */
    @Transactional
    public void delete(String email, Long id) {
        Category category = categoryRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        transactionRepository.clearCategory(id);
        budgetRepository.deleteForCategory(id);
        categoryRepository.delete(category);
    }
}