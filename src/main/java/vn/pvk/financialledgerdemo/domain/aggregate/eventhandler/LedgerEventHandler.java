package vn.pvk.financialledgerdemo.domain.aggregate.eventhandler;

import vn.pvk.financialledgerdemo.domain.aggregate.BaseAggregate;
import vn.pvk.financialledgerdemo.domain.event.Event;

@FunctionalInterface
public interface LedgerEventHandler<E extends Event> {

    /**
     * The apply function return void, thus it must create side effect to the state of the aggregate
     * @param event event to be processed
     */
    void apply(E event);
}
