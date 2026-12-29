package org.example.be_porfolio.Service.Storage;

import com.sun.net.httpserver.HttpServer;
import org.example.be_porfolio.DTO.Media.MediaUploadResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/** Dùng S3 giả chạy tại máy: không bao giờ ghi vào bucket thật. */
class MediaStorageServiceTest {

    private record Put(String acl, String type, byte[] body) {}

    private final Map<String, Put> puts = new ConcurrentHashMap<>();
    private volatile int status = 200;
    private HttpServer server;
    private MediaStorageService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            puts.put(ex.getRequestMethod() + " " + ex.getRequestURI().getPath(), new Put(
                    ex.getRequestHeaders().getFirst("x-amz-acl"),
                    ex.getRequestHeaders().getFirst("Content-Type"),
                    ex.getRequestHeaders().containsKey("x-amz-decoded-content-length")
                            ? decodeAwsChunked(ex.getRequestBody().readAllBytes())
                            : ex.getRequestBody().readAllBytes()));
            ex.sendResponseHeaders(status, -1);
            ex.close();
        });
        server.start();
        service = new MediaStorageService(new ObjectStorage(new StorageProperties(
                "http://127.0.0.1:" + server.getAddress().getPort(), "", "bucket", "key", "secret",
                "https://cdn.example.com/", null)));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    /** Qua HTTP thường, SDK gửi từng khúc "<độ dài hex>;chunk-signature=...\r\n<dữ liệu>\r\n". */
    private static byte[] decodeAwsChunked(byte[] raw) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int pos = 0;
        while (true) {
            int eol = pos;
            while (raw[eol] != '\r') {
                eol++;
            }
            int size = Integer.parseInt(new String(raw, pos, eol - pos, StandardCharsets.US_ASCII).split(";")[0], 16);
            if (size == 0) {
                return out.toByteArray();
            }
            out.write(raw, eol + 2, size);
            pos = eol + 2 + size + 2;
        }
    }

    private static byte[] image(String format, int w, int h, int type) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(w, h, type), format, out));
        return out.toByteArray();
    }

    private MediaUploadResponse upload(byte[] bytes) {
        return service.upload(new MockMultipartFile("file", "x", "image/png", bytes), "projects");
    }

    private Put stored(MediaUploadResponse r) {
        assertTrue(r.publicId().startsWith("images/portfolio/projects/"));
        assertEquals("https://cdn.example.com/" + r.publicId(), r.url());
        assertEquals(r.url(), r.secureUrl());
        Put put = puts.get("PUT /bucket/" + r.publicId());
        assertNotNull(put, "không thấy lệnh PUT kiểu path-style");
        assertEquals("public-read", put.acl());
        return put;
    }

    @Test
    void imageBecomesResizedWebpAndKeepsTransparency() throws Exception {
        MediaUploadResponse r = upload(image("png", 3840, 1000, BufferedImage.TYPE_INT_ARGB));
        Put put = stored(r);
        assertEquals("image/webp", put.type());
        BufferedImage webp = ImageIO.read(new ByteArrayInputStream(put.body()));
        assertEquals(1920, webp.getWidth());
        assertEquals(500, webp.getHeight());
        assertEquals(0, webp.getRGB(10, 10) >>> 24);
    }

    @Test
    void gifVideoAndPdfAreStoredUntouched() throws Exception {
        byte[] gif = image("gif", 10, 10, BufferedImage.TYPE_INT_RGB);
        byte[] mp4 = "\0\0\0\u0018ftypisom....".getBytes(StandardCharsets.ISO_8859_1);
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.ISO_8859_1);
        assertArrayEquals(gif, stored(upload(gif)).body());
        MediaUploadResponse video = upload(mp4);
        assertEquals("video", video.resourceType());
        assertEquals("video/mp4", stored(video).type());
        assertArrayEquals(pdf, stored(upload(pdf)).body());
    }

    @Test
    void fakeImageIsRejectedEvenWithImageContentType() {
        for (String s : new String[]{"<html><script>", "<svg onload=alert(1)>", "\0\0\0\u0018ftypheic"}) {
            var e = assertThrows(ResponseStatusException.class, () -> upload(s.getBytes(StandardCharsets.ISO_8859_1)));
            assertEquals(400, e.getStatusCode().value());
        }
        assertTrue(puts.isEmpty());
    }

    @Test
    void storageErrorBecomes502AndMissingConfig503() throws Exception {
        byte[] png = image("png", 5, 5, BufferedImage.TYPE_INT_RGB);
        status = 403;
        assertEquals(502, assertThrows(ResponseStatusException.class, () -> upload(png)).getStatusCode().value());
        var off = new MediaStorageService(new ObjectStorage(new StorageProperties("", "", "", "", "", "", null)));
        assertEquals(503, assertThrows(ResponseStatusException.class, () -> off.upload(
                new MockMultipartFile("file", png), "projects")).getStatusCode().value());
    }
}
