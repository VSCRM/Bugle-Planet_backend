package net.bugleplanet.backend.storage;

import org.junit.jupiter.api.Test;

import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class CloudinarySignerTest {
    @Test
    void theSignatureIsTheSha1OfTheSortedParametersAndTheSecret() {
        TreeMap<String, String> params = new TreeMap<>();
        params.put("timestamp", "1315060510");
        params.put("public_id", "sample_image");
        params.put("eager", "w_400,h_300,c_pad|w_260,h_200,c_crop");
        params.put("callback", "http://localhost/cloudinary_cors.html");

        // sha1 of "callback=http://localhost/cloudinary_cors.html&eager=w_400,h_300,c_pad|w_260,h_200,c_crop&public_id=sample_image&timestamp=1315060510abcd"
        assertThat(CloudinarySigner.signature(params, "abcd")).isEqualTo("3189a24d6108e19fad567d323149e7f1ffe5157d");
    }

    @Test
    void theOrderOfInsertionDoesNotMatter() {
        TreeMap<String, String> one = new TreeMap<>();
        one.put("public_id", "a/1");
        one.put("timestamp", "5");
        TreeMap<String, String> two = new TreeMap<>();
        two.put("timestamp", "5");
        two.put("public_id", "a/1");

        assertThat(CloudinarySigner.signature(one, "s")).isEqualTo(CloudinarySigner.signature(two, "s"));
    }

    @Test
    void anotherSecretOrAnotherValueGivesAnotherSignature() {
        TreeMap<String, String> params = new TreeMap<>();
        params.put("public_id", "a/1");
        params.put("timestamp", "5");
        String base = CloudinarySigner.signature(params, "secret");

        assertThat(CloudinarySigner.signature(params, "other")).isNotEqualTo(base);
        params.put("public_id", "a/2");
        assertThat(CloudinarySigner.signature(params, "secret")).isNotEqualTo(base);
    }
}
