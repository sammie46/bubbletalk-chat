package com.dataart.chat.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // ЗАДЪЛЖИТЕЛНО за POST заявки от JS
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/register.html", "/rooms.html", "/chat.html", "/static/**", "/*.js", "/*.css").permitAll()
                        .requestMatchers("/api/auth/**").permitAll() // РАЗРЕШАВА регистрация и логин
                        .requestMatchers("/ws-chat/**").permitAll()
                        .anyRequest().permitAll() // Временно разрешаваме всичко за тестове
                );
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}