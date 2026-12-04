package net.bugleplanet.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

// Lets the mailers send in the background (@Async)
@Configuration
@EnableAsync
public class AsyncConfig {}
