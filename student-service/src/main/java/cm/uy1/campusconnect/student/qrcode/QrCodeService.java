package cm.uy1.campusconnect.student.qrcode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import cm.uy1.campusconnect.student.cmm.CmmDtos.QrPayload;
import cm.uy1.campusconnect.student.config.StudentProperties;
import cm.uy1.campusconnect.student.domain.Student;

/**
 * QR code de la carte etudiant : il pointe vers la page publique du profil de maturite (CMM).
 */
@Service
public class QrCodeService {

    private final StudentProperties properties;

    public QrCodeService(StudentProperties properties) {
        this.properties = properties;
    }

    public QrPayload payload(Student student) {
        String base = properties.publicBaseUrl().replaceAll("/+$", "");
        return new QrPayload(base + "/cmm/" + student.getPublicToken(), student.getPublicToken().toString());
    }

    public byte[] png(String content, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException e) {
            throw new IllegalArgumentException("Contenu impossible a encoder en QR code", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
