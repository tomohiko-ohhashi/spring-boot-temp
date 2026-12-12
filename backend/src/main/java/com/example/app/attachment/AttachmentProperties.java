package com.example.app.attachment;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Attachment limits ({@code app.attachments.*}). The frontend reads them from the list response, so
 * they are only set here. How many files a note may have is a setting admins change on screen
 * ({@link com.example.app.settings.Setting#ATTACHMENTS_PER_NOTE}).
 *
 * @param maxSize the largest file; spring.servlet.multipart.max-file-size must not be smaller
 */
@ConfigurationProperties("app.attachments")
public record AttachmentProperties(@DefaultValue("10MB") DataSize maxSize) {}
