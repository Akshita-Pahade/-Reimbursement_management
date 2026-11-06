package com.expenseflow.web;

import com.expenseflow.domain.AppUser;
import com.expenseflow.service.Dto.NotificationDto;
import com.expenseflow.service.NotificationService;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) { this.notifications = notifications; }

    @GetMapping
    Map<String, Object> list(@AuthenticationPrincipal AppUser u) {
        List<NotificationDto> items = notifications.list(u);
        return Map.of("items", items, "unread", notifications.unread(u));
    }

    @PostMapping("/read-all")
    void readAll(@AuthenticationPrincipal AppUser u) { notifications.markAllRead(u); }
}
