package org.example.nova_delivery_service.service;

import org.example.nova_delivery_service.domain.DeliveryAgentStatus;
import org.example.nova_delivery_service.domain.DeliveryEventType;
import org.example.nova_delivery_service.domain.DeliveryPendingReason;
import org.example.nova_delivery_service.domain.DeliveryStatus;
import org.example.nova_delivery_service.domain.DeliveryStatusTransitions;
import org.example.nova_delivery_service.dto.DeliveryRequests.Assignment;
import org.example.nova_delivery_service.dto.DeliveryRequests.Availability;
import org.example.nova_delivery_service.dto.DeliveryRequests.EventInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.LocationInput;
import org.example.nova_delivery_service.dto.DeliveryRequests.StatusUpdate;
import org.example.nova_delivery_service.dto.DeliveryResponses.AgentResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.DriverResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.EventResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.OrderResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.PageMeta;
import org.example.nova_delivery_service.dto.DeliveryResponses.PageResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingPointResponse;
import org.example.nova_delivery_service.dto.DeliveryResponses.TrackingResponse;
import org.example.nova_delivery_service.entity.DeliveryAgentEntity;
import org.example.nova_delivery_service.entity.DeliveryEventEntity;
import org.example.nova_delivery_service.entity.DeliveryLocationEntity;
import org.example.nova_delivery_service.entity.DeliveryOrderEntity;
import org.example.nova_delivery_service.repository.DeliveryAgentRepository;
import org.example.nova_delivery_service.repository.DeliveryEventRepository;
import org.example.nova_delivery_service.repository.DeliveryLocationRepository;
import org.example.nova_delivery_service.repository.DeliveryOrderRepository;
import org.example.nova_delivery_service.client.OrderStatusCallbackClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DeliveryService {
    private static final List<DeliveryStatus> TERMINAL_STATUSES =
            List.of(DeliveryStatus.delivered, DeliveryStatus.cancelled, DeliveryStatus.failed);

    private final DeliveryAgentRepository agents;
    private final DeliveryOrderRepository orders;
    private final DeliveryEventRepository events;
    private final DeliveryLocationRepository locations;
    private final OrderStatusCallbackClient callbackClient;
    private final DeliveryCallbackOutboxService callbackOutboxService;

    public DeliveryService(
            DeliveryAgentRepository agents,
            DeliveryOrderRepository orders,
            DeliveryEventRepository events,
            DeliveryLocationRepository locations,
            OrderStatusCallbackClient callbackClient
    ) {
        this(agents, orders, events, locations, callbackClient, null);
    }

    @Autowired
    public DeliveryService(
            DeliveryAgentRepository agents,
            DeliveryOrderRepository orders,
            DeliveryEventRepository events,
            DeliveryLocationRepository locations,
            OrderStatusCallbackClient callbackClient,
            DeliveryCallbackOutboxService callbackOutboxService
    ) {
        this.agents = agents;
        this.orders = orders;
        this.events = events;
        this.locations = locations;
        this.callbackClient = callbackClient;
        this.callbackOutboxService = callbackOutboxService;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listAssignedOrders(
            UUID agentId,
            DeliveryStatus status,
            int page,
            int limit
    ) {
        Pageable pageable = pageable(page, limit);
        Page<DeliveryOrderEntity> result = status == null
                ? orders.findByAssignedAgentId(agentId, pageable)
                : orders.findByAssignedAgentIdAndStatus(agentId, status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toOrderResponse).toList(),
                pageMeta(result)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listSellerDeliveries(
            UUID storeId,
            DeliveryStatus status,
            int page,
            int limit
    ) {
        Pageable pageable = pageable(page, limit);
        Page<DeliveryOrderEntity> result = status == null
                ? orders.findByStoreId(storeId, pageable)
                : orders.findByStoreIdAndStatus(storeId, status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toOrderResponse).toList(),
                pageMeta(result)
        );
    }

    @Transactional(readOnly = true)
    public TrackingResponse getSellerDeliveryTracking(String orderId, UUID storeId) {
        DeliveryOrderEntity order = requireOrder(orderId);
        if (order.getStoreId() == null || !order.getStoreId().equals(storeId)) {
            throw notFound();
        }
        return tracking(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getAssignedOrder(String orderId, UUID agentId) {
        return toOrderResponse(requireAssignedOrder(orderId, agentId));
    }

    @Transactional
    public OrderResponse updateStatus(String orderId, UUID agentId, StatusUpdate update) {
        DeliveryOrderEntity order = requireLockedAssignedOrder(orderId, agentId);
        validatePendingReason(update.status(), update.pendingReason());
        changeStatus(order, update.status(), update.pendingReason());
        events.save(new DeliveryEventEntity(
                orderId,
                agentId,
                agentId,
                DeliveryEventType.status_changed,
                update.status(),
                update.pendingReason(),
                update.message(),
                null,
                null,
                Instant.now()
        ));
        orders.save(order);
        refreshAgentAvailability(agentId);
        notifyOrderStatus(orderId, update.status());
        return toOrderResponse(order);
    }

    @Transactional
    public EventResponse recordEvent(String orderId, UUID agentId, EventInput input) {
        if (input.orderId() != null && !input.orderId().equals(orderId)) {
            throw badRequest("Event orderId must match the request path");
        }

        DeliveryOrderEntity order = requireLockedAssignedOrder(orderId, agentId);
        EventState state = resolveEventState(input);
        if (state.status() != null) {
            validatePendingReason(state.status(), state.pendingReason());
            changeStatus(order, state.status(), state.pendingReason());
        } else if (input.pendingReason() != null) {
            throw badRequest("pendingReason requires a pending status");
        }

        Instant now = Instant.now();
        Instant locationTime = input.location() == null
                ? null
                : input.location().timestamp() == null ? now : input.location().timestamp();
        if (locationTime != null && locationTime.isAfter(now.plus(Duration.ofMinutes(5)))) {
            throw badRequest("Location timestamp cannot be more than five minutes in the future");
        }

        if (input.location() != null) {
            saveLocation(order, agentId, input.location(), locationTime);
        }

        DeliveryEventEntity event = events.save(new DeliveryEventEntity(
                orderId,
                agentId,
                agentId,
                input.type(),
                state.status(),
                state.pendingReason(),
                input.message(),
                input.location(),
                locationTime,
                now
        ));
        orders.save(order);
        refreshAgentAvailability(agentId);
        if (state.status() != null) {
            notifyOrderStatus(orderId, state.status());
        }
        return toEventResponse(event);
    }

    @Transactional(readOnly = true)
    public TrackingResponse getAgentTracking(String orderId, UUID agentId) {
        return tracking(requireAssignedOrder(orderId, agentId));
    }

    @Transactional(readOnly = true)
    public TrackingResponse getAdminTracking(String orderId) {
        return tracking(requireOrder(orderId));
    }

    @Transactional(readOnly = true)
    public TrackingResponse getBuyerTracking(String orderId, UUID buyerId) {
        DeliveryOrderEntity order = requireOrder(orderId);
        if (order.getBuyerId() == null || !order.getBuyerId().equals(buyerId)) {
            throw notFound();
        }
        return tracking(order);
    }

    @Transactional
    public AgentResponse getAgentProfile(UUID agentId) {
        DeliveryAgentEntity agent = agents.findById(agentId)
                .orElseGet(() -> agents.save(new DeliveryAgentEntity(agentId, "Delivery agent")));
        return toAgentResponse(agent);
    }

    @Transactional
    public AgentResponse updateAgentAvailability(UUID agentId, Availability availability) {
        DeliveryAgentEntity agent = agents.findLockedById(agentId)
                .orElseThrow(DeliveryService::notFound);
        if (agent.getStatus() == DeliveryAgentStatus.suspended) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Suspended delivery agents cannot change availability");
        }
        if (availability == Availability.available && hasActiveAssignments(agentId)) {
            throw badRequest("An agent with active deliveries cannot become available");
        }
        agent.setStatus(availability.toAgentStatus());
        return toAgentResponse(agents.save(agent));
    }

    @Transactional(readOnly = true)
    public PageResponse<AgentResponse> listAgents(DeliveryAgentStatus status, int page, int limit) {
        Pageable pageable = pageable(page, limit);
        Page<DeliveryAgentEntity> result = status == null
                ? agents.findAll(pageable)
                : agents.findByStatus(status, pageable);
        return new PageResponse<>(
                result.getContent().stream().map(this::toAgentResponse).toList(),
                pageMeta(result)
        );
    }

    @Transactional
    public OrderResponse assignOrder(String orderId, UUID adminId, Assignment assignment) {
        if (orderId == null || orderId.isBlank() || orderId.length() > 120) {
            throw badRequest("Order id must contain between 1 and 120 characters");
        }

        DeliveryAgentEntity agent = agents.findLockedById(assignment.deliveryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery agent not found"));
        DeliveryOrderEntity order = orders.findLockedById(orderId).orElse(null);
        if (order != null && order.getAssignedAgentId() != null
                && order.getAssignedAgentId().equals(agent.getId())) {
            return toOrderResponse(order);
        }
        if (agent.getStatus() != DeliveryAgentStatus.available) {
            throw badRequest("Only available delivery agents can be assigned");
        }
        if (order == null) {
            order = orders.save(new DeliveryOrderEntity(orderId));
        } else if (TERMINAL_STATUSES.contains(order.getStatus())) {
            throw badRequest("A completed delivery cannot be reassigned");
        }

        UUID previousAgentId = order.getAssignedAgentId();
        order.assignTo(agent.getId());
        orders.saveAndFlush(order);
        agent.setStatus(DeliveryAgentStatus.busy);
        agents.save(agent);

        if (previousAgentId != null) {
            refreshAgentAvailability(previousAgentId);
        }

        events.save(new DeliveryEventEntity(
                orderId,
                agent.getId(),
                adminId,
                DeliveryEventType.assigned,
                order.getStatus(),
                order.getPendingReason(),
                null,
                null,
                null,
                Instant.now()
        ));
        return toOrderResponse(order);
    }

    @Transactional
    public void registerOrder(String orderId, UUID buyerId, UUID storeId) {
        if (orderId == null || orderId.isBlank() || orderId.length() > 120) {
            throw badRequest("Order id must contain between 1 and 120 characters");
        }
        if (buyerId == null) {
            throw badRequest("Buyer id is required");
        }
        if (storeId == null) {
            throw badRequest("Store id is required");
        }
        DeliveryOrderEntity order = orders.findLockedById(orderId).orElse(null);
        if (order == null) {
            order = new DeliveryOrderEntity(orderId);
            order.setBuyerIdForRegistration(buyerId);
            order.setStoreIdForRegistration(storeId);
            orders.save(order);
            return;
        }
        if (order.getBuyerId() == null) {
            order.setBuyerIdForRegistration(buyerId);
            orders.save(order);
        } else if (!order.getBuyerId().equals(buyerId)) {
            throw badRequest("Order is already registered to a different buyer");
        }
        if (order.getStoreId() == null) {
            order.setStoreIdForRegistration(storeId);
            orders.save(order);
        } else if (!order.getStoreId().equals(storeId)) {
            throw badRequest("Order is already registered to a different store");
        }
    }

    private void notifyOrderStatus(String orderId, DeliveryStatus status) {
        String targetStatus = status == DeliveryStatus.processing
                ? "out_of_delivery"
                : status == DeliveryStatus.delivered ? "delivered" : null;
        if (targetStatus == null) return;
        if (callbackOutboxService != null) {
            callbackOutboxService.enqueue(orderId, targetStatus);
            return;
        }
        callbackClient.send(orderId, targetStatus);
    }

    private EventState resolveEventState(EventInput input) {
        if (input.type() == null) {
            throw badRequest("Event type is required");
        }
        if (input.type() == DeliveryEventType.assigned) {
            throw badRequest("Delivery agents cannot create assignment events");
        }
        if (input.type() == DeliveryEventType.status_changed && input.status() == null) {
            throw badRequest("status_changed events require a status");
        }

        DeliveryStatus eventStatus = input.status();
        DeliveryPendingReason reason = input.pendingReason();
        switch (input.type()) {
            case delivery_completed -> {
                requireCompatibleStatus(eventStatus, DeliveryStatus.delivered);
                requireCompatibleReason(reason, null);
                eventStatus = DeliveryStatus.delivered;
                reason = null;
            }
            case delivery_failed -> {
                requireCompatibleStatus(eventStatus, DeliveryStatus.failed);
                requireCompatibleReason(reason, null);
                eventStatus = DeliveryStatus.failed;
                reason = null;
            }
            case traffic_delay -> {
                requireCompatibleStatus(eventStatus, DeliveryStatus.pending);
                requireCompatibleReason(reason, DeliveryPendingReason.traffic);
                eventStatus = DeliveryStatus.pending;
                reason = DeliveryPendingReason.traffic;
            }
            case vehicle_issue -> {
                requireCompatibleStatus(eventStatus, DeliveryStatus.pending);
                requireCompatibleReason(reason, DeliveryPendingReason.vehicle_issue);
                eventStatus = DeliveryStatus.pending;
                reason = DeliveryPendingReason.vehicle_issue;
            }
            case status_changed -> {
            }
            default -> {
                if (eventStatus != null || reason != null) {
                    throw badRequest("Only status events may include status or pendingReason");
                }
            }
        }

        if (input.type() == DeliveryEventType.location_updated && input.location() == null) {
            throw badRequest("location_updated events require a location");
        }
        return new EventState(eventStatus, reason);
    }

    private void requireCompatibleStatus(DeliveryStatus supplied, DeliveryStatus expected) {
        if (supplied != null && supplied != expected) {
            throw badRequest("The event type does not match the supplied status");
        }
    }

    private void requireCompatibleReason(DeliveryPendingReason supplied, DeliveryPendingReason expected) {
        if (supplied != null && supplied != expected) {
            throw badRequest("The event type does not match the supplied pendingReason");
        }
    }

    private void validatePendingReason(DeliveryStatus status, DeliveryPendingReason reason) {
        if (status != DeliveryStatus.pending && reason != null) {
            throw badRequest("pendingReason is only valid when status is pending");
        }
    }

    private void changeStatus(
            DeliveryOrderEntity order,
            DeliveryStatus status,
            DeliveryPendingReason reason
    ) {
        if (!DeliveryStatusTransitions.allows(order.getStatus(), status)) {
            throw badRequest("Invalid delivery status transition: " + order.getStatus() + " to " + status);
        }
        order.updateStatus(status, reason);
    }

    private void saveLocation(
            DeliveryOrderEntity order,
            UUID agentId,
            LocationInput location,
            Instant timestamp
    ) {
        locations.save(new DeliveryLocationEntity(order.getOrderId(), location, timestamp));
        if (order.getCurrentLocationAt() == null || timestamp.isAfter(order.getCurrentLocationAt())) {
            order.updateLocation(location, timestamp);
            DeliveryAgentEntity agent = requireAgent(agentId);
            if (agent.getLastLocationAt() == null || timestamp.isAfter(agent.getLastLocationAt())) {
                agent.updateLocation(location, timestamp);
                agents.save(agent);
            }
        }
    }

    private void refreshAgentAvailability(UUID agentId) {
        DeliveryAgentEntity agent = agents.findLockedById(agentId).orElse(null);
        if (agent == null || agent.getStatus() != DeliveryAgentStatus.busy || hasActiveAssignments(agentId)) {
            return;
        }
        agent.setStatus(DeliveryAgentStatus.available);
        agents.save(agent);
    }

    private boolean hasActiveAssignments(UUID agentId) {
        return orders.countByAssignedAgentIdAndStatusNotIn(agentId, TERMINAL_STATUSES) > 0;
    }

    private DeliveryOrderEntity requireLockedAssignedOrder(String orderId, UUID agentId) {
        DeliveryOrderEntity order = orders.findLockedById(orderId).orElseThrow(DeliveryService::notFound);
        if (!agentId.equals(order.getAssignedAgentId())) {
            throw notFound();
        }
        return order;
    }

    private DeliveryOrderEntity requireAssignedOrder(String orderId, UUID agentId) {
        DeliveryOrderEntity order = requireOrder(orderId);
        if (!agentId.equals(order.getAssignedAgentId())) {
            throw notFound();
        }
        return order;
    }

    private DeliveryOrderEntity requireOrder(String orderId) {
        return orders.findById(orderId).orElseThrow(DeliveryService::notFound);
    }

    private DeliveryAgentEntity requireAgent(UUID agentId) {
        return agents.findById(agentId).orElseThrow(DeliveryService::notFound);
    }

    private OrderResponse toOrderResponse(DeliveryOrderEntity order) {
        return new OrderResponse(order.getOrderId(), order.getAssignedAgentId(), tracking(order));
    }

    private TrackingResponse tracking(DeliveryOrderEntity order) {
        TrackingPointResponse current = order.getCurrentLocationAt() == null
                ? null
                : new TrackingPointResponse(
                        null,
                        order.getCurrentLatitude(),
                        order.getCurrentLongitude(),
                        order.getCurrentLocationAt(),
                        order.getCurrentAccuracy(),
                        order.getCurrentSpeed(),
                        order.getCurrentHeading()
                );
        DeliveryAgentEntity assignedAgent = order.getAssignedAgentId() == null
                ? null
                : agents.findById(order.getAssignedAgentId()).orElse(null);
        DriverResponse driver = assignedAgent == null
                ? null
                : new DriverResponse(
                        assignedAgent.getId(),
                        assignedAgent.getName(),
                        assignedAgent.getPhone(),
                        assignedAgent.getVehicle()
                );
        List<TrackingPointResponse> history = locations
                .findByOrderIdOrderByRecordedAtAsc(order.getOrderId())
                .stream()
                .map(this::toTrackingPoint)
                .toList();
        List<EventResponse> eventHistory = events
                .findByOrderIdOrderByCreatedAtAsc(order.getOrderId())
                .stream()
                .map(this::toEventResponse)
                .toList();
        return new TrackingResponse(
                order.getStatus(),
                order.getPendingReason(),
                current,
                order.getEstimatedDelivery(),
                driver,
                order.getUpdatedAt(),
                history,
                eventHistory
        );
    }

    private AgentResponse toAgentResponse(DeliveryAgentEntity agent) {
        TrackingPointResponse lastLocation = agent.getLastLocationAt() == null
                ? null
                : new TrackingPointResponse(
                        null,
                        agent.getLastLatitude(),
                        agent.getLastLongitude(),
                        agent.getLastLocationAt(),
                        agent.getLastAccuracy(),
                        agent.getLastSpeed(),
                        agent.getLastHeading()
                );
        return new AgentResponse(
                agent.getId(),
                agent.getName(),
                agent.getPhone(),
                agent.getStatus(),
                agent.getVehicle(),
                lastLocation
        );
    }

    private TrackingPointResponse toTrackingPoint(DeliveryLocationEntity location) {
        return new TrackingPointResponse(
                location.getId(),
                location.getLatitude(),
                location.getLongitude(),
                location.getRecordedAt(),
                location.getAccuracy(),
                location.getSpeed(),
                location.getHeading()
        );
    }

    private EventResponse toEventResponse(DeliveryEventEntity event) {
        TrackingPointResponse location = event.getLatitude() == null || event.getLongitude() == null
                ? null
                : new TrackingPointResponse(
                        null,
                        event.getLatitude(),
                        event.getLongitude(),
                        event.getLocationAt(),
                        event.getAccuracy(),
                        event.getSpeed(),
                        event.getHeading()
                );
        return new EventResponse(
                event.getId(),
                event.getOrderId(),
                event.getDeliveryId(),
                event.getActorId(),
                event.getType(),
                event.getStatus(),
                event.getPendingReason(),
                event.getMessage(),
                location,
                event.getCreatedAt()
        );
    }

    private Pageable pageable(int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100) {
            throw badRequest("page must be at least 1 and limit must be between 1 and 100");
        }
        return PageRequest.of(page - 1, limit);
    }

    private PageMeta pageMeta(Page<?> page) {
        return new PageMeta(
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery order not found");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record EventState(DeliveryStatus status, DeliveryPendingReason pendingReason) {
    }
}
