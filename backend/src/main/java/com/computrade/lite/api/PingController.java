package com.computrade.lite.api;

import com.computrade.lite.api.generated.PingApi;
import com.computrade.lite.api.generated.model.PingResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PingController implements PingApi {

    @Override
    public ResponseEntity<PingResponse> ping() {
        return ResponseEntity.ok(new PingResponse("ok"));
    }
}
