package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import com.pawcare.entity.DailyCapacityLock;
import com.pawcare.entity.KennelType;
import com.pawcare.repository.DailyCapacityLockRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CapacityLockServiceTest {

  @Mock private DailyCapacityLockRepository lockRepository;

  @Test
  void insertsIgnoreThenAcquiresPessimisticWriteLock() {
    LocalDate date = LocalDate.of(2026, 12, 26);
    DailyCapacityLock lock = new DailyCapacityLock();
    lock.setId(1L);
    lock.setCheckInDate(date);
    lock.setKennelType(KennelType.SMALL);

    when(lockRepository.insertIgnore(date, "SMALL")).thenReturn(1);
    when(lockRepository.findForUpdate(date, KennelType.SMALL)).thenReturn(Optional.of(lock));

    CapacityLockService service = new CapacityLockService(lockRepository);
    DailyCapacityLock acquired = service.acquireLock(date, KennelType.SMALL);

    assertThat(acquired).isSameAs(lock);
    InOrder order = inOrder(lockRepository);
    order.verify(lockRepository).insertIgnore(date, "SMALL");
    order.verify(lockRepository).findForUpdate(date, KennelType.SMALL);
  }

  @Test
  void throwsIllegalStateIfLockRowMissingAfterInsertIgnore() {
    LocalDate date = LocalDate.of(2026, 12, 26);
    when(lockRepository.insertIgnore(date, "LARGE")).thenReturn(0);
    when(lockRepository.findForUpdate(date, KennelType.LARGE)).thenReturn(Optional.empty());

    CapacityLockService service = new CapacityLockService(lockRepository);
    assertThatThrownBy(() -> service.acquireLock(date, KennelType.LARGE))
        .isInstanceOf(IllegalStateException.class);
  }
}
