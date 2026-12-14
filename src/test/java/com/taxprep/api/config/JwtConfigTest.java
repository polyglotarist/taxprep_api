package com.taxprep.api.config;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A bad APP_JWT_SECRET stops the app at start-up with a clear message, instead of a 500 at the first sign-in. */
class JwtConfigTest {

    @Test
    void acceptsA32ByteBase64Key() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        assertThat(key(secret + "\n").getEncoded()).hasSize(32);
    }

    @Test
    void refusesAShortKey() {
        // 32 random letters (like a dashboard "Generate" value) decode to only 24 bytes
        assertThatThrownBy(() -> key("AbCdEfGhIjKlMnOpQrStUvWxYz012345"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("24 bytes")
            .hasMessageContaining("openssl rand -base64 32");
    }

    @Test
    void refusesSomethingThatIsNotBase64() {
        assertThatThrownBy(() -> key("not base64 at all!"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("must be base64");
    }

    private static javax.crypto.SecretKey key(String secret) {
        return new JwtConfig().jwtSecretKey(secret);
    }
}
