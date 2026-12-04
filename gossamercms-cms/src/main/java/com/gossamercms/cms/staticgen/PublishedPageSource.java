package com.gossamercms.cms.staticgen;

import com.gossamercms.cms.dtos.responses.PageListResponse;

import java.util.List;

public interface PublishedPageSource {
    List<PageListResponse> listPublishedPages();
}
