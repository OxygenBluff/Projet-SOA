package com.example.lab_data.config;

import com.example.lab_data.security.TicketInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final TicketInterceptor ticketInterceptor;

    public WebConfig(TicketInterceptor ticketInterceptor) {
        this.ticketInterceptor = ticketInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(ticketInterceptor)
                .addPathPatterns("/experiments/*/**");
    }
}