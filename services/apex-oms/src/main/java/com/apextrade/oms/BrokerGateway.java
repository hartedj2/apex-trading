package com.apextrade.oms;

import com.apextrade.domain.Order;

/**
 * Service-provider interface for outbound execution. Implementations: {@link SimulatedGateway} today; an
 * Alpaca/IBKR REST gateway first, then FIX 4.4 / OUCH direct-exchange gateways (see ADR 0002).
 */
public interface BrokerGateway {
    void setListener(ExecutionListener listener);

    void submit(Order order);

    void cancel(Order order);
}
