package com.gossamercms.cms.dtos.requests;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.UUID;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageSectionItemRequest {
    private UUID id;
    private UUID sectionId;
    private Integer sortOrder;
    private Map<String, Object> data;

}
