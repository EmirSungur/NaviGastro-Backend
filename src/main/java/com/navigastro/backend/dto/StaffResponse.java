package com.navigastro.backend.dto;

import com.navigastro.backend.entity.StaffMember;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StaffResponse(UUID id, String fullName, @Nullable String photoUrl, int sortOrder) {

    public static StaffResponse from(StaffMember s) {
        return new StaffResponse(s.getId(), s.getFullName(), s.getPhotoUrl(), s.getSortOrder());
    }
}
