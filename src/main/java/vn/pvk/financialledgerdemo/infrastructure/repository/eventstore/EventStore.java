package vn.pvk.financialledgerdemo.infrastructure.repository.eventstore;

import vn.pvk.financialledgerdemo.domain.event.Event;
import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;

import java.util.List;

public interface EventStore {
    List<RecordedEvent> loadStream(String aggregateId);
    List<RecordedEvent> loadAll();
    List<String> listAggregateIds(String aggregateType);

    /** Appends only if the stream is at expectedVersion; use 0 for a new stream. */
    List<RecordedEvent> append(String aggregateId, long expectedVersion, List<Event> events);
    long getStreamVersion(String aggregateId);
}
