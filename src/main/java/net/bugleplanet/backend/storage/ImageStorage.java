package net.bugleplanet.backend.storage;

// Where the bytes of uploaded pictures are kept when they are not kept in the database.
// There is a bean of this type only with IMAGE_STORAGE=cloudinary; without it the pictures stay in the "images" table.
public interface ImageStorage {
    void put(Long imageId, byte[] data, String contentType);

    // Deleting a picture that is not there is not an error
    void delete(Long imageId);

    // The address the browser loads the picture from, straight from the storage
    String url(Long imageId);
}
