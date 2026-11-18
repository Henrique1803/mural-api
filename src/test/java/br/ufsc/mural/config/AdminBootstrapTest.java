package br.ufsc.mural.config;

import static br.ufsc.mural.support.Fixtures.admin;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.ufsc.mural.entity.Role;
import br.ufsc.mural.service.UsuarioService;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminBootstrap")
class AdminBootstrapTest {

	@Mock
	private UsuarioService usuarioService;

	@ParameterizedTest(name = "username=''{0}'', senha=''{1}''")
	@CsvSource({ "'', ''", "admin, ''", "'', senha-de-teste", "'   ', senha-de-teste" })
	@DisplayName("não deve criar administrador sem as duas variáveis de ambiente")
	void naoDeveCriarSemVariaveis(String username, String senha) {
		new AdminBootstrap(usuarioService, username, senha).run();

		verifyNoInteractions(usuarioService);
	}

	@Test
	@DisplayName("não deve recriar administrador já existente")
	void naoDeveDuplicar() {
		when(usuarioService.buscarPorUsername("admin")).thenReturn(Optional.of(admin()));

		new AdminBootstrap(usuarioService, "admin", "senha-de-teste").run();

		verify(usuarioService, never()).criarComRole(anyString(), anyString(), any());
	}

	@Test
	@DisplayName("deve criar administrador com perfil ADMIN quando configurado")
	void deveCriarAdmin() {
		when(usuarioService.buscarPorUsername("admin")).thenReturn(Optional.empty());

		new AdminBootstrap(usuarioService, "admin", "senha-de-teste").run();

		verify(usuarioService).criarComRole("admin", "senha-de-teste", Role.Valor.ADMIN);
	}
}
