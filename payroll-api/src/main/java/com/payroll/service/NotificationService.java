package com.payroll.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.dto.NotificationDto;
import com.payroll.entity.Notification;
import com.payroll.repository.NotificationRepository;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(Integer userId, boolean unreadOnly) {
        List<Notification> result = unreadOnly
                ? notifications.findByUserIdAndReadFalseOrderBySentAtDescIdDesc(userId)
                : notifications.findByUserIdOrderBySentAtDescIdDesc(userId);
        return result.stream().map(NotificationDto::from).toList();
    }

    @Transactional
    public NotificationDto markRead(Integer id, Integer userId) {
        Notification notification = notifications.findById(id)
                .filter(n -> n.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Notification introuvable : " + id));
        notification.setRead(true);
        return NotificationDto.from(notification);
    }
    
    @Transactional
    public int markAllRead(Integer userId) {
        List<Notification> unread = notifications.findByUserIdAndReadFalseOrderBySentAtDescIdDesc(userId);
        unread.forEach(n -> n.setRead(true));
        return unread.size();
    }
}