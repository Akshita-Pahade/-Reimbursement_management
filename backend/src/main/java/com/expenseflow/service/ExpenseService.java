package com.expenseflow.service;

import com.expenseflow.domain.*;
import com.expenseflow.domain.Expense.Status;
import com.expenseflow.repo.Repos.ApprovalRepo;
import com.expenseflow.repo.Repos.ExpenseRepo;
import com.expenseflow.service.Dto.*;
import com.expenseflow.web.ApiException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ExpenseService {
    public static final List<String> CATEGORIES = List.of("Food & Dining", "Travel", "Accommodation", "Transport",
            "Software & Subscriptions", "Office Supplies", "Equipment", "Training", "Client Entertainment", "Miscellaneous");

    private final ExpenseRepo expenses;
    private final ApprovalRepo approvals;
    private final ApprovalService approvalService;
    private final CurrencyService currency;
    private final Path uploadDir;

    public ExpenseService(ExpenseRepo expenses, ApprovalRepo approvals, ApprovalService approvalService,
                          CurrencyService currency, @Value("${app.upload-dir}") String uploadDir) throws IOException {
        this.expenses = expenses;
        this.approvals = approvals;
        this.approvalService = approvalService;
        this.currency = currency;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadDir);
    }

    // ---------- queries ----------

    @Transactional(readOnly = true)
    public List<ExpenseDto> list(AppUser user, boolean all, String status, String q) {
        List<Expense> src = all && user.getRole() == AppUser.Role.ADMIN
                ? expenses.findByCompanyIdOrderByCreatedAtDesc(user.getCompany().getId())
                : expenses.findByOwnerIdOrderByCreatedAtDesc(user.getId());
        String needle = q == null ? "" : q.trim().toLowerCase();
        return src.stream()
                .filter(e -> status == null || status.isBlank() || e.getStatus().name().equalsIgnoreCase(status))
                .filter(e -> needle.isEmpty() || contains(e.getDescription(), needle) || contains(e.getCategory(), needle)
                        || contains(e.getOwner().getName(), needle) || contains(e.getPaidBy(), needle))
                .map(e -> toDto(e, user)).toList();
    }

    @Transactional(readOnly = true)
    public ExpenseDto get(AppUser user, Long id) {
        return toDto(visible(user, id), user);
    }

    @Transactional(readOnly = true)
    public Summary summary(AppUser user, boolean all) {
        return summarize(scope(user, all), user.getCompany().getCurrency());
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard(AppUser user) {
        boolean all = user.getRole() == AppUser.Role.ADMIN;
        List<Expense> src = scope(user, all);
        String base = user.getCompany().getCurrency();
        List<Expense> counted = src.stream().filter(e -> e.getStatus() == Status.WAITING_APPROVAL || e.getStatus() == Status.APPROVED).toList();

        Map<String, BigDecimal> byCat = new TreeMap<>();
        counted.forEach(e -> byCat.merge(e.getCategory(), inBase(e, base), BigDecimal::add));
        List<Slice> cats = byCat.entrySet().stream().map(x -> new Slice(x.getKey(), x.getValue()))
                .sorted((a, b) -> b.value().compareTo(a.value())).toList();

        YearMonth now = YearMonth.now();
        Map<YearMonth, BigDecimal> months = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) months.put(now.minusMonths(i), BigDecimal.ZERO);
        counted.forEach(e -> months.computeIfPresent(YearMonth.from(e.getExpenseDate()), (k, v) -> v.add(inBase(e, base))));
        List<Slice> monthly = months.entrySet().stream().map(x -> new Slice(x.getKey().getMonth().name().substring(0, 3), x.getValue())).toList();

        long pending = approvals.countByApproverIdAndStatus(user.getId(), ExpenseApproval.Status.PENDING);
        List<ExpenseDto> recent = src.stream().limit(5).map(e -> toDto(e, user)).toList();
        return new DashboardDto(summarize(src, base), cats, monthly, pending, all ? "COMPANY" : "PERSONAL", recent);
    }

    @Transactional(readOnly = true)
    public String exportCsv(AppUser user, boolean all) {
        String base = user.getCompany().getCurrency();
        StringBuilder sb = new StringBuilder("ID,Date,Employee,Description,Category,Paid By,Amount,Currency,Amount (" + base + "),Status\n");
        for (Expense e : scope(user, all)) {
            sb.append(e.getId()).append(',').append(e.getExpenseDate()).append(',').append(csv(e.getOwner().getName())).append(',')
              .append(csv(e.getDescription())).append(',').append(csv(e.getCategory())).append(',').append(csv(e.getPaidBy())).append(',')
              .append(e.getAmount()).append(',').append(e.getCurrency()).append(',').append(inBase(e, base)).append(',')
              .append(e.getStatus()).append('\n');
        }
        return sb.toString();
    }

    // ---------- commands ----------

    @Transactional
    public ExpenseDto create(AppUser user, ExpenseRequest r) {
        Expense e = new Expense(user);
        apply(e, r, user);
        return toDto(expenses.save(e), user);
    }

    @Transactional
    public ExpenseDto update(AppUser user, Long id, ExpenseRequest r) {
        Expense e = editable(user, id);
        apply(e, r, user);
        return toDto(e, user);
    }

    @Transactional
    public void delete(AppUser user, Long id) {
        Expense e = editable(user, id);
        deleteFile(e);
        expenses.delete(e);
    }

    @Transactional
    public ExpenseDto submit(AppUser user, Long id) {
        Expense e = editable(user, id);
        if (e.getAmount() == null || e.getAmount().signum() <= 0) throw ApiException.bad("Enter an amount before submitting");
        approvalService.start(e);
        return toDto(e, user);
    }

    @Transactional
    public ExpenseDto attachReceipt(AppUser user, Long id, MultipartFile file) {
        Expense e = editable(user, id);
        String type = file.getContentType() == null ? "" : file.getContentType();
        if (!(type.startsWith("image/") || type.equals("application/pdf"))) throw ApiException.bad("Receipt must be an image or PDF");
        try {
            deleteFile(e);
            String ext = type.equals("application/pdf") ? ".pdf" : "." + type.substring(6).replaceAll("[^a-z0-9]", "");
            String stored = UUID.randomUUID() + ext;
            Files.copy(file.getInputStream(), uploadDir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
            e.setReceiptPath(stored);
            e.setReceiptName(Optional.ofNullable(file.getOriginalFilename()).orElse("receipt" + ext));
        } catch (IOException ex) {
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the receipt");
        }
        return toDto(e, user);
    }

    public record ReceiptFile(Path path, String name) {}

    @Transactional(readOnly = true)
    public ReceiptFile receipt(AppUser user, Long id) {
        Expense e = visible(user, id);
        if (e.getReceiptPath() == null) throw ApiException.notFound("No receipt attached");
        Path p = uploadDir.resolve(e.getReceiptPath()).normalize();
        if (!p.startsWith(uploadDir) || !Files.exists(p)) throw ApiException.notFound("Receipt file is missing");
        return new ReceiptFile(p, e.getReceiptName());
    }

    // ---------- helpers ----------

    private void apply(Expense e, ExpenseRequest r, AppUser user) {
        if (r.expenseDate().isAfter(LocalDate.now().plusDays(1))) throw ApiException.bad("Expense date cannot be in the future");
        e.setDescription(r.description().trim());
        e.setCategory(r.category().trim());
        e.setExpenseDate(r.expenseDate());
        e.setPaidBy(r.paidBy() == null || r.paidBy().isBlank() ? user.getName() : r.paidBy().trim());
        e.setRemarks(r.remarks() == null || r.remarks().isBlank() ? null : r.remarks().trim());
        e.setAmount(r.amount());
        e.setCurrency(r.currency().toUpperCase());
    }

    private Expense editable(AppUser user, Long id) {
        Expense e = expenses.findById(id).orElseThrow(() -> ApiException.notFound("Expense not found"));
        if (!e.getOwner().getId().equals(user.getId())) throw ApiException.forbidden("This is not your expense");
        if (e.getStatus() != Status.DRAFT) throw ApiException.bad("Submitted expenses are read-only");
        return e;
    }

    private Expense visible(AppUser user, Long id) {
        Expense e = expenses.findById(id).filter(x -> x.getCompany().getId().equals(user.getCompany().getId()))
                .orElseThrow(() -> ApiException.notFound("Expense not found"));
        boolean ok = user.getRole() == AppUser.Role.ADMIN || e.getOwner().getId().equals(user.getId())
                || (e.getOwner().getManager() != null && e.getOwner().getManager().getId().equals(user.getId()))
                || e.getApprovals().stream().anyMatch(a -> a.getApprover().getId().equals(user.getId()));
        if (!ok) throw ApiException.forbidden("You cannot view this expense");
        return e;
    }

    private List<Expense> scope(AppUser user, boolean all) {
        return all && user.getRole() == AppUser.Role.ADMIN
                ? expenses.findByCompanyIdOrderByCreatedAtDesc(user.getCompany().getId())
                : expenses.findByOwnerIdOrderByCreatedAtDesc(user.getId());
    }

    private Summary summarize(List<Expense> src, String base) {
        Map<Status, BigDecimal> sums = new EnumMap<>(Status.class);
        Map<Status, Long> counts = src.stream().collect(Collectors.groupingBy(Expense::getStatus, Collectors.counting()));
        for (Status s : Status.values()) sums.put(s, BigDecimal.ZERO);
        src.forEach(e -> sums.merge(e.getStatus(), inBase(e, base), BigDecimal::add));
        return new Summary(sums.get(Status.DRAFT), sums.get(Status.WAITING_APPROVAL), sums.get(Status.APPROVED), sums.get(Status.REJECTED),
                counts.getOrDefault(Status.DRAFT, 0L), counts.getOrDefault(Status.WAITING_APPROVAL, 0L),
                counts.getOrDefault(Status.APPROVED, 0L), counts.getOrDefault(Status.REJECTED, 0L), base);
    }

    private BigDecimal inBase(Expense e, String base) {
        return currency.convert(e.getAmount(), e.getCurrency(), base);
    }

    ExpenseDto toDto(Expense e, AppUser viewer) {
        String base = e.getCompany().getCurrency();
        List<ApprovalStepDto> steps = e.getApprovals().stream()
                .map(a -> new ApprovalStepDto(a.getId(), a.getApprover().getId(), a.getApprover().getName(), a.getCapacity(),
                        a.isRequired(), a.getStatus().name(), a.getStage(), a.getComment(), a.getActedAt())).toList();
        boolean editable = e.getStatus() == Status.DRAFT && e.getOwner().getId().equals(viewer.getId());
        return new ExpenseDto(e.getId(), e.getOwner().getId(), e.getOwner().getName(), e.getDescription(), e.getCategory(),
                e.getExpenseDate(), e.getPaidBy(), e.getRemarks(), e.getAmount(), e.getCurrency(), inBase(e, base), base,
                e.getStatus().name(), e.getReceiptPath() != null, e.getReceiptName(), editable, e.getCreatedAt(),
                e.getSubmittedAt(), e.getMinApprovalPercentage(), steps);
    }

    private void deleteFile(Expense e) {
        if (e.getReceiptPath() == null) return;
        try { Files.deleteIfExists(uploadDir.resolve(e.getReceiptPath()).normalize()); } catch (IOException ignored) { }
        e.setReceiptPath(null);
        e.setReceiptName(null);
    }

    private static boolean contains(String s, String needle) { return s != null && s.toLowerCase().contains(needle); }

    private static String csv(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"");
        // Neutralise spreadsheet formula injection.
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v + "\"";
    }
}
