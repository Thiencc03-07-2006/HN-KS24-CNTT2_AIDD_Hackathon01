package com.pawcare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pawcare.repository.StayRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.SmartInitializingSingleton;

@ExtendWith(MockitoExtension.class)
class CompletedStayBackfillTest {

  @Mock private StayRepository stayRepository;

  @Test
  void afterSingletonsInstantiatedCallsBackfillExactlyOnce() {
    when(stayRepository.backfillCompletedFinalAmounts()).thenReturn(1);
    CompletedStayBackfillService service = new CompletedStayBackfillService(stayRepository);
    CompletedStayBackfillRunner runner = new CompletedStayBackfillRunner(service);

    assertThat(runner).isInstanceOf(SmartInitializingSingleton.class);
    runner.afterSingletonsInstantiated();

    verify(stayRepository, times(1)).backfillCompletedFinalAmounts();
  }

  @Test
  void propagatesExceptionWhenBackfillFails() {
    when(stayRepository.backfillCompletedFinalAmounts())
        .thenThrow(new IllegalStateException("Backfill query failed"));
    CompletedStayBackfillService service = new CompletedStayBackfillService(stayRepository);
    CompletedStayBackfillRunner runner = new CompletedStayBackfillRunner(service);

    assertThatThrownBy(runner::afterSingletonsInstantiated)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Backfill query failed");

    verify(stayRepository, times(1)).backfillCompletedFinalAmounts();
  }
}
