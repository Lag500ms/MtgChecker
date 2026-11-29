package com.mtgchecker.collections.dto.response;

import lombok.Builder;

@Builder
public record UserCollectionResponse(String id, String name) {
}
