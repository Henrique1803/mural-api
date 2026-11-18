package br.ufsc.mural.controller;

import static br.ufsc.mural.support.Fixtures.admin;
import static br.ufsc.mural.support.Fixtures.basico;
import static br.ufsc.mural.support.Tokens.tokenDe;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.ufsc.mural.config.SecurityConfig;
import br.ufsc.mural.exception.UsuarioJaExisteException;
import br.ufsc.mural.service.UsuarioService;

@WebMvcTest(UsuarioController.class)
@Import(SecurityConfig.class)
@DisplayName("UsuarioController (camada web + segurança)")
class UsuarioControllerTest {

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private UsuarioService usuarioService;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Nested
	@DisplayName("POST /usuarios (público)")
	class Cadastrar {

		@Test
		@DisplayName("deve cadastrar sem token e nunca devolver senha ou hash")
		void deveCadastrar() throws Exception {
			when(usuarioService.criar(any())).thenReturn(basico("maria"));

			mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
					.content("{\"username\":\"maria\",\"senha\":\"senha-de-teste\"}"))
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.username").value("maria"))
					.andExpect(jsonPath("$.roles[0]").value("BASIC"))
					.andExpect(jsonPath("$.senha").doesNotExist())
					.andExpect(jsonPath("$.senhaHash").doesNotExist())
					.andExpect(content().string(not(containsString("hash-ficticio-de-teste"))));
		}

		@Test
		@DisplayName("deve retornar 409 para nome de usuário já cadastrado")
		void deveRetornarConflito() throws Exception {
			when(usuarioService.criar(any())).thenThrow(new UsuarioJaExisteException());

			mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
					.content("{\"username\":\"maria\",\"senha\":\"senha-de-teste\"}"))
					.andExpect(status().isConflict());
		}

		@Test
		@DisplayName("deve retornar 409 sem detalhes do banco quando a constraint de unicidade é violada")
		void deveTratarViolacaoDeConstraint() throws Exception {
			when(usuarioService.criar(any())).thenThrow(
					new DataIntegrityViolationException("duplicate key value violates unique constraint \"uk_x\""));

			mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
					.content("{\"username\":\"maria\",\"senha\":\"senha-de-teste\"}"))
					.andExpect(status().isConflict())
					.andExpect(content().string(not(containsString("constraint"))))
					.andExpect(content().string(not(containsString("duplicate"))));
		}

		@Test
		@DisplayName("deve retornar 400 indicando os campos inválidos, sem chamar o serviço")
		void deveValidarEntrada() throws Exception {
			mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
					.content("{\"username\":\"x\",\"senha\":\"123\"}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.campos", org.hamcrest.Matchers.containsInAnyOrder("username", "senha")));
			verify(usuarioService, never()).criar(any());
		}
	}

	@Nested
	@DisplayName("GET /usuarios (somente ADMIN)")
	class Listar {

		@Test
		@DisplayName("deve retornar 401 sem token")
		void deveExigirToken() throws Exception {
			mvc.perform(get("/usuarios")).andExpect(status().isUnauthorized());
		}

		@Test
		@DisplayName("deve retornar 403 para usuário BASIC")
		void deveNegarBasic() throws Exception {
			mvc.perform(get("/usuarios").with(tokenDe(basico("bob"))))
					.andExpect(status().isForbidden());
			verify(usuarioService, never()).listarTodos();
		}

		@Test
		@DisplayName("deve listar para ADMIN sem expor hash de senha")
		void deveListarParaAdmin() throws Exception {
			when(usuarioService.listarTodos()).thenReturn(List.of(admin(), basico("maria")));

			mvc.perform(get("/usuarios").with(tokenDe(admin())))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.length()").value(2))
					.andExpect(jsonPath("$[0].senhaHash").doesNotExist())
					.andExpect(content().string(not(containsString("hash-ficticio-de-teste"))));
		}
	}
}
