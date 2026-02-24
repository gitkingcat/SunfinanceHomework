package com.racing.client;

import com.racing.dto.Winner;
import com.racing.dto.WinnersPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class ReportingClient {

    private final FastExternalClient fast;
    private final SlowExternalClient slow;

    public ReportingClient(FastExternalClient fast, SlowExternalClient slow) {
        this.fast = fast;
        this.slow = slow;
    }

    public void reportWinners(UUID raceId, List<Winner> topDrivers) {
        WinnersPayload payload = new WinnersPayload(raceId, topDrivers);
        try {
            fast.reportWinners(payload);
        } catch (Exception e) {
            slow.reportWinners(payload);
        }
    }
}
