package com.apextrade.oms;

import com.apextrade.domain.Fill;

/** Callbacks from a venue / broker back into the OMS. */
public interface ExecutionListener {
    void onFill(Fill fill);

    void onCanceled(String orderId);

    void onReject(String orderId, String reason);
}
