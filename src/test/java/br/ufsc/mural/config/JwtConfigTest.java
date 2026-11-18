package br.ufsc.mural.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

/** Garante que o decodificador recusa tokens forjados, de outro emissor ou expirados. */
@DisplayName("JwtConfig")
class JwtConfigTest {

	private static final String ISSUER = "mural-api";

	private static KeyPair parDaAplicacao;
	private static KeyPair parDeAtacante;

	private JwtEncoder encoderDaAplicacao;
	private JwtEncoder encoderDoAtacante;
	private JwtDecoder decoder;

	@BeforeAll
	static void gerarChaves() throws Exception {
		KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
		gerador.initialize(2048);
		parDaAplicacao = gerador.generateKeyPair();
		parDeAtacante = gerador.generateKeyPair();
	}

	private static JwtConfig configCom(KeyPair par) {
		JwtConfig config = new JwtConfig();
		ReflectionTestUtils.setField(config, "publicKey", (RSAPublicKey) par.getPublic());
		ReflectionTestUtils.setField(config, "privateKey", (RSAPrivateKey) par.getPrivate());
		ReflectionTestUtils.setField(config, "issuer", ISSUER);
		return config;
	}

	@BeforeEach
	void setUp() {
		JwtConfig config = configCom(parDaAplicacao);
		encoderDaAplicacao = config.jwtEncoder();
		decoder = config.jwtDecoder();
		encoderDoAtacante = configCom(parDeAtacante).jwtEncoder();
	}

	private static String token(JwtEncoder encoder, String issuer, Instant emitidoEm, Instant expiraEm) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(issuer).subject("usuario").issuedAt(emitidoEm).expiresAt(expiraEm).build();
		return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
	}

	@Test
	@DisplayName("deve aceitar token válido emitido pela própria aplicação")
	void deveAceitarTokenValido() {
		Instant agora = Instant.now();
		String token = token(encoderDaAplicacao, ISSUER, agora, agora.plusSeconds(300));

		assertThat(decoder.decode(token).getSubject()).isEqualTo("usuario");
	}

	@Test
	@DisplayName("deve recusar token assinado com outra chave (forjado)")
	void deveRecusarAssinaturaInvalida() {
		Instant agora = Instant.now();
		String forjado = token(encoderDoAtacante, ISSUER, agora, agora.plusSeconds(300));

		assertThatThrownBy(() -> decoder.decode(forjado)).isInstanceOf(JwtException.class);
	}

	@Test
	@DisplayName("deve recusar token de outro emissor")
	void deveRecusarOutroEmissor() {
		Instant agora = Instant.now();
		String token = token(encoderDaAplicacao, "outro-sistema", agora, agora.plusSeconds(300));

		assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
	}

	@Test
	@DisplayName("deve recusar token expirado")
	void deveRecusarExpirado() {
		Instant passado = Instant.now().minusSeconds(3600);
		String token = token(encoderDaAplicacao, ISSUER, passado, passado.plusSeconds(300));

		assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
	}
}
