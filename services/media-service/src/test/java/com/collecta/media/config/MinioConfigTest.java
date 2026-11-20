package com.collecta.media.config;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.http.Method;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MinioConfigTest {

    @Test
    void publicClientShouldPresignUrlsWithoutConnectingToThePublicEndpoint() throws Exception {
        MinioConfig config = new MinioConfig();
        ReflectionTestUtils.setField(config, "accessKey", "minioadmin");
        ReflectionTestUtils.setField(config, "secretKey", "minioadmin");
        ReflectionTestUtils.setField(config, "region", "us-east-1");

        MinioClient client = config.minioPublicClient("http://127.0.0.1:1");
        String url = client.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket("media")
                        .object("cover.jpg")
                        .expiry(60)
                        .build()
        );

        assertTrue(url.startsWith("http://127.0.0.1:1/media/cover.jpg?"));
    }
}
