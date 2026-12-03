package net.bugleplanet.backend.config;

import io.github.cdimascio.dotenv.Dotenv;

// Loads JWT.env and .env into system properties without overriding real environment variables
public final class EnvFileLoader {
    private static final String[] FILES = {"JWT.env", ".env"};

    private EnvFileLoader() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void load() {
        for (String file : FILES) {
            Dotenv dotenv = Dotenv.configure().filename(file).ignoreIfMissing().load();

            dotenv.entries(Dotenv.Filter.DECLARED_IN_ENV_FILE).forEach(entry -> {
                String key = entry.getKey();
                if (System.getenv(key) == null && System.getProperty(key) == null)
                    System.setProperty(key, entry.getValue());
            });
        }
    }
}
