package br.ufsc.mural.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.ufsc.mural.dto.LoginResponse;
import br.ufsc.mural.dto.RecadoResponse;

/**
 * Base dos testes de integração: sobe a aplicação completa (Tomcat em porta aleatória, filtros de
 * segurança, JPA) contra um PostgreSQL real em container.
 *
 * <p>O container é um singleton compartilhado por todas as classes de teste, pois o Spring reaproveita o
 * mesmo contexto entre elas; ele é removido pelo Ryuk do Testcontainers ao fim da JVM. O par de chaves
 * JWT é gerado a cada execução em um diretório temporário, de modo que nenhuma chave é versionada.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
abstract class AbstractIntegrationTest {

	protected static final String ADMIN_USERNAME = "admin-it";
	protected static final String ADMIN_SENHA = UUID.randomUUID().toString();

	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");
	private static final Path DIRETORIO_CHAVES;

	static {
		POSTGRES.start();
		DIRETORIO_CHAVES = gerarChavesJwt();
	}

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
		registry.add("jwt.public.key", () -> "file:" + DIRETORIO_CHAVES.resolve("app.pub"));
		registry.add("jwt.private.key", () -> "file:" + DIRETORIO_CHAVES.resolve("app.key"));
		registry.add("mural.admin.username", () -> ADMIN_USERNAME);
		registry.add("mural.admin.password", () -> ADMIN_SENHA);
	}

	@Autowired
	protected TestRestTemplate http;

	// ---------------------------------------------------------------- utilitários dos testes

	/** Nome de usuário único, para que testes que compartilham o banco não interfiram entre si. */
	protected static String unico(String prefixo) {
		return prefixo + "-" + UUID.randomUUID().toString().substring(0, 8);
	}

	protected static HttpHeaders json(String token) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		if (token != null) {
			headers.setBearerAuth(token);
		}
		return headers;
	}

	protected ResponseEntity<String> cadastrar(String username, String senha) {
		return http.postForEntity("/usuarios",
				new HttpEntity<>(Map.of("username", username, "senha", senha), json(null)), String.class);
	}

	protected String login(String username, String senha) {
		ResponseEntity<LoginResponse> resposta = http.postForEntity("/login",
				new HttpEntity<>(Map.of("username", username, "senha", senha), json(null)), LoginResponse.class);
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
		return resposta.getBody().accessToken();
	}

	/** Cadastra um usuário BASIC novo e devolve seu token. */
	protected String novoUsuarioAutenticado(String prefixo) {
		String username = unico(prefixo);
		String senha = UUID.randomUUID().toString();
		assertThat(cadastrar(username, senha).getStatusCode()).isEqualTo(HttpStatus.CREATED);
		return login(username, senha);
	}

	protected RecadoResponse criarRecado(String token, String conteudo) {
		ResponseEntity<RecadoResponse> resposta = http.postForEntity("/recados",
				new HttpEntity<>(Map.of("conteudo", conteudo), json(token)), RecadoResponse.class);
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		return resposta.getBody();
	}

	protected <T> ResponseEntity<T> get(String caminho, String token, Class<T> tipo) {
		return http.exchange(caminho, HttpMethod.GET, new HttpEntity<>(json(token)), tipo);
	}

	protected ResponseEntity<Void> excluir(String caminho, String token) {
		return http.exchange(caminho, HttpMethod.DELETE, new HttpEntity<>(json(token)), Void.class);
	}

	// ---------------------------------------------------------------- chaves JWT temporárias

	private static Path gerarChavesJwt() {
		try {
			KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
			gerador.initialize(2048);
			KeyPair par = gerador.generateKeyPair();

			Path diretorio = Files.createTempDirectory("mural-it-jwt");
			Files.writeString(diretorio.resolve("app.pub"), pem("PUBLIC KEY", par.getPublic().getEncoded()));
			Files.writeString(diretorio.resolve("app.key"), pem("PRIVATE KEY", par.getPrivate().getEncoded()));
			diretorio.toFile().deleteOnExit();
			diretorio.resolve("app.pub").toFile().deleteOnExit();
			diretorio.resolve("app.key").toFile().deleteOnExit();
			return diretorio;
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String pem(String tipo, byte[] der) {
		String base64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
		return "-----BEGIN " + tipo + "-----\n" + base64 + "\n-----END " + tipo + "-----\n";
	}
}
