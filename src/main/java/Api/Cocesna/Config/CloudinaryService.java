package Api.Cocesna.Config;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
public class CloudinaryService {

    private final Cloudinary cloudinary;

    public CloudinaryService(Cloudinary cloudinary) {
        this.cloudinary = cloudinary;
    }

    /**
     * Sube un archivo a Cloudinary dentro de la carpeta especificada
     * @return Map con "url" y "public_id"
     */
    public Map<String, String> uploadImage(MultipartFile file, String folder) throws IOException {
        Map<?, ?> uploadResult = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                        "folder", folder,
                        "resource_type", "auto"
                )
        );

        return Map.of(
                "url", uploadResult.get("secure_url").toString(),
                "public_id", uploadResult.get("public_id").toString()
        );
    }

    /**
     * Sube bytes (por ejemplo una firma dibujada en el lienzo) y devuelve la URL segura.
     */
    public String uploadBytes(byte[] data, String folder) throws IOException {
        Map<?, ?> uploadResult = cloudinary.uploader().upload(
                data,
                ObjectUtils.asMap("folder", folder, "resource_type", "image")
        );
        return uploadResult.get("secure_url").toString();
    }

    /**
     * Elimina una imagen de Cloudinary usando su public_id
     */
    public void deleteImage(String publicId) throws IOException {
        if (publicId != null && !publicId.isEmpty()) {
            cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
        }
    }
}
