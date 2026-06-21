package vn.pvk.financialledgerdemo.infrastructure.projection;

import vn.pvk.financialledgerdemo.domain.event.Event;

import java.util.List;

public interface ProjectionUpdater {
    void onEvent(Event event);
    void rebuildFrom(List<Event> allEvents);
}
