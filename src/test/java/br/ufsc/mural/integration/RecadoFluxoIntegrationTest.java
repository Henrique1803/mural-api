package br.ufsc.mural.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import br.ufsc.mural.dto.RecadoResponse;

@DisplayName("Integração: fluxo de recados e autorização por objeto")
class RecadoFluxoIntegrationTest extends AbstractIntegrationTest {

	@Test
	@DisplayName("deve publicar, listar, detalhar e excluir um recado de ponta a ponta")
	void fluxoCompleto() {
		String token = novoUsuarioAutenticado("maria");

		RecadoResponse criado = criarRecado(token, "Olá, mural!");
		assertThat(criado.id()).isNotNull();
		assertThat(criado.criadoEm()).isNotNull();

		ResponseEntity<RecadoResponse[]> lista = get("/recados?tamanho=50", token, RecadoResponse[].class);
		assertThat(lista.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(lista.getBody()).extracting(RecadoResponse::id).contains(criado.id());

		ResponseEntity<RecadoResponse> detalhe = get("/recados/" + criado.id(), token, RecadoResponse.class);
		assertThat(detalhe.getBody().conteudo()).isEqualTo("Olá, mural!");
		assertThat(detalhe.getBody().autor()).isEqualTo(criado.autor());

		assertThat(excluir("/recados/" + criado.id(), token).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
		assertThat(get("/recados/" + criado.id(), token, String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	@DisplayName("BOLA (Broken Object Level Authorization): outro usuário não consegue excluir o recado, que continua existindo no banco")
	void outroUsuarioNaoExcluiRecadoAlheio() {
		String tokenMaria = novoUsuarioAutenticado("maria");
		String tokenBob = novoUsuarioAutenticado("bob");
		RecadoResponse recadoDaMaria = criarRecado(tokenMaria, "recado da maria");

		ResponseEntity<Void> tentativa = excluir("/recados/" + recadoDaMaria.id(), tokenBob);

		assertThat(tentativa.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(get("/recados/" + recadoDaMaria.id(), tokenMaria, RecadoResponse.class).getStatusCode())
				.isEqualTo(HttpStatus.OK);
	}

	@Test
	@DisplayName("BOLA (Broken Object Level Authorization): a resposta para recado alheio é igual à de recado inexistente")
	void respostaNaoRevelaExistencia() {
		String tokenMaria = novoUsuarioAutenticado("maria");
		String tokenBob = novoUsuarioAutenticado("bob");
		RecadoResponse recadoDaMaria = criarRecado(tokenMaria, "recado da maria");

		ResponseEntity<String> alheio = http.exchange("/recados/" + recadoDaMaria.id(),
				org.springframework.http.HttpMethod.DELETE, new org.springframework.http.HttpEntity<>(json(tokenBob)),
				String.class);
		ResponseEntity<String> inexistente = http.exchange("/recados/999999999",
				org.springframework.http.HttpMethod.DELETE, new org.springframework.http.HttpEntity<>(json(tokenBob)),
				String.class);

		assertThat(alheio.getStatusCode()).isEqualTo(inexistente.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(alheio.getBody()).isEqualTo(inexistente.getBody());
	}

	@Test
	@DisplayName("administrador consegue excluir recado de qualquer usuário")
	void adminExcluiQualquerRecado() {
		String tokenMaria = novoUsuarioAutenticado("maria");
		RecadoResponse recado = criarRecado(tokenMaria, "será moderado");
		String tokenAdmin = login(ADMIN_USERNAME, ADMIN_SENHA);

		assertThat(excluir("/recados/" + recado.id(), tokenAdmin).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
	}

	@Test
	@DisplayName("o autor do recado é sempre o usuário do token, mesmo que o corpo tente outro")
	void autorVemDoToken() {
		String tokenBob = novoUsuarioAutenticado("bob");
		ResponseEntity<RecadoResponse> resposta = http.postForEntity("/recados",
				new org.springframework.http.HttpEntity<>(
						java.util.Map.of("conteudo", "oi", "autor", ADMIN_USERNAME), json(tokenBob)),
				RecadoResponse.class);

		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(resposta.getBody().autor()).startsWith("bob-");
	}

	@Test
	@DisplayName("recado com caractere nulo (U+0000) deve ser recusado com 400, sem chegar ao banco")
	void caractereNuloRecusado() {
		String token = novoUsuarioAutenticado("maria");

		ResponseEntity<String> resposta = http.postForEntity("/recados",
				new HttpEntity<>(Map.of("conteudo", "abc\u0000def"), json(token)), String.class);

		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(resposta.getBody()).contains("conteudo");
	}

	@Test
	@DisplayName("login com caractere nulo no username deve ser recusado com 400")
	void loginComCaractereNulo() {
		ResponseEntity<String> resposta = http.postForEntity("/login",
				new HttpEntity<>(Map.of("username", "maria\u0000", "senha", "qualquer-senha"), json(null)), String.class);

		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
	}
}
