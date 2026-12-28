package com.rentsafe.evidence.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.evidence.dto.EvidenceDto;
import com.rentsafe.evidence.dto.RemoveEvidenceRequest;
import com.rentsafe.evidence.service.EvidenceService;
import com.rentsafe.inspection.model.RoomCategory;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;

@RestController
@RequestMapping("/api/v1/evidence")
public class EvidenceController {

    private final EvidenceService evidenceService;

    public EvidenceController(EvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<EvidenceDto>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("inspectionId") String inspectionId,
            @RequestParam("roomId") String roomId,
            @RequestParam("description") String description,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read uploaded file.", ex);
        }

        EvidenceDto saved = evidenceService.upload(
                inspectionId,
                roomId,
                description,
                file.getOriginalFilename(),
                file.getContentType(),
                bytes,
                actor
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(saved, "Evidence saved with original file preserved."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<EvidenceDto>> list(
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String inspectionId,
            @RequestParam(required = false) String roomId,
            @RequestParam(required = false) String roomCategory,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        RoomCategory parsedCategory = null;
        if (roomCategory != null && !roomCategory.isBlank()) {
            try {
                parsedCategory = RoomCategory.fromValue(roomCategory);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Unsupported room category: " + roomCategory);
            }
        }

        return ApiResponse.ok(evidenceService.list(
                propertyId, inspectionId, roomId, parsedCategory, search, page, size, actor
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<EvidenceDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(evidenceService.getById(id, actor));
    }

    @GetMapping("/{id}/original")
    public ResponseEntity<byte[]> downloadOriginal(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return toFileResponse(evidenceService.loadOriginal(id, actor));
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<byte[]> downloadPreview(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return toFileResponse(evidenceService.loadPreview(id, actor));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Boolean> remove(
            @PathVariable String id,
            @Valid @RequestBody RemoveEvidenceRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        evidenceService.removeAuthorized(id, request.reason(), actor);
        return ApiResponse.ok(true, "Evidence removed via authorized workflow.");
    }

    private ResponseEntity<byte[]> toFileResponse(EvidenceService.EvidenceContent content) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(content.mimeType()));
        headers.setContentDisposition(ContentDisposition.inline().filename(content.fileName()).build());
        headers.add("X-Content-Type-Options", "nosniff");
        headers.setContentLength(content.bytes().length);
        return ResponseEntity.ok().headers(headers).body(content.bytes());
    }
}
