package com.krikbuzz.config;

import org.springframework.context.annotation.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class AsyncConfig {
    /** AI work runs here, never on the ball pipeline. If overloaded, extra jobs are DROPPED (fallback text stays). */
    @Bean("aiExecutor")
    ThreadPoolTaskExecutor aiExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2); ex.setMaxPoolSize(4); ex.setQueueCapacity(200);
        ex.setThreadNamePrefix("ai-");
        ex.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        return ex;
    }
}
