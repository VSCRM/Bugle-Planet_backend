package net.bugleplanet.backend.storage;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.SortedMap;
import java.util.stream.Collectors;

// The signature of a Cloudinary Upload API request: the parameters sorted by name and joined as name=value with &,
// the API secret appended, and the SHA-1 of that in hex. The file, api_key, cloud_name and resource_type are not
// part of it. Only the JDK is used, so no SDK has to be loaded into a small server.
final class CloudinarySigner {
    private CloudinarySigner() {
        throw new UnsupportedOperationException("Utility class");
    }

    static String signature(SortedMap<String, String> params, String apiSecret) {
        String toSign = params.entrySet().stream().map(p -> p.getKey() + "=" + p.getValue())
                .collect(Collectors.joining("&"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest((toSign + apiSecret).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
