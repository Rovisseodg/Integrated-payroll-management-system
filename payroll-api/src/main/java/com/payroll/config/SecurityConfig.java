package com.payroll.config;

import java.nio.charset.StandardCharsets;


import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
public class SecurityConfig {

    // ------------------------------------------------------------------ chaîne 1 : l'API (jeton JWT)
    @Bean
    @Order(1)
    SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**", "/paie-simulee/**", "/power-automate-simule/**", "/actuator/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**", "/actuator/health").permitAll()

                .requestMatchers(HttpMethod.POST, "/paie-simulee/api/v1/reception-dossier").permitAll()
                .requestMatchers("/paie-simulee/api/v1/simulation-panne").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/power-automate-simule/webhook").permitAll()

                .requestMatchers("/api/v1/employees/**").hasAnyRole("HR", "ADMIN")

                .requestMatchers(HttpMethod.GET, "/api/v1/departments/**").authenticated()
                .requestMatchers("/api/v1/departments/**").hasRole("ADMIN")

                .requestMatchers(HttpMethod.POST, "/api/v1/dossiers-paie/*/soumission").hasRole("HR")
                .requestMatchers(HttpMethod.POST, "/api/v1/dossiers-paie/*/consolidation").hasRole("HR")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/dossiers-paie/*/reouverture").hasRole("HR")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/dossiers-paie/*/validation")
                    .hasAnyRole("MANAGER", "ACCOUNTING")
                .requestMatchers(HttpMethod.POST, "/api/v1/dossiers-paie/*/transfert").hasRole("ACCOUNTING")
                .requestMatchers(HttpMethod.POST, "/api/v1/dossiers-paie").hasRole("HR")
                .requestMatchers(HttpMethod.GET, "/api/v1/dossiers-paie/**")
                    .hasAnyRole("HR", "MANAGER", "ACCOUNTING", "ADMIN", "EMPLOYEE")

                .requestMatchers(HttpMethod.PATCH, "/api/v1/elements-variables/*/statut").hasRole("MANAGER")
                .requestMatchers(HttpMethod.GET, "/api/v1/elements-variables/**")
                    .hasAnyRole("HR", "MANAGER", "ACCOUNTING", "EMPLOYEE")
                .requestMatchers("/api/v1/elements-variables/**").hasRole("HR")

                .requestMatchers(HttpMethod.POST, "/api/v1/anomalies").hasRole("EMPLOYEE")
                .requestMatchers(HttpMethod.GET, "/api/v1/anomalies").hasRole("HR")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/anomalies/*/resolution").hasRole("HR")
                
                
                .requestMatchers(HttpMethod.GET, "/api/v1/audit").hasRole("ADMIN")

                .requestMatchers("/api/v1/notifications/**").authenticated()
                

                // Toute route d'API sans règle explicite est refusée
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    // ------------------------------------------------------------------ chaîne 2 : les pages (formulaire + session)
    @Bean
    @Order(2)
    SecurityFilterChain webFilterChain(HttpSecurity http) throws Exception {
        http
        .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/error").permitAll()

                // Saisie : RH uniquement
                .requestMatchers("/dossiers/nouveau").hasRole("HR")
                .requestMatchers(HttpMethod.POST, "/dossiers").hasRole("HR")
                .requestMatchers(HttpMethod.POST, "/dossiers/*/elements").hasRole("HR")
                .requestMatchers("/dossiers/*/elements/*/modifier", "/dossiers/*/elements/*/suppression")
                    .hasRole("HR")

                // Circuit
                .requestMatchers(HttpMethod.POST, "/dossiers/*/soumission", "/dossiers/*/consolidation",
                        "/dossiers/*/reouverture").hasRole("HR")
                .requestMatchers(HttpMethod.POST, "/dossiers/*/elements/*/statut").hasRole("MANAGER")
                .requestMatchers(HttpMethod.POST, "/dossiers/*/validation").hasAnyRole("MANAGER", "ACCOUNTING")
                .requestMatchers(HttpMethod.POST, "/dossiers/*/transfert").hasRole("ACCOUNTING")
                
                // Anomalies
                .requestMatchers(HttpMethod.GET, "/anomalies").hasAnyRole("HR", "EMPLOYEE")
                .requestMatchers(HttpMethod.POST, "/anomalies").hasRole("EMPLOYEE")
                .requestMatchers(HttpMethod.POST, "/anomalies/*/resolution").hasRole("HR")
                
                // Administration
                .requestMatchers("/employes/**").hasAnyRole("HR", "ADMIN")
                .requestMatchers("/admin/**").hasRole("ADMIN")

                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout"));
        return http.build();
    }

    // Transforme la valeur du claim "role" (ex. MANAGER) en autorité Spring (ROLE_MANAGER)
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("payroll-api"));
        return decoder;
    }
}