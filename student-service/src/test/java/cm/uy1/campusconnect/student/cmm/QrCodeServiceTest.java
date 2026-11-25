package cm.uy1.campusconnect.student.cmm;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import cm.uy1.campusconnect.student.config.StudentProperties;
import cm.uy1.campusconnect.student.domain.Level;
import cm.uy1.campusconnect.student.domain.Student;
import cm.uy1.campusconnect.student.qrcode.QrCodeService;

class QrCodeServiceTest {

    @Test
    void qrCodeDecodesToPublicCmmUrl() throws Exception {
        QrCodeService service = new QrCodeService(
                new StudentProperties("26", null, "https://campus.uy1.cm/", null));
        Student student = new Student("26CC00001", "Awa", "Ngono", "awa@uy1.cm", Level.M1);

        String url = service.payload(student).url();
        byte[] png = service.png(url, 300);

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        String decoded = new QRCodeReader()
                .decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))))
                .getText();

        assertThat(url).isEqualTo("https://campus.uy1.cm/cmm/" + student.getPublicToken());
        assertThat(decoded).isEqualTo(url);
        assertThat(image.getWidth()).isEqualTo(300);
    }

    @Test
    void defaultsArePublicFrontendAndThreshold60() {
        StudentProperties properties = new StudentProperties("26", null, null, null);
        assertThat(properties.publicBaseUrl()).isEqualTo("http://localhost:3000");
        assertThat(properties.cmm().satisfactionThreshold()).isEqualTo(60);
    }
}
