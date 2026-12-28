package dev.hintcoach.security;

import java.time.Clock;
import java.time.Instant;

import dev.hintcoach.config.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Creates our signed login tokens. Spring Security verifies them on every request. */
@Service
public class JwtService {

	public static final String ISSUER = "hintcoach";

	private final JwtEncoder encoder;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
		this.encoder = encoder;
		this.properties = properties;
		this.clock = clock;
	}

	/** The token holds only the user id. A JWT is signed, not encrypted: anyone can read its content. */
	public Jwt createToken(Long userId) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(ISSUER)
				.subject(userId.toString())
				.issuedAt(now)
				.expiresAt(now.plus(properties.expiration()))
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims));
	}

	/** Reads the user id back from a verified token. */
	public static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}
}
