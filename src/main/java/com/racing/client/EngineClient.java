package com.racing.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EngineClient {

    private final FastExternalClient fast;
    private final SlowExternalClient slow;

    public EngineClient(FastExternalClient fast, SlowExternalClient slow) {
        this.fast = fast;
        this.slow = slow;
    }

    public int earnPoints() {
        try {
            return fast.earnPoints().points();
        } catch (Exception e) {
            return slow.earnPoints().points();
        }
    }
}
