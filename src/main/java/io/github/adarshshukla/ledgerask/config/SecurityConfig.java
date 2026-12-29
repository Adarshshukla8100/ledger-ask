package io.github.adarshshukla.ledgerask.config;

import io.github.adarshshukla.ledgerask.ledger.CustomerRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(r -> r
                        .requestMatchers("/login", "/login.html", "/login.js", "/style.css", "/actuator/health").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true)
                        // A broken database must not look like a wrong password.
                        .failureHandler((request, response, e) -> response.sendRedirect(
                                e instanceof InternalAuthenticationServiceException ? "/login?unavailable" : "/login?error")))
                .logout(Customizer.withDefaults())
                // Keeps CSRF protection on while letting the page's JavaScript send the token.
                .csrf(csrf -> csrf.spa())
                // API callers get a plain 401 instead of a redirect to the login page.
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**")))
                .build();
    }

    @Bean
    UserDetailsService users(CustomerRepository customers) {
        return username -> customers.findByUsername(username)
                .map(c -> User.withUsername(c.getUsername()).password(c.getPasswordHash()).roles("CUSTOMER").build())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown customer"));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
