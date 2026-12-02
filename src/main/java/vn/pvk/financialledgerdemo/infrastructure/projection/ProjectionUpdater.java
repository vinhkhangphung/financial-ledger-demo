package vn.pvk.financialledgerdemo.infrastructure.projection;

import vn.pvk.financialledgerdemo.domain.event.RecordedEvent;

public interface ProjectionUpdater {
    void onEvent(RecordedEvent recordedEvent);
}
