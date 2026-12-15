package com.example.demo.config;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.config.Customizer;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpStatus;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // [6주차] 메서드 보안 활성화 : @PreAuthorize 사용
public class SecurityConfig {

    private static final int REMEMBER_ME_VALIDITY_SECONDS = 7 * 24 * 60 * 60;

    @Value("${REMEMBER_ME_KEY:}")
    private String configuredRememberMeKey;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            UserDetailsService userDetailsService)
            throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/",
                    "/hello",
                    "/api/hello",
                    "/board",
                    "/board/{id:[0-9]+}",
                    "/detailed_web.html",
                    "/detailed_communication.html",
                    "/detailed_creative.html",
                    "/detailed_goals.html",
                    "/login",
                    "/signup",
                    "/error"
                ).permitAll()
                .requestMatchers("/testdb").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers(
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/fonts/**"
                ).permitAll()
                .requestMatchers("/uploads/**").permitAll() // [11주차] 포스터 이미지 : 누구나 (올리기는 글쓰기라서 로그인)
                .requestMatchers("/ws").permitAll() // [12주차] 실시간 연결 : 누구나
                // (남은 자리는 비로그인도 본다, 개인 알림은 로그인한 사람만 받는다)
                .requestMatchers("/admin/**").hasRole("ADMIN") // [6주차] 관리자만
                .anyRequest().authenticated() // 나머지 : 로그인 필요
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/")
                .failureUrl("/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID", "remember-me")
            )
            .rememberMe(rememberMe -> rememberMe
                .key(resolveRememberMeKey())
                .tokenValiditySeconds(REMEMBER_ME_VALIDITY_SECONDS)
                .userDetailsService(userDetailsService)
            )
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
            .exceptionHandling(exceptions -> exceptions
                .defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                    new AntPathRequestMatcher("/api/**")
                )
                .defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    new NegatedRequestMatcher(
                        new AntPathRequestMatcher("/api/**"))
                )
            )
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    private String resolveRememberMeKey() {
        if (configuredRememberMeKey != null
                && !configuredRememberMeKey.isBlank()) {
            return configuredRememberMeKey;
        }

        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key);
    }
}
