package com.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.payroll.enums.ItemStatus;
import com.payroll.enums.ItemType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "variable_item")
@Getter
@Setter
@NoArgsConstructor
public class VariableItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payroll_file_id", nullable = false)
    private PayrollFile payrollFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ItemType type;

    // Montant (BONUS, DEDUCTION, ADVANCE) ou durée (OVERTIME, ABSENCE)
    @Column(name = "amount_or_duration", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountOrDuration;

    @Column(nullable = false)
    private LocalDate period;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private ItemStatus status = ItemStatus.PENDING;
}
