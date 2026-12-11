package com.taxprep.api.controller;

import com.taxprep.api.config.DemoReset;
import com.taxprep.api.dto.response.DemoInfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Demo")
public class DemoInfoController {

    /** Present only with the demo profile. */
    private final ObjectProvider<DemoReset> demoReset;
    private final long maxUploadMb;

    public DemoInfoController(ObjectProvider<DemoReset> demoReset,
                              @Value("${spring.servlet.multipart.max-file-size:10MB}") DataSize maxFileSize) {
        this.demoReset = demoReset;
        this.maxUploadMb = maxFileSize.toMegabytes();
    }

    @GetMapping("/api/v1/demo-info")
    @Operation(summary = "Whether this is the public demo, when its data is reset, and the upload limit", security = {})
    public DemoInfoResponse info() {
        DemoReset reset = demoReset.getIfAvailable();
        return reset == null
            ? new DemoInfoResponse(false, null, maxUploadMb)
            : new DemoInfoResponse(true, reset.nextResetAt(), maxUploadMb);
    }
}
