package br.ufsc.mural.service;

import static br.ufsc.mural.support.Fixtures.admin;
import static br.ufsc.mural.support.Fixtures.basico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import br.ufsc.mural.dto.LoginRequest;
import br.ufsc.mural.dto.LoginResponse;
import br.ufsc.mural.entity.Usuario;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService")
class AuthServiceTest {

	private static final String ISSUER = "mural-api";
	private static final long EXPIRACAO = 300L;
	private static final String SENHA = "senha-de-teste-123";

	// Par de chaves gerado em memória a cada execução: nenhuma chave é gravada no repositório
	private static RSAPublicKey publicKey;
	private static RSAPrivateKey privateKey;

	private static final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

	@Mock
	private UsuarioService usuarioService;

	private AuthService authService;
	private JwtDecoder decoder;

	@BeforeAll
	static void gerarChaves() throws Exception {
		KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
		gerador.initialize(2048);
		KeyPair par = gerador.generateKeyPair();
		publicKey = (RSAPublicKey) par.getPublic();
		privateKey = (RSAPrivateKey) par.getPrivate();
	}

	@BeforeEach
	void setUp() {
		var jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
		var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
		authService = new AuthService(usuarioService, passwordEncoder, encoder, ISSUER, EXPIRACAO);
		decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
	}

	private static Usuario comSenha(Usuario usuario) {
		usuario.setSenhaHash(passwordEncoder.encode(SENHA));
		return usuario;
	}

	@Test
	@DisplayName("deve emitir token com issuer, subject, scope e expiração corretos")
	void deveEmitirTokenValido() {
		Usuario maria = comSenha(basico("maria"));
		when(usuarioService.buscarPorUsername("maria")).thenReturn(Optional.of(maria));

		LoginResponse resposta = authService.login(new LoginRequest("maria", SENHA));
		Jwt jwt = decoder.decode(resposta.accessToken());

		assertThat(resposta.expiresIn()).isEqualTo(EXPIRACAO);
		assertThat(jwt.getClaimAsString("iss")).isEqualTo(ISSUER);
		assertThat(jwt.getSubject()).isEqualTo(maria.getUsuarioId().toString());
		assertThat(jwt.getClaimAsString("scope")).isEqualTo("BASIC");
		assertThat(jwt.getExpiresAt()).isCloseTo(jwt.getIssuedAt().plusSeconds(EXPIRACAO), within(1, ChronoUnit.SECONDS));
	}

	@Test
	@DisplayName("deve incluir o scope ADMIN no token de administrador")
	void deveIncluirScopeAdmin() {
		when(usuarioService.buscarPorUsername("admin")).thenReturn(Optional.of(comSenha(admin())));

		Jwt jwt = decoder.decode(authService.login(new LoginRequest("admin", SENHA)).accessToken());

		assertThat(jwt.getClaimAsString("scope")).isEqualTo("ADMIN");
	}

	@Test
	@DisplayName("deve recusar senha incorreta")
	void deveRecusarSenhaErrada() {
		when(usuarioService.buscarPorUsername("maria")).thenReturn(Optional.of(comSenha(basico("maria"))));

		assertThatThrownBy(() -> authService.login(new LoginRequest("maria", "senha-errada")))
				.isInstanceOf(BadCredentialsException.class)
				.hasMessage("Credenciais inválidas");
	}

	@Test
	@DisplayName("deve recusar usuário inexistente com a mesma resposta da senha incorreta")
	void deveRecusarUsuarioInexistente() {
		when(usuarioService.buscarPorUsername("fantasma")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> authService.login(new LoginRequest("fantasma", SENHA)))
				.isInstanceOf(BadCredentialsException.class)
				.hasMessage("Credenciais inválidas");
	}

	@Test
	@DisplayName("deve executar o BCrypt mesmo para usuário inexistente (tempo de resposta não revela cadastro)")
	void deveCompararHashMesmoSemUsuario() {
		PasswordEncoder espiao = spy(new BCryptPasswordEncoder(4));
		var jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
		var servico = new AuthService(usuarioService, espiao, new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk))),
				ISSUER, EXPIRACAO);
		when(usuarioService.buscarPorUsername("fantasma")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servico.login(new LoginRequest("fantasma", SENHA)))
				.isInstanceOf(BadCredentialsException.class);
		verify(espiao).matches(eq(SENHA), anyString());
	}
}
