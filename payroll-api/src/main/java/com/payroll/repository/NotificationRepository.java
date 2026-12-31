package com.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    List<Notification> findByUserIdOrderBySentAtDescIdDesc(Integer userId);

    List<Notification> findByUserIdAndReadFalseOrderBySentAtDescIdDesc(Integer userId);
}