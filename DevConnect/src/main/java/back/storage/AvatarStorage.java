package back.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface AvatarStorage {

    String store(MultipartFile file);

    AvatarFile load(String key);

    void delete(String key);

    record AvatarFile(Resource resource, String contentType) {
    }
}
