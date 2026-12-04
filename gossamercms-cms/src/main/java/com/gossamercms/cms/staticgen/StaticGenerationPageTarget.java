package com.gossamercms.cms.staticgen;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaticGenerationPageTarget {
    private UUID pageId;
    private String slug;
    private String path;
    private String pageUrl;
    private String expectedTitle;
    private String expectedDescription;
    private String canonicalUrl;
}
