package com.pawcare.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;

/**
 * Row-level lock anchor per (check_in_date, kennel_type) to serialize capacity checks.
 */
@Entity
@Table(
    name = "daily_capacity_locks",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_daily_capacity_lock",
            columnNames = {"check_in_date", "kennel_type"}))
public class DailyCapacityLock {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "check_in_date", nullable = false)
  private LocalDate checkInDate;

  @Enumerated(EnumType.STRING)
  @Column(name = "kennel_type", nullable = false, length = 10)
  private KennelType kennelType;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public LocalDate getCheckInDate() {
    return checkInDate;
  }

  public void setCheckInDate(LocalDate checkInDate) {
    this.checkInDate = checkInDate;
  }

  public KennelType getKennelType() {
    return kennelType;
  }

  public void setKennelType(KennelType kennelType) {
    this.kennelType = kennelType;
  }
}
