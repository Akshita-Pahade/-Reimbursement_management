package com.expenseflow.web;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.ApprovalService;
import com.expenseflow.service.Dto.*;
import com.expenseflow.service.ExpenseService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ExpenseController {
    private final ExpenseService expenses;
    private final ApprovalService approvals;

    public ExpenseController(ExpenseService expenses, ApprovalService approvals) {
        this.expenses = expenses;
        this.approvals = approvals;
    }

    @GetMapping("/expenses")
    List<ExpenseDto> list(@AuthenticationPrincipal AppUser u, @RequestParam(defaultValue = "false") boolean all,
                          @RequestParam(required = false) String status, @RequestParam(required = false) String q) {
        return expenses.list(u, all, status, q);
    }

    @GetMapping("/expenses/summary")
    Summary summary(@AuthenticationPrincipal AppUser u, @RequestParam(defaultValue = "false") boolean all) { return expenses.summary(u, all); }

    @GetMapping("/dashboard")
    DashboardDto dashboard(@AuthenticationPrincipal AppUser u) { return expenses.dashboard(u); }

    @GetMapping("/expenses/export")
    ResponseEntity<byte[]> export(@AuthenticationPrincipal AppUser u, @RequestParam(defaultValue = "false") boolean all) {
        byte[] body = expenses.exportCsv(u, all).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"expenses.csv\"").body(body);
    }

    @GetMapping("/expenses/{id:\\d+}")
    ExpenseDto get(@AuthenticationPrincipal AppUser u, @PathVariable Long id) { return expenses.get(u, id); }

    @PostMapping("/expenses")
    ExpenseDto create(@AuthenticationPrincipal AppUser u, @Valid @RequestBody ExpenseRequest r) { return expenses.create(u, r); }

    @PutMapping("/expenses/{id:\\d+}")
    ExpenseDto update(@AuthenticationPrincipal AppUser u, @PathVariable Long id, @Valid @RequestBody ExpenseRequest r) {
        return expenses.update(u, id, r);
    }

    @DeleteMapping("/expenses/{id:\\d+}")
    void delete(@AuthenticationPrincipal AppUser u, @PathVariable Long id) { expenses.delete(u, id); }

    @PostMapping("/expenses/{id:\\d+}/submit")
    ExpenseDto submit(@AuthenticationPrincipal AppUser u, @PathVariable Long id) { return expenses.submit(u, id); }

    @PostMapping(value = "/expenses/{id:\\d+}/receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ExpenseDto receipt(@AuthenticationPrincipal AppUser u, @PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return expenses.attachReceipt(u, id, file);
    }

    @GetMapping("/expenses/{id:\\d+}/receipt")
    ResponseEntity<Resource> downloadReceipt(@AuthenticationPrincipal AppUser u, @PathVariable Long id) throws java.io.IOException {
        var f = expenses.receipt(u, id);
        String type = Files.probeContentType(f.path());
        return ResponseEntity.ok()
                .contentType(type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(f.name(), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(f.path()));
    }

    // ----- approvals -----

    @GetMapping("/approvals")
    List<ApprovalRow> inbox(@AuthenticationPrincipal AppUser u, @RequestParam(defaultValue = "pending") String view) {
        return approvals.inbox(u, view);
    }

    @PostMapping("/expenses/{id:\\d+}/decision")
    void decide(@AuthenticationPrincipal AppUser u, @PathVariable Long id, @Valid @RequestBody DecisionRequest r) {
        approvals.decide(u, id, r.action(), r.comment());
    }

    @PostMapping("/expenses/{id:\\d+}/override")
    @PreAuthorize("hasRole('ADMIN')")
    void override(@AuthenticationPrincipal AppUser u, @PathVariable Long id, @Valid @RequestBody DecisionRequest r) {
        approvals.override(u, id, r.action(), r.comment());
    }
}
