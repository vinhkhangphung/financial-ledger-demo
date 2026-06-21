package vn.pvk.financialledgerdemo.infrastructure.projection;

import lombok.extern.slf4j.Slf4j;
import vn.pvk.financialledgerdemo.domain.event.Event;

import java.util.List;

@Slf4j
public class ProjectionUpdaterImpl implements ProjectionUpdater {
    @Override
    public void onEvent(Event event) {
        log.warn("Implementation for projection not found.");
    }

    @Override
    public void rebuildFrom(List<Event> allEvents) {
        log.warn("Implementation for projection not found.");
    }
}
