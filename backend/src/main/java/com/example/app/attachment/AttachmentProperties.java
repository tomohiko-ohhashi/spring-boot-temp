package com.example.app.attachment;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Attachment limits ({@code app.attachments.*}). The frontend reads them from the list response, so
 * they are only set here.
 *
 * @param maxSize the largest file; spring.servlet.multipart.max-file-size must not be smaller
 * @param maxPerNote how many files one note may have
 */
@ConfigurationProperties("app.attachments")
public record AttachmentProperties(
    @DefaultValue("10MB") DataSize maxSize, @DefaultValue("10") int maxPerNote) {}
