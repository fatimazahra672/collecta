package com.collecta.media.service;

import com.collecta.media.dto.MediaResponse;
import com.collecta.media.dto.PublicMediaResponse;
import com.collecta.media.dto.UploadUrlResponse;
import com.collecta.media.entity.MediaFile;
import com.collecta.media.repository.MediaFileRepository;
import io.minio.*;
import io.minio.http.Method;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class MediaService {

    private final MinioClient minioClient;
    private final MinioClient minioPublicClient;
    private final MediaFileRepository mediaFileRepository;

    public MediaService(
            @Qualifier("minioClient") MinioClient minioClient,
            @Qualifier("minioPublicClient") MinioClient minioPublicClient,
            MediaFileRepository mediaFileRepository) {
        this.minioClient = minioClient;
        this.minioPublicClient = minioPublicClient;
        this.mediaFileRepository = mediaFileRepository;
    }

    @Value("${minio.bucket-media}")
    private String bucketMedia;

    @Value("${minio.bucket-thumbnails}")
    private String bucketThumbnails;

    @Transactional
    public UploadUrlResponse generateUploadUrl(UUID ownerId, String contentType) throws Exception {
        UUID mediaId = UUID.randomUUID();
        String extension = contentType.split("/")[1];
        String objectKey = "originals/" + ownerId + "/" + mediaId + "." + extension;

        ensureBucketExists(bucketMedia);

        String uploadUrl = minioPublicClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.PUT)
                        .bucket(bucketMedia)
                        .object(objectKey)
                        .expiry(15, TimeUnit.MINUTES)
                        .build()
        );

        return new UploadUrlResponse(mediaId, uploadUrl, objectKey);
    }

    @Transactional
    public MediaResponse confirmUpload(UUID ownerId, UUID mediaId, String objectKey,
                                        String contentType, Long size) throws Exception {
        MediaFile mediaFile = MediaFile.builder()
                .id(mediaId)
                .ownerId(ownerId)
                .objectKey(objectKey)
                .contentType(contentType)
                .size(size)
                .build();

        mediaFileRepository.save(mediaFile);
        return toResponse(mediaFile);
    }

    @Transactional
    public MediaResponse uploadAndProcess(UUID ownerId, MultipartFile file) throws Exception {
        UUID mediaId = UUID.randomUUID();
        String extension = file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf('.') + 1);
        String objectKey = "originals/" + ownerId + "/" + mediaId + "." + extension;

        ensureBucketExists(bucketMedia);
        ensureBucketExists(bucketThumbnails);

        // Upload original
        minioClient.putObject(
                PutObjectArgs.builder()
                        .bucket(bucketMedia)
                        .object(objectKey)
                        .stream(file.getInputStream(), file.getSize(), -1)
                        .contentType(file.getContentType())
                        .build()
        );

        // Générer les vignettes 200px et 600px
        String thumbSmallKey = "thumbs/small/" + mediaId + ".jpg";
        String thumbLargeKey = "thumbs/large/" + mediaId + ".jpg";

        byte[] smallThumb = resizeImage(file.getBytes(), 200);
        byte[] largeThumb = resizeImage(file.getBytes(), 600);

        minioClient.putObject(
                PutObjectArgs.builder().bucket(bucketThumbnails).object(thumbSmallKey)
                        .stream(new ByteArrayInputStream(smallThumb), smallThumb.length, -1)
                        .contentType("image/jpeg").build()
        );
        minioClient.putObject(
                PutObjectArgs.builder().bucket(bucketThumbnails).object(thumbLargeKey)
                        .stream(new ByteArrayInputStream(largeThumb), largeThumb.length, -1)
                        .contentType("image/jpeg").build()
        );

        MediaFile mediaFile = MediaFile.builder()
                .id(mediaId)
                .ownerId(ownerId)
                .objectKey(objectKey)
                .contentType(file.getContentType())
                .size(file.getSize())
                .thumbnailSmallKey(thumbSmallKey)
                .thumbnailLargeKey(thumbLargeKey)
                .build();

        mediaFileRepository.save(mediaFile);
        return toResponse(mediaFile);
    }

    public MediaResponse getMedia(UUID id, UUID ownerId) throws Exception {
        MediaFile mediaFile = mediaFileRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new RuntimeException("Media not found"));

        String originalUrl = minioPublicClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(bucketMedia)
                        .object(mediaFile.getObjectKey())
                        .expiry(1, TimeUnit.HOURS)
                        .build()
        );

        String smallUrl = mediaFile.getThumbnailSmallKey() != null ?
                minioPublicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET).bucket(bucketThumbnails)
                        .object(mediaFile.getThumbnailSmallKey()).expiry(1, TimeUnit.HOURS).build()) : null;

        String largeUrl = mediaFile.getThumbnailLargeKey() != null ?
                minioPublicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET).bucket(bucketThumbnails)
                        .object(mediaFile.getThumbnailLargeKey()).expiry(1, TimeUnit.HOURS).build()) : null;

        return new MediaResponse(
                mediaFile.getId(), mediaFile.getOwnerId(), originalUrl,
                mediaFile.getContentType(), mediaFile.getSize(),
                smallUrl, largeUrl, mediaFile.getCreatedAt()
        );
    }

    public PublicMediaResponse getPublicMedia(UUID id) throws Exception {
        MediaFile mediaFile = mediaFileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Media not found"));
        String originalUrl = minioPublicClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(bucketMedia)
                        .object(mediaFile.getObjectKey())
                        .expiry(1, TimeUnit.HOURS)
                        .build()
        );
        String smallUrl = mediaFile.getThumbnailSmallKey() != null
                ? minioPublicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET).bucket(bucketThumbnails)
                    .object(mediaFile.getThumbnailSmallKey()).expiry(1, TimeUnit.HOURS).build())
                : null;
        String largeUrl = mediaFile.getThumbnailLargeKey() != null
                ? minioPublicClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET).bucket(bucketThumbnails)
                    .object(mediaFile.getThumbnailLargeKey()).expiry(1, TimeUnit.HOURS).build())
                : null;
        return new PublicMediaResponse(
                mediaFile.getId(), originalUrl, mediaFile.getContentType(), mediaFile.getSize(), smallUrl, largeUrl);
    }

    private void ensureBucketExists(String bucket) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
    }

    private byte[] resizeImage(byte[] original, int size) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Thumbnails.of(new ByteArrayInputStream(original))
                .size(size, size)
                .outputFormat("jpg")
                .toOutputStream(output);
        return output.toByteArray();
    }

    private MediaResponse toResponse(MediaFile m) {
        return new MediaResponse(
                m.getId(), m.getOwnerId(), m.getObjectKey(),
                m.getContentType(), m.getSize(), null, null, m.getCreatedAt()
        );
    }
}