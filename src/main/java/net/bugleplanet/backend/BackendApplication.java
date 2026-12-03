package net.bugleplanet.backend;

import net.bugleplanet.backend.config.EnvFileLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class BackendApplication {
    public static void main(String[] args) {
        // The JDBC driver sends the JVM time zone to PostgreSQL; a local name such as "Europe/Kiev" is
        // rejected by PostgreSQL 18. All timestamps in the API are UTC anyway.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        EnvFileLoader.load();
        SpringApplication.run(BackendApplication.class, args);
    }
}
