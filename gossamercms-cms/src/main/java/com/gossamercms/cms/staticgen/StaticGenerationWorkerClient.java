package com.gossamercms.cms.staticgen;

import java.util.UUID;

public interface StaticGenerationWorkerClient {
    void dispatch(UUID jobId);
}
