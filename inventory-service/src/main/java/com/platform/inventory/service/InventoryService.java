package com.platform.inventory.service;

import com.platform.common.web.ServiceException;
import com.platform.inventory.domain.InventoryItem;
import com.platform.inventory.domain.InventoryReservation;
import com.platform.inventory.repository.InventoryItemRepository;
import com.platform.inventory.repository.InventoryReservationRepository;
import com.platform.inventory.web.InventoryDtos.InventoryResponse;
import com.platform.inventory.web.InventoryDtos.ReserveLine;
import com.platform.inventory.web.InventoryDtos.ReserveRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository itemRepository;
    private final InventoryReservationRepository reservationRepository;

    public InventoryService(
            InventoryItemRepository itemRepository,
            InventoryReservationRepository reservationRepository
    ) {
        this.itemRepository = itemRepository;
        this.reservationRepository = reservationRepository;
    }

    @Transactional(readOnly = true)
    public InventoryResponse getByProductId(UUID productId) {
        InventoryItem item = itemRepository.findById(productId)
                .orElseThrow(() -> ServiceException.notFound("Inventory not found for product: " + productId));
        return toResponse(item);
    }

    @Transactional
    public InventoryResponse restock(UUID productId, int quantity) {
        InventoryItem item = itemRepository.findById(productId)
                .orElseGet(() -> new InventoryItem(productId, 0));
        item.restock(quantity);
        return toResponse(itemRepository.save(item));
    }

    @Transactional
    public void reserve(ReserveRequest request) {
        if (reservationRepository.existsByOrderId(request.orderId())) {
            log.info("Inventory already reserved for order {}", request.orderId());
            return;
        }
        for (ReserveLine line : request.items()) {
            InventoryItem item = itemRepository.findById(line.productId())
                    .orElseThrow(() -> ServiceException.notFound("Inventory not found for product: " + line.productId()));
            item.reserve(line.quantity());
            itemRepository.save(item);
            reservationRepository.save(new InventoryReservation(
                    UUID.randomUUID(), request.orderId(), line.productId(), line.quantity()
            ));
        }
        log.info("Reserved inventory for order {}", request.orderId());
    }

    @Transactional
    public void commit(UUID orderId) {
        List<InventoryReservation> reservations = reservationRepository.findByOrderId(orderId);
        for (InventoryReservation r : reservations) {
            if (r.getStatus() != InventoryReservation.Status.RESERVED) {
                continue;
            }
            itemRepository.findById(r.getProductId()).ifPresent(item -> {
                item.commitReserved(r.getQuantity());
                itemRepository.save(item);
            });
            r.markCommitted();
            reservationRepository.save(r);
        }
        log.info("Committed inventory reservations for order {}", orderId);
    }

    @Transactional
    public void release(UUID orderId) {
        List<InventoryReservation> reservations = reservationRepository.findByOrderId(orderId);
        for (InventoryReservation r : reservations) {
            if (r.getStatus() != InventoryReservation.Status.RESERVED) {
                continue;
            }
            itemRepository.findById(r.getProductId()).ifPresent(item -> {
                item.releaseReserved(r.getQuantity());
                itemRepository.save(item);
            });
            r.markReleased();
            reservationRepository.save(r);
        }
        log.info("Released inventory reservations for order {}", orderId);
    }

    private static InventoryResponse toResponse(InventoryItem item) {
        return new InventoryResponse(item.getProductId(), item.getAvailableQuantity(), item.getReservedQuantity());
    }
}
