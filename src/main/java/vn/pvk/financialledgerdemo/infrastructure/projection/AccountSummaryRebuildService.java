package vn.pvk.financialledgerdemo.infrastructure.projection;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.ProjectionRebuildLock;
import vn.pvk.financialledgerdemo.infrastructure.repository.eventstore.EventStore;

@Service
@RequiredArgsConstructor
public class AccountSummaryRebuildService {
    private final ProjectionRebuildLock rebuildLock;
    private final AccountSummaryRepository repository;
    private final EventStore eventStore;
    private final ProjectionUpdater projectionUpdater;

    @Transactional
    public void rebuildAll() {
        rebuildLock.forRebuild();
        repository.deleteAll();
        for (String accountId : eventStore.listAggregateIds("ACCOUNT")) {
            for (var recorded : eventStore.loadStream(accountId)) {
                projectionUpdater.onEvent(recorded);
            }
        }
    }
}
