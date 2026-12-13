package com.example.shop.inventory;

import com.example.shop.common.events.EventEnvelope;
import com.example.shop.common.events.InventoryRejected;
import com.example.shop.common.events.InventoryReserved;
import com.example.shop.common.events.OrderCreated;
import com.example.shop.common.events.PaymentFailed;
import com.example.shop.common.events.Topics;
import com.example.shop.common.messaging.EventCodec;
import com.example.shop.common.messaging.IdempotencyGuard;
import com.example.shop.common.messaging.OutboxWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock StockRepository stockRepository;
    @Mock ReservationRepository reservationRepository;
    @Mock OutboxWriter outbox;
    @Mock IdempotencyGuard guard;

    private final EventCodec codec = new EventCodec(JsonMapper.builder().build());
    private InventoryService service;
    private final UUID orderId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new InventoryService(stockRepository, reservationRepository, outbox, guard, codec);
        // afterCommit() registers a synchronization, which needs an active one outside Spring
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private EventEnvelope orderCreated(String productId, int qty) {
        return codec.wrap(orderId, new OrderCreated(orderId, "C-1", productId, qty, new BigDecimal("99.00")));
    }

    @Test
    void reservesStockWhenAvailable() {
        when(guard.firstTime(any())).thenReturn(true);
        when(stockRepository.tryReserve("P-100", 3)).thenReturn(1);

        service.on(orderCreated("P-100", 3));

        verify(reservationRepository).save(any(Reservation.class));
        verify(outbox).append(eq(Topics.INVENTORY_EVENTS), eq(orderId), any(InventoryReserved.class));
    }

    @Test
    void rejectsWhenOutOfStock() {
        when(guard.firstTime(any())).thenReturn(true);
        when(stockRepository.tryReserve("P-200", 1)).thenReturn(0);
        when(stockRepository.existsById("P-200")).thenReturn(true);

        service.on(orderCreated("P-200", 1));

        verify(reservationRepository, never()).save(any());
        verify(outbox).append(eq(Topics.INVENTORY_EVENTS), eq(orderId), any(InventoryRejected.class));
    }

    @Test
    void duplicateEventIsIgnored() {
        when(guard.firstTime(any())).thenReturn(false);

        service.on(orderCreated("P-100", 1));

        verifyNoInteractions(stockRepository, reservationRepository, outbox);
    }

    @Test
    void duplicateOrderWithNewEventIdIsIgnored() {
        when(guard.firstTime(any())).thenReturn(true);
        when(reservationRepository.existsById(orderId)).thenReturn(true);

        service.on(orderCreated("P-100", 1));

        verify(stockRepository, never()).tryReserve(anyString(), anyInt());
        verifyNoInteractions(outbox);
    }

    @Test
    void paymentFailureReleasesReservation() {
        Reservation reservation = new Reservation(orderId, "P-100", 3);
        when(guard.firstTime(any())).thenReturn(true);
        when(reservationRepository.findById(orderId)).thenReturn(Optional.of(reservation));

        service.on(codec.wrap(orderId, new PaymentFailed(orderId, "declined")));

        verify(stockRepository).release("P-100", 3);
        assertThat(reservation.isActive()).isFalse();
    }
}