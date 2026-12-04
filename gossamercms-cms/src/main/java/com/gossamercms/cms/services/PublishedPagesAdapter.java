package com.gossamercms.cms.services;

import com.gossamercms.cms.dtos.responses.PageListResponse;
import com.gossamercms.cms.staticgen.PublishedPageSource;
import com.gossamercms.mvc.annotations.ModuleService;
import lombok.RequiredArgsConstructor;

import java.util.List;

@ModuleService
@RequiredArgsConstructor
public class PublishedPagesAdapter implements PublishedPageSource {
    private final PagesService pagesService;

    @Override
    public List<PageListResponse> listPublishedPages() {
        return pagesService.listPublishedPages();
    }
}
