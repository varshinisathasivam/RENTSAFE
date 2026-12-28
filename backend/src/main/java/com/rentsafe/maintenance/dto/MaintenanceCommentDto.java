package com.rentsafe.maintenance.dto;

import com.rentsafe.auth.model.UserRole;
import com.rentsafe.maintenance.model.MaintenanceComment;

import java.time.Instant;

public record MaintenanceCommentDto(
        String id,
        String authorId,
        String authorName,
        UserRole authorRole,
        String text,
        Instant createdAt
) {
    public static MaintenanceCommentDto from(MaintenanceComment comment) {
        return new MaintenanceCommentDto(
                comment.id(),
                comment.authorId(),
                comment.authorName(),
                comment.authorRole(),
                comment.text(),
                comment.createdAt()
        );
    }
}
