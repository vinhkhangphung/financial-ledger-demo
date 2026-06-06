package vn.pvk.financialledgerdemo.infrastructure.repository.eventstore;

import vn.pvk.financialledgerdemo.domain.event.Event;

import java.util.List;

public interface EventStore {
    List<Event> loadStream(String aggregateId);
    List<Event> loadAll();
    void append(String aggregateId, Long expectedVersion, List<Event> events);
    Long getStreamVersion(String aggregateId);
}
