package br.com.nevvesdev.coursesubs.infrastructure.security;

import java.time.Instant;

import br.com.nevvesdev.coursesubs.config.JwtProperties;
import br.com.nevvesdev.coursesubs.domain.identity.AccessToken;
import br.com.nevvesdev.coursesubs.domain.identity.TokenIssuer;
import br.com.nevvesdev.coursesubs.domain.identity.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenIssuer implements TokenIssuer {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;

    public JwtTokenIssuer(JwtEncoder jwtEncoder, JwtProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
    }

    @Override
    public AccessToken emitir(User user) {
        Instant agora = Instant.now();
        Instant expiraEm = agora.plus(properties.expiration());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.getId().toString())
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, expiraEm);
    }
}