package com.expenseflow.service;

import com.expenseflow.domain.AppUser;
import com.expenseflow.domain.Notification;
import com.expenseflow.repo.Repos.NotificationRepo;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepo repo;

    public NotificationService(NotificationRepo repo) { this.repo = repo; }

    public void notify(AppUser user, String message, Long expenseId) {
        repo.save(new Notification(user, message, expenseId));
    }

    @Transactional(readOnly = true)
    public List<Dto.NotificationDto> list(AppUser user) {
        return repo.findTop30ByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(n -> new Dto.NotificationDto(n.getId(), n.getMessage(), n.getExpenseId(), n.isRead(), n.getCreatedAt()))
                .toList();
    }

    public long unread(AppUser user) { return repo.countByUserIdAndReadFalse(user.getId()); }

    @Transactional
    public void markAllRead(AppUser user) {
        repo.findByUserIdAndReadFalse(user.getId()).forEach(n -> n.setRead(true));
    }
}
