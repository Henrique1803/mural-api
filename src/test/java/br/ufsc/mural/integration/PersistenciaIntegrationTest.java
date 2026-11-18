package br.ufsc.mural.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import br.ufsc.mural.entity.Role;
import br.ufsc.mural.entity.Usuario;
import br.ufsc.mural.repository.RoleRepository;
import br.ufsc.mural.repository.UsuarioRepository;

@DisplayName("Integração: persistência no PostgreSQL e inicialização")
class PersistenciaIntegrationTest extends AbstractIntegrationTest {

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Test
	@DisplayName("data.sql (com ON CONFLICT do PostgreSQL) deve carregar os perfis ADMIN e BASIC")
	void perfisCarregados() {
		assertThat(roleRepository.findByName("ADMIN")).isPresent();
		assertThat(roleRepository.findByName("BASIC")).isPresent();
	}

	@Test
	@DisplayName("administrador inicial deve ser criado a partir das variáveis de ambiente")
	void adminCriadoNaInicializacao() {
		Usuario admin = usuarioRepository.findByUsername(ADMIN_USERNAME).orElseThrow();

		assertThat(admin.isAdmin()).isTrue();
	}

	@Test
	@DisplayName("senha deve ser gravada no banco apenas como hash BCrypt")
	void senhaGravadaComoHash() {
		String username = unico("maria");
		cadastrar(username, "senha-de-teste-123");

		String hash = usuarioRepository.findByUsername(username).orElseThrow().getSenhaHash();

		assertThat(hash).isNotEqualTo("senha-de-teste-123").startsWith("$2a$");
	}

	@Test
	@DisplayName("o banco deve impor unicidade do username, independentemente da verificação da aplicação")
	void unicidadeImpostaPeloBanco() {
		String username = unico("dup");
		cadastrar(username, "senha-de-teste-123");

		Usuario duplicado = new Usuario();
		duplicado.setUsername(username);
		duplicado.setSenhaHash("x");
		duplicado.setRoles(Set.of(roleRepository.findByName(Role.Valor.BASIC.name()).orElseThrow()));

		assertThatThrownBy(() -> usuarioRepository.saveAndFlush(duplicado))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("cadastros simultâneos com o mesmo username: um 201 e os demais 409, nunca erro 500")
	void cadastrosConcorrentes() throws Exception {
		String username = unico("corrida");
		int tentativas = 8;
		ExecutorService executor = Executors.newFixedThreadPool(tentativas);
		try {
			List<Callable<HttpStatusCode>> tarefas = new ArrayList<>();
			for (int i = 0; i < tentativas; i++) {
				tarefas.add(() -> cadastrar(username, "senha-de-teste-123").getStatusCode());
			}
			List<HttpStatusCode> status = new ArrayList<>();
			for (Future<HttpStatusCode> f : executor.invokeAll(tarefas)) {
				status.add(f.get());
			}

			assertThat(status).as("status recebidos: %s", status)
					.containsOnlyOnce(HttpStatus.CREATED)
					.allMatch(s -> s.equals(HttpStatus.CREATED) || s.equals(HttpStatus.CONFLICT));
		} finally {
			executor.shutdownNow();
		}
	}

	@Test
	@DisplayName("health check deve ser público e não expor detalhes internos")
	void healthCheckPublico() {
		var resposta = get("/actuator/health", null, String.class);

		assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(resposta.getBody()).isEqualTo("{\"status\":\"UP\"}");
	}

	@Test
	@DisplayName("especificação OpenAPI deve ficar desligada por padrão")
	void apiDocsDesligada() {
		assertThat(get("/v3/api-docs", null, String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}
}
