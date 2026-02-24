package com.racing.client;

import com.racing.dto.PointsResponse;
import com.racing.dto.WinnersPayload;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "slowClient", url = "${external-url}stable-slow")
public interface SlowExternalClient {

    @PostMapping("/points/earn")
    PointsResponse earnPoints();

    @PostMapping("/reporting/winners")
    void reportWinners(@RequestBody WinnersPayload payload);

}
