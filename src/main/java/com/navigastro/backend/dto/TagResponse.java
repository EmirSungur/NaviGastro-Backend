package com.navigastro.backend.dto;

import com.navigastro.backend.entity.Tag;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record TagResponse(
        UUID id,
        Map<String, String> name,
        String emoji,
        String color,
        boolean isQuickFilter,
        int sortOrder,
        Instant createdAt) {

    public static TagResponse from(Tag tag) {
        return new TagResponse(
                tag.getId(),
                tag.getName(),
                tag.getEmoji(),
                tag.getColor(),
                tag.getIsQuickFilter(),
                tag.getSortOrder(),
                tag.getCreatedAt());
    }
}
