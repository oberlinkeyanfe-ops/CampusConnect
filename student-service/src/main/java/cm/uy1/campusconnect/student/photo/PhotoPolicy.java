package cm.uy1.campusconnect.student.photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import cm.uy1.campusconnect.student.exception.ApiException;

/**
 * Règles de conformité d'une photo d'identité et mise au format unique du service.
 *
 * <p>Une photo est acceptée si c'est un vrai fichier JPEG ou PNG (vérifié en le décodant, jamais sur
 * la foi de son extension ou de son type déclaré), d'un poids raisonnable, assez définie pour être
 * imprimée sur une carte, et au format portrait d'une photo d'identité (35 × 45 mm).
 *
 * <p>Elle est ensuite redessinée en JPEG 413 × 531 px, soit 35 × 45 mm à 300 points par pouce. Ce
 * passage supprime toutes les métadonnées du fichier d'origine — dont la position GPS que les
 * téléphones y inscrivent — et garantit que chaque carte d'étudiant affiche une photo de même taille.
 */
@Component
public class PhotoPolicy {

    /** 35 × 45 mm à 300 ppp. */
    public static final int WIDTH = 413;
    public static final int HEIGHT = 531;

    public static final long MAX_BYTES = 3L * 1024 * 1024;
    static final int MIN_WIDTH = 300;
    static final int MIN_HEIGHT = 385;
    /** Garde-fou contre les images « bombes » : petites en octets, immenses une fois décodées. */
    static final int MAX_SIDE = 8000;

    /** 35/45 = 0,778. La tolérance couvre les arrondis d'un recadrage fait à la main. */
    static final double TARGET_RATIO = 35.0 / 45.0;
    static final double RATIO_TOLERANCE = 0.06;

    private static final Set<String> ACCEPTED_FORMATS = Set.of("jpeg", "jpg", "png");
    private static final float JPEG_QUALITY = 0.88f;

    public record NormalizedPhoto(byte[] content, String contentType, int width, int height) {
    }

    public NormalizedPhoto normalize(byte[] upload) {
        if (upload == null || upload.length == 0) {
            throw invalid("PHOTO_EMPTY", "Aucun fichier reçu");
        }
        if (upload.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "PHOTO_TOO_LARGE",
                    "La photo dépasse 3 Mo");
        }

        BufferedImage source = decode(upload);

        if (source.getWidth() < MIN_WIDTH || source.getHeight() < MIN_HEIGHT) {
            throw invalid("PHOTO_TOO_SMALL",
                    "La photo est trop petite : %d × %d px au minimum".formatted(MIN_WIDTH, MIN_HEIGHT));
        }
        double ratio = (double) source.getWidth() / source.getHeight();
        if (Math.abs(ratio - TARGET_RATIO) > RATIO_TOLERANCE) {
            throw invalid("PHOTO_BAD_RATIO",
                    "La photo doit être au format portrait d'une photo d'identité (35 × 45 mm)");
        }

        return new NormalizedPhoto(encode(redraw(source)), "image/jpeg", WIDTH, HEIGHT);
    }

    private BufferedImage decode(byte[] upload) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalid("PHOTO_UNSUPPORTED", "Format non reconnu : envoyez une photo JPEG ou PNG");
            }
            ImageReader reader = readers.next();
            try {
                if (!ACCEPTED_FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw invalid("PHOTO_UNSUPPORTED", "Format non accepté : envoyez une photo JPEG ou PNG");
                }
                reader.setInput(input, true, true);
                // Les dimensions sont lues dans l'en-tête, avant de décoder un seul pixel.
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw invalid("PHOTO_TOO_LARGE_DIMENSIONS",
                            "La photo est trop grande : %d px de côté au maximum".formatted(MAX_SIDE));
                }
                // Le décodeur JPEG de Java tolère un fichier tronqué : il rend une image dont le bas
                // est gris et se contente d'émettre un avertissement. Une photo d'identité incomplète
                // n'étant pas acceptable, tout avertissement de lecture vaut refus.
                boolean[] damaged = {false};
                reader.addIIOReadWarningListener((source, warning) -> damaged[0] = true);
                BufferedImage image = reader.read(0);
                if (damaged[0]) {
                    throw invalid("PHOTO_UNREADABLE", "Le fichier est illisible ou endommagé");
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException api) {
                throw api;
            }
            throw invalid("PHOTO_UNREADABLE", "Le fichier est illisible ou endommagé");
        }
    }

    /** Redimensionne sur fond blanc : un PNG transparent ne doit pas donner un fond noir en JPEG. */
    private static BufferedImage redraw(BufferedImage source) {
        BufferedImage target = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, WIDTH, HEIGHT);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, WIDTH, HEIGHT, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    private static byte[] encode(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(64 * 1024);
        try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(bytes)) {
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), params);
        } catch (IOException e) {
            throw new IllegalStateException("Encodage JPEG impossible", e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
