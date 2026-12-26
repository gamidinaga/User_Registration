package com.nt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.nexalog.api.Logger;
import com.nexalog.api.LoggerFactory;
import com.nt.user.controller.AuthenticatedSessionLifecycleListener;
import com.nt.user.service.SessionService;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class UserRegistrationApplication {

    private static final Logger logger = LoggerFactory.getLogger(UserRegistrationApplication.class);

    public static void main(String[] args) {
        logger.info("Starting UserRegistrationApplication...");
        SpringApplication.run(UserRegistrationApplication.class, args);
        logger.info("UserRegistrationApplication started successfully");
    }

    @Bean
    public OpenAPI userRegistrationOpenAPI() {
        logger.debug("Configuring OpenAPI specification bean");
        return new OpenAPI()
                .info(new Info()
                        .title("User Registration API")
                        .description("REST APIs for User Registration, Lookup Data, and Account Activation")
                        .version("v1.0"));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public ServletListenerRegistrationBean<AuthenticatedSessionLifecycleListener> authenticatedSessionLifecycleListener(
            SessionService sessionService) {
        return new ServletListenerRegistrationBean<>(new AuthenticatedSessionLifecycleListener(sessionService));
    }

    @Bean(name = "notificationTaskExecutor")
    public ThreadPoolTaskExecutor notificationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(250);
        executor.setThreadNamePrefix("notification-");
        executor.setRejectedExecutionHandler((task, pool) ->
                logger.warn("Notification event dropped because the asynchronous queue is full"));
        return executor;
    }
}
