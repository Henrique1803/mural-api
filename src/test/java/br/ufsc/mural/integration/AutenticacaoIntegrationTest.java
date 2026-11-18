package br.ufsc.mural.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@DisplayName("Integração: autenticação JWT e controle de acesso")
class AutenticacaoIntegrationTest extends AbstractIntegrationTest {

	@Test
	@DisplayName("deve recusar acesso sem token")
	void semToken() {
		assertThat(get("/recados", null, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("deve recusar token com assinatura adulterada")
	void assinaturaAdulterada() {
		String token = novoUsuarioAutenticado("maria");
		// Altera um caractere no meio da assinatura: o último caractere base64url carrega bits de
		// preenchimento e trocá-lo pode não mudar os bytes decodificados
		int posicao = token.lastIndexOf('.') + 20;
		char original = token.charAt(posicao);
		String adulterado = token.substring(0, posicao) + (original == 'A' ? 'B' : 'A') + token.substring(posicao + 1);

		assertThat(get("/recados", adulterado, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("deve recusar token com payload alterado para escalar privilégio (scope ADMIN)")
	void escalarPrivilegioAlterandoPayload() {
		String token = novoUsuarioAutenticado("bob");
		String[] partes = token.split("\\.");
		String payload = new String(Base64.getUrlDecoder().decode(partes[1]));
		String payloadAdmin = payload.replace("\"scope\":\"BASIC\"", "\"scope\":\"ADMIN\"");
		assertThat(payloadAdmin).isNotEqualTo(payload);

		String forjado = partes[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(payloadAdmin.getBytes())
				+ "." + partes[2];

		assertThat(get("/usuarios", forjado, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("deve recusar token sem assinatura (alg=none)")
	void tokenSemAssinatura() {
		String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes());
		String payload = Base64.getUrlEncoder().withoutPadding()
				.encodeToString("{\"iss\":\"mural-api\",\"sub\":\"qualquer\",\"scope\":\"ADMIN\"}".getBytes());

		assertThat(get("/usuarios", header + "." + payload + ".", String.class).getStatusCode())
				.isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	@DisplayName("login com senha errada e com usuário inexistente devem ter a mesma resposta")
	void loginNaoRevelaUsuarios() {
		String username = unico("maria");
		cadastrar(username, "senha-correta-123");

		ResponseEntity<String> senhaErrada = http.postForEntity("/login",
				new HttpEntity<>(Map.of("username", username, "senha", "senha-errada-123"), json(null)), String.class);
		ResponseEntity<String> inexistente = http.postForEntity("/login",
				new HttpEntity<>(Map.of("username", unico("fantasma"), "senha", "senha-errada-123"), json(null)),
				String.class);

		assertThat(senhaErrada.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(inexistente.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(senhaErrada.getBody()).isEqualTo(inexistente.getBody());
	}

	@Test
	@DisplayName("GET /usuarios: 403 para BASIC e 200 para o administrador criado por variável de ambiente")
	void listagemDeUsuariosSomenteAdmin() {
		String tokenBasic = novoUsuarioAutenticado("bob");
		assertThat(get("/usuarios", tokenBasic, String.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

		ResponseEntity<String> resposta = get("/usuarios", login(ADMIN_USERNAME, ADMIN_SENHA), String.class);
		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(resposta.getBody()).contains(ADMIN_USERNAME).doesNotContain("senha").doesNotContain("$2a$");
	}

	@Test
	@DisplayName("cadastro público nunca concede perfil ADMIN, mesmo se solicitado no corpo")
	void cadastroNaoConcedeAdmin() {
		String username = unico("intruso");
		ResponseEntity<String> resposta = http.postForEntity("/usuarios",
				new HttpEntity<>(Map.of("username", username, "senha", "senha-de-teste", "roles", "ADMIN"), json(null)),
				String.class);

		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(resposta.getBody()).contains("\"roles\":[\"BASIC\"]");
		assertThat(get("/usuarios", login(username, "senha-de-teste"), String.class).getStatusCode())
				.isEqualTo(HttpStatus.FORBIDDEN);
	}
}
