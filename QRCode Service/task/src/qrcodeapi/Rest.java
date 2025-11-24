package qrcodeapi;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.client.j2se.MatrixToImageWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@RestController
public class Rest {

    @GetMapping("/api/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("OK");
    }

    private static final int MIN_SIZE = 150;
    private static final int MAX_SIZE = 350;

    private static final Map<String, MediaType> FORMAT_TO_MEDIA_TYPE = new HashMap<>();
    static {
        FORMAT_TO_MEDIA_TYPE.put("png", MediaType.IMAGE_PNG);
        FORMAT_TO_MEDIA_TYPE.put("jpeg", MediaType.IMAGE_JPEG);
        FORMAT_TO_MEDIA_TYPE.put("jpg", MediaType.IMAGE_JPEG);
        FORMAT_TO_MEDIA_TYPE.put("gif", MediaType.IMAGE_GIF);
    }

    @GetMapping("/api/qrcode")
    public ResponseEntity<?> getQr(
            @RequestParam String contents,
            @RequestParam(defaultValue = "250") String sizeRaw,
            @RequestParam(defaultValue = "L") String correction,
            @RequestParam(defaultValue = "png") String type
    ) {

        if (contents == null || contents.isBlank()) {
            return jsonError("Contents cannot be null or blank");
        }

        int size;
        try {
            size = Integer.parseInt(sizeRaw);
            if (size < MIN_SIZE || size > MAX_SIZE) {
                throw new IllegalArgumentException();
            }
        } catch (Exception e) {
            return jsonError("Size must be an integer number between " + MIN_SIZE + " and " + MAX_SIZE);
        }

        ErrorCorrectionLevel level;
        switch (correction.toUpperCase()) {
            case "L":
                level = ErrorCorrectionLevel.L; break;
            case "M":
                level = ErrorCorrectionLevel.M; break;
            case "Q":
                level = ErrorCorrectionLevel.Q; break;
            case "H":
                level = ErrorCorrectionLevel.H; break;
            default:
                return jsonError("Invalid correction level. Allowed: L, M, Q, H");
        }

        String fmt = type.toLowerCase();
        MediaType mediaType = FORMAT_TO_MEDIA_TYPE.get(fmt);
        if (mediaType == null) {
            return jsonError("Unsupported image type: " + type);
        }

        try {
            return generateQrCode(contents, size, level, fmt, mediaType);
        } catch (Exception e) {
            return jsonError("Failed to generate QR code");
        }
    }

    private ResponseEntity<?> jsonError(String message) {
        Map<String, String> map = new HashMap<>();
        map.put("error", message);
        return ResponseEntity.badRequest().body(map);
    }

    private ResponseEntity<?> generateQrCode(
            String contents,
            int size,
            ErrorCorrectionLevel level,
            String fmt,
            MediaType mediaType
    ) throws WriterException, IOException {

        QRCodeWriter writer = new QRCodeWriter();

        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, level);
        hints.put(EncodeHintType.MARGIN, 0); // Hyperskill использует нулевой margin

        BitMatrix matrix = writer.encode(contents, BarcodeFormat.QR_CODE, size, size, hints);

        // Указываем цвета explicitly: чёрный и белый
        int black = 0xFF000000;
        int white = 0xFFFFFFFF;
        MatrixToImageWriter.writeToStream(matrix, fmt.toUpperCase(),
                new ByteArrayOutputStream(), new com.google.zxing.client.j2se.MatrixToImageConfig(black, white));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(matrix, fmt.toUpperCase(), out,
                new com.google.zxing.client.j2se.MatrixToImageConfig(black, white));

        byte[] bytes = out.toByteArray();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentLength(bytes.length);

        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

}
