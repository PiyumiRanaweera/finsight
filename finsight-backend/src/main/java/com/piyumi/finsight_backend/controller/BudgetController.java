package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.BudgetRequest;
import com.piyumi.finsight_backend.dto.OverallBudgetRequest;
import jakarta.validation.Valid;
import com.piyumi.finsight_backend.service.BudgetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAll(Authentication auth) {
        return ResponseEntity.ok(budgetService.getAllWithProgress(auth.getName()));
    }

    @GetMapping("/overall")
    public Map<String, Object> getOverall(Authentication auth) {
        return budgetService.getOverall(auth.getName());
    }

    @PutMapping("/overall")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setOverall(Authentication auth, @Valid @RequestBody OverallBudgetRequest request) {
        budgetService.setOverall(auth.getName(), request.monthlyLimit());
    }

    @DeleteMapping("/overall")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeOverall(Authentication auth) {
        budgetService.setOverall(auth.getName(), null);
    }

    @PutMapping
    public ResponseEntity<Void> upsert(Authentication auth,
                                       @Valid @RequestBody BudgetRequest request) {
        budgetService.upsert(auth.getName(), request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        budgetService.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}