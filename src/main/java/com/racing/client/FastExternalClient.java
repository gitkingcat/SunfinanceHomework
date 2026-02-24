package com.racing.client;

import com.racing.dto.PointsResponse;
import com.racing.dto.WinnersPayload;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "fastClient", url = "${external-url}fragile-fast")
public interface FastExternalClient {

    @PostMapping("/points/earn")
    PointsResponse earnPoints();

    @PostMapping("/reporting/winners")
    void reportWinners(@RequestBody WinnersPayload payload);

}
