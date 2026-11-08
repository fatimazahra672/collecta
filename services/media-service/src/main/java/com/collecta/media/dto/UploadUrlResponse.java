package com.collecta.media.dto;

import java.util.UUID;

public record UploadUrlResponse(
    UUID mediaId,
    String uploadUrl,
    String objectKey
) {}