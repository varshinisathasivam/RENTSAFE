package com.rentsafe.evidence.storage;

import com.rentsafe.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageSignatureValidatorTest {

    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 0x00, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
    private static final byte[] GIF87 = "GIF87a\u0001\u0000".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] GIF89 = "GIF89a\u0001\u0000".getBytes(StandardCharsets.US_ASCII);

    @Test
    void shouldDetectAllSupportedMagicByteFormats() {
        assertThat(ImageSignatureValidator.validateAndDetect(PNG, "image/png", "photo.png"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/png", "png"));
        assertThat(ImageSignatureValidator.validateAndDetect(JPEG, "image/jpeg", "photo.jpeg"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/jpeg", "jpg"));
        assertThat(ImageSignatureValidator.validateAndDetect(JPEG, "image/jpeg", "photo.jpg"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/jpeg", "jpg"));
        assertThat(ImageSignatureValidator.validateAndDetect(WEBP, "image/webp", "photo.webp"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/webp", "webp"));
        assertThat(ImageSignatureValidator.validateAndDetect(GIF87, "image/gif", "anim.gif"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/gif", "gif"));
        assertThat(ImageSignatureValidator.validateAndDetect(GIF89, "application/octet-stream", "anim.gif"))
                .isEqualTo(new ImageSignatureValidator.DetectedImageFormat("image/gif", "gif"));
    }

    @Test
    void shouldRejectEmptyAndNonImagePayloads() {
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(null, "image/png", "a.png"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(new byte[0], "image/png", "a.png"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(
                "<svg onload=alert(1)/>".getBytes(StandardCharsets.UTF_8), "image/svg+xml", "x.svg"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(
                "MZ\u0090\u0000executable".getBytes(StandardCharsets.ISO_8859_1), "image/png", "x.png"))
                .isInstanceOf(BadRequestException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image/svg+xml", "text/html", "application/javascript", "image/jpeg"})
    void shouldRejectProhibitedOrMismatchedMimeTypesOnValidPng(String badMime) {
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(PNG, badMime, "ok.png"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldRejectMismatchedFileExtension() {
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(PNG, "image/png", "spoofed.jpg"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImageSignatureValidator.validateAndDetect(JPEG, "image/jpeg", "spoofed.png"))
                .isInstanceOf(BadRequestException.class);
    }
}
