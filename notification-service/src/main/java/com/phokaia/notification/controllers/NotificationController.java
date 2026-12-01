package com.phokaia.notification.controllers;

import com.phokaia.notification.dtos.NotificationDTO;
import com.phokaia.notification.services.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService){
        this.notificationService = notificationService;
    }

    // GET /notifications?accountCode=TRYCUS88855185 → newest first
    @GetMapping
    public List<NotificationDTO.Response> getNotifications(@RequestParam String accountCode){
        return notificationService.getNotifications(accountCode);
    }
}
