package com.aitp.admin.config;

import com.aitp.admin.filter.AuthContextFilter;
import com.aitp.admin.interceptor.RolePermissionInterceptor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RolePermissionInterceptor())
                .order(1);
    }

    @Bean
    public FilterRegistrationBean<AuthContextFilter> authContextFilterRegistration() {
        FilterRegistrationBean<AuthContextFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new AuthContextFilter());
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
